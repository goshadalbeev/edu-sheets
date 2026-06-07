package com.example.sheets.core.infrastructure.security

import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import javax.crypto.SecretKey

@Component
class JwtAuthenticationFilter(
    @Value("\${jwt.secret}") private val secret: String,
) : OncePerRequestFilter() {
    private val signingKey: SecretKey by lazy {
        Keys.hmacShaKeyFor(secret.toByteArray())
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val token = extractToken(request)

        if (token != null && SecurityContextHolder.getContext().authentication == null) {
            try {
                val claims =
                    Jwts
                        .parser()
                        .verifyWith(signingKey)
                        .build()
                        .parseSignedClaims(token)
                        .payload
                if (claims["type"] == "refresh") {
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Refresh token cannot be used for API access")
                    return
                }

                val role = claims["role"] as? String ?: "TEACHER"
                val authority = SimpleGrantedAuthority("ROLE_$role")

                val authentication =
                    UsernamePasswordAuthenticationToken(
                        claims.subject,
                        null,
                        listOf(authority),
                    ).apply {
                        details = WebAuthenticationDetailsSource().buildDetails(request)
                    }

                SecurityContextHolder.getContext().authentication = authentication
            } catch (ex: JwtException) {
                SecurityContextHolder.clearContext()
                response.status = HttpServletResponse.SC_UNAUTHORIZED
                response.contentType = "application/json"
                response.characterEncoding = "UTF-8"
                response.writer.write("""{"error":"Unauthorized","message":"Invalid or expired JWT"}""")
                return
            }
        }

        filterChain.doFilter(request, response)
    }

    private fun extractToken(request: HttpServletRequest): String? {
        val header = request.getHeader("Authorization") ?: return null
        if (!header.startsWith("Bearer ")) return null
        return header.removePrefix("Bearer ").trim().takeIf { it.isNotEmpty() }
    }
}
