package com.example.sheets.auth.service

import com.example.sheets.auth.repository.UserRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestTemplate
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

@Service
class GoogleOAuthService(
    @Value("\${google.oauth.client-id:}") private val clientId: String,
    @Value("\${google.oauth.client-secret:}") private val clientSecret: String,
    @Value("\${google.oauth.redirect-uri:http://localhost:8082/api/auth/google/callback}")
    private val redirectUri: String,
    private val userRepository: UserRepository,
    private val jwtService: JwtService,
    private val tokenEncryptor: TokenEncryptor,
) {
    private val restTemplate = RestTemplate()

    val isConfigured: Boolean
        get() = clientId.isNotBlank() && clientSecret.isNotBlank()

    fun getAuthUrl(userId: Long): String {
        require(isConfigured) {
            "Google OAuth not configured — set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET"
        }
        val state = jwtService.generateStateToken(userId)

        val scopes =
            listOf(
                "https://www.googleapis.com/auth/spreadsheets",
                "https://www.googleapis.com/auth/drive",
                "https://www.googleapis.com/auth/drive.file",
                "https://www.googleapis.com/auth/script.projects",
                "https://www.googleapis.com/auth/script.scriptapp",
                "https://www.googleapis.com/auth/userinfo.email",
            ).joinToString(" ")

        val params =
            linkedMapOf(
                "client_id" to clientId,
                "redirect_uri" to redirectUri,
                "response_type" to "code",
                "scope" to scopes,
                "access_type" to "offline",
                "prompt" to "consent",
                "state" to state,
            )
        val query =
            params.entries.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, StandardCharsets.UTF_8)}=${URLEncoder.encode(v, StandardCharsets.UTF_8)}"
            }
        return "https://accounts.google.com/o/oauth2/v2/auth?$query"
    }

    fun handleCallback(
        code: String,
        state: String,
    ) {
        val userId = jwtService.validateAndExtractUserIdFromState(state)
        val user =
            userRepository.findById(userId).orElseThrow {
                IllegalArgumentException("User not found: $userId")
            }

        val headers = HttpHeaders().apply { contentType = MediaType.APPLICATION_FORM_URLENCODED }
        val body =
            LinkedMultiValueMap<String, String>().apply {
                add("code", code)
                add("client_id", clientId)
                add("client_secret", clientSecret)
                add("redirect_uri", redirectUri)
                add("grant_type", "authorization_code")
            }

        @Suppress("UNCHECKED_CAST")
        val tokenResponse =
            restTemplate.postForObject(
                "https://oauth2.googleapis.com/token",
                HttpEntity(body, headers),
                Map::class.java,
            ) as? Map<String, Any?> ?: error("Empty response from Google token endpoint")

        val errorCode = tokenResponse["error"]
        if (errorCode != null) {
            error("Google token error: ${tokenResponse["error_description"] ?: errorCode}")
        }

        val refreshToken = tokenResponse["refresh_token"] as? String
        val accessToken = tokenResponse["access_token"] as? String
        val googleEmail = if (accessToken != null) fetchEmail(accessToken) else null

        val encryptedToken =
            refreshToken?.let { tokenEncryptor.encrypt(it) }
                ?: user.googleRefreshToken

        userRepository.save(
            user.copy(
                googleRefreshToken = encryptedToken,
                googleEmail = googleEmail ?: user.googleEmail,
            ),
        )
    }

    fun getStatus(userId: Long): Map<String, Any?> {
        val user = userRepository.findById(userId).orElse(null)
        return mapOf(
            "configured" to isConfigured,
            "connected" to (user?.googleRefreshToken != null),
            "email" to user?.googleEmail,
        )
    }

    fun disconnect(userId: Long) {
        val user = userRepository.findById(userId).orElse(null) ?: return
        if (user.googleRefreshToken != null) {
            try {
                val plainToken = tokenEncryptor.decrypt(user.googleRefreshToken)
                val revokeHeaders = HttpHeaders().apply { contentType = MediaType.APPLICATION_FORM_URLENCODED }
                val revokeBody = LinkedMultiValueMap<String, String>().apply { add("token", plainToken) }
                restTemplate.postForObject(
                    "https://oauth2.googleapis.com/revoke",
                    HttpEntity(revokeBody, revokeHeaders),
                    Map::class.java,
                )
            } catch (_: Exception) {
            }
        }
        userRepository.save(user.copy(googleRefreshToken = null, googleEmail = null))
    }

    fun getGoogleEmailByUserEmail(userEmail: String): String? = userRepository.findByEmail(userEmail)?.googleEmail

    fun getRefreshTokenByGoogleEmail(googleEmail: String): String? {
        val encrypted = userRepository.findByGoogleEmail(googleEmail)?.googleRefreshToken ?: return null
        return tokenEncryptor.decrypt(encrypted)
    }

    private fun fetchEmail(accessToken: String): String? =
        try {
            val authHeaders = HttpHeaders().apply { this["Authorization"] = "Bearer $accessToken" }

            @Suppress("UNCHECKED_CAST")
            val info =
                restTemplate
                    .exchange(
                        "https://www.googleapis.com/oauth2/v2/userinfo",
                        HttpMethod.GET,
                        HttpEntity<Any>(authHeaders),
                        Map::class.java,
                    ).body as? Map<String, Any?>
            info?.get("email") as? String
        } catch (_: Exception) {
            null
        }
}
