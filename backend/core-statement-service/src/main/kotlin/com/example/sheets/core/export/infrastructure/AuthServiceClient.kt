package com.example.sheets.core.export.infrastructure

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.stereotype.Component
import org.springframework.web.client.RestTemplate
import org.springframework.web.util.UriComponentsBuilder

@Component
class AuthServiceClient(
    @Value("\${auth-service.base-url:http://auth-service:8082}") private val baseUrl: String,
    @Value("\${internal.service.secret:}") private val internalSecret: String,
) {
    private val logger = LoggerFactory.getLogger(AuthServiceClient::class.java)
    private val restTemplate = RestTemplate()

    fun getGoogleAccountEmail(userEmail: String?): String? {
        if (userEmail.isNullOrBlank()) {
            logger.warn("getGoogleAccountEmail: userEmail is null/blank — JWT extraction may have failed")
            return null
        }
        if (internalSecret.isBlank()) {
            logger.warn("INTERNAL_SERVICE_SECRET not configured — cannot resolve Google account email for '$userEmail'")
            return null
        }
        return try {
            val headers = HttpHeaders().apply { set("X-Service-Secret", internalSecret) }

            val uri =
                UriComponentsBuilder
                    .fromHttpUrl("$baseUrl/api/auth/google/account-email")
                    .queryParam("userEmail", userEmail)
                    .build(true)
                    .toUri()

            @Suppress("UNCHECKED_CAST")
            val body =
                restTemplate
                    .exchange(
                        uri,
                        HttpMethod.GET,
                        HttpEntity<Any>(headers),
                        Map::class.java,
                    ).body as? Map<String, Any?>
            logger.info("body=$body")
            body?.get("googleAccountEmail") as? String
        } catch (e: Exception) {
            logger.warn("Could not resolve Google account email for '$userEmail': ${e.message}")
            null
        }
    }
}
