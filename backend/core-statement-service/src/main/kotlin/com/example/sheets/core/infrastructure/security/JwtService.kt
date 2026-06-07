package com.example.sheets.core.infrastructure.security

import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import javax.crypto.SecretKey

@Component
class JwtService(
    @Value("\${jwt.secret}") private val secret: String,
) {
    private val log = LoggerFactory.getLogger(JwtService::class.java)

    private val signingKey: SecretKey by lazy {
        Keys.hmacShaKeyFor(secret.toByteArray())
    }

    fun extractEmail(authHeader: String?): String? {
        val token =
            authHeader
                ?.takeIf { it.startsWith("Bearer ") }
                ?.removePrefix("Bearer ")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: run {
                    log.warn(
                        "JwtService.extractEmail: Authorization header is absent or not a Bearer token (header={})",
                        authHeader?.take(20),
                    )
                    return null
                }

        return try {
            val email =
                Jwts
                    .parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .payload["email"] as? String
            if (email == null) log.warn("JwtService.extractEmail: JWT valid but 'email' claim is missing")
            email
        } catch (e: JwtException) {
            log.warn("JwtService.extractEmail: JWT validation failed — {}", e.message)
            null
        } catch (e: Exception) {
            log.warn("JwtService.extractEmail: unexpected error — {}", e.message)
            null
        }
    }
}
