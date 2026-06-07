package com.example.sheets.export.infrastructure.google

import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.script.Script
import com.google.api.services.sheets.v4.Sheets
import com.google.auth.http.HttpCredentialsAdapter
import com.google.auth.oauth2.UserCredentials
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestTemplate
import org.springframework.web.util.UriComponentsBuilder

@Component
class GoogleClientsFactory(
    @Value("\${google.oauth.client-id:}") private val clientId: String,
    @Value("\${google.oauth.client-secret:}") private val clientSecret: String,
    @Value("\${auth.service.url:http://auth-service:8082}") private val authServiceUrl: String,
    @Value("\${internal.service.secret:}") private val internalSecret: String,
) {
    private val logger = LoggerFactory.getLogger(GoogleClientsFactory::class.java)
    private val restTemplate = RestTemplate()
    private val transport = NetHttpTransport()
    private val jsonFactory = GsonFactory.getDefaultInstance()

    private val scopes =
        listOf(
            "https://www.googleapis.com/auth/spreadsheets",
            "https://www.googleapis.com/auth/drive",
            "https://www.googleapis.com/auth/drive.file",
            "https://www.googleapis.com/auth/script.projects",
            "https://www.googleapis.com/auth/script.scriptapp",
        )

    fun create(googleAccountEmail: String): GoogleClients {
        if (clientId.isBlank() || clientSecret.isBlank()) {
            throw GoogleNotConnectedException(
                "GOOGLE_CLIENT_ID or GOOGLE_CLIENT_SECRET is not set. Configure them in .env.",
            )
        }
        if (internalSecret.isBlank()) {
            throw GoogleNotConnectedException(
                "INTERNAL_SERVICE_SECRET is not set. Configure it in .env.",
            )
        }

        val refreshToken =
            fetchRefreshToken(googleAccountEmail)
                ?: throw GoogleNotConnectedException(
                    "No Google account connected for Google email '$googleAccountEmail'. " +
                        "Ask the user to open Settings → Connect Google account.",
                )

        val credentials =
            UserCredentials
                .newBuilder()
                .setClientId(clientId)
                .setClientSecret(clientSecret)
                .setRefreshToken(refreshToken)
                .build()
                .createScoped(scopes)

        val adapter = HttpCredentialsAdapter(credentials)
        return GoogleClients(
            sheets =
                Sheets
                    .Builder(transport, jsonFactory, adapter)
                    .setApplicationName("EduSheets Export Service")
                    .build(),
            drive =
                Drive
                    .Builder(transport, jsonFactory, adapter)
                    .setApplicationName("EduSheets Export Service")
                    .build(),
            script =
                Script
                    .Builder(transport, jsonFactory, adapter)
                    .setApplicationName("EduSheets Export Service")
                    .build(),
        )
    }

    private fun fetchRefreshToken(googleAccountEmail: String): String? {
        val headers = HttpHeaders().apply { set("X-Service-Secret", internalSecret) }

        val uri =
            UriComponentsBuilder
                .fromHttpUrl("$authServiceUrl/api/auth/google/token")
                .queryParam("googleEmail", googleAccountEmail)
                .build(false)
                .toUri()

        return try {
            @Suppress("UNCHECKED_CAST")
            val response =
                restTemplate
                    .exchange(
                        uri,
                        HttpMethod.GET,
                        HttpEntity<Any>(headers),
                        Map::class.java,
                    ).body as? Map<String, Any?>
            response?.get("refreshToken") as? String
        } catch (e: HttpClientErrorException.Unauthorized) {
            logger.error("auth-service rejected service secret — check INTERNAL_SERVICE_SECRET")
            throw GoogleNotConnectedException(
                "google-export-service is not authorized to talk to auth-service " +
                    "(INTERNAL_SERVICE_SECRET mismatch)",
            )
        } catch (e: Exception) {
            logger.warn("Could not reach auth-service: ${e.message}")
            throw GoogleNotConnectedException(
                "auth-service is unreachable — make sure it is running",
            )
        }
    }
}
