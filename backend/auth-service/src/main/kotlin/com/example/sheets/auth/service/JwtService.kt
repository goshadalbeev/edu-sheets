package com.example.sheets.auth.service

import io.jsonwebtoken.Claims
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.util.*
import javax.crypto.SecretKey

@Service
class JwtService(
    @Value("\${jwt.secret}") private val secret: String,
    @Value("\${jwt.access-token-expiration-ms:3600000}") private val accessTokenExpiration: Long,
    @Value("\${jwt.refresh-token-expiration-ms:604800000}") private val refreshTokenExpiration: Long,
) {
    private val key: SecretKey by lazy {
        Keys.hmacShaKeyFor(secret.toByteArray())
    }

    data class TokenPair(
        val accessToken: String,
        val refreshToken: String,
        val expiresIn: Long,
    )

    fun generateTokens(
        userId: Long,
        email: String,
        role: String,
    ): TokenPair {
        val now = Date()
        val accessExpiry = Date(now.time + accessTokenExpiration)
        val refreshExpiry = Date(now.time + refreshTokenExpiration)

        val accessToken =
            Jwts
                .builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("role", role)
                .issuedAt(now)
                .expiration(accessExpiry)
                .signWith(key)
                .compact()

        val refreshToken =
            Jwts
                .builder()
                .subject(userId.toString())
                .claim("type", "refresh")
                .issuedAt(now)
                .expiration(refreshExpiry)
                .signWith(key)
                .compact()

        return TokenPair(accessToken, refreshToken, accessTokenExpiration)
    }

    fun validateToken(token: String): Boolean =
        try {
            Jwts
                .parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
            true
        } catch (e: Exception) {
            false
        }

    fun extractClaims(token: String): Claims =
        Jwts
            .parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .payload

    fun extractUserId(token: String): Long = extractClaims(token).subject.toLong()

    fun extractEmail(token: String): String = extractClaims(token)["email"] as String

    fun extractRole(token: String): String = extractClaims(token)["role"] as String

    fun isRefreshToken(token: String): Boolean =
        try {
            extractClaims(token)["type"] == "refresh"
        } catch (e: Exception) {
            false
        }

    fun generateStateToken(userId: Long): String {
        val now = Date()
        val expiry = Date(now.time + 10 * 60 * 1000L)
        return Jwts
            .builder()
            .subject(userId.toString())
            .claim("type", "oauth-state")
            .issuedAt(now)
            .expiration(expiry)
            .signWith(key)
            .compact()
    }

    fun validateAndExtractUserIdFromState(state: String): Long {
        val claims = extractClaims(state)
        require(claims["type"] == "oauth-state") { "Not an OAuth state token" }
        return claims.subject.toLong()
    }
}
