package com.example.sheets.auth.controller

import com.example.sheets.auth.dto.AuthResponse
import com.example.sheets.auth.dto.LoginRequest
import com.example.sheets.auth.dto.RegisterRequest
import com.example.sheets.auth.dto.UserInfoResponse
import com.example.sheets.auth.service.AuthService
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authService: AuthService,
    @Value("\${jwt.refresh-token-expiration-ms:604800000}") private val refreshExpMs: Long,
) {
    companion object {
        const val REFRESH_COOKIE = "refresh_token"
        const val COOKIE_PATH = "/api/auth/refresh"
    }

    private fun setRefreshCookie(
        response: HttpServletResponse,
        token: String,
    ) {
        val maxAge = (refreshExpMs / 1000).toInt()
        response.addHeader(
            "Set-Cookie",
            "$REFRESH_COOKIE=$token; Path=$COOKIE_PATH; HttpOnly; SameSite=Lax; Max-Age=$maxAge",
        )
    }

    private fun clearRefreshCookie(response: HttpServletResponse) {
        response.addHeader(
            "Set-Cookie",
            "$REFRESH_COOKIE=; Path=$COOKIE_PATH; HttpOnly; SameSite=Lax; Max-Age=0",
        )
    }

    @PostMapping("/login")
    fun login(
        @Valid @RequestBody request: LoginRequest,
        httpResponse: HttpServletResponse,
    ): ResponseEntity<AuthResponse> {
        val full = authService.login(request)
        setRefreshCookie(httpResponse, full.refreshToken)
        return ResponseEntity.ok(full.toPublic())
    }

    @PostMapping("/register")
    fun register(
        @Valid @RequestBody request: RegisterRequest,
        httpResponse: HttpServletResponse,
    ): ResponseEntity<AuthResponse> {
        val full = authService.register(request)
        setRefreshCookie(httpResponse, full.refreshToken)
        return ResponseEntity.ok(full.toPublic())
    }

    @PostMapping("/refresh")
    fun refresh(
        httpRequest: HttpServletRequest,
        httpResponse: HttpServletResponse,
    ): ResponseEntity<AuthResponse> {
        val token =
            httpRequest.cookies
                ?.firstOrNull { it.name == REFRESH_COOKIE }
                ?.value
                ?: return ResponseEntity.status(401).build()

        val full = authService.refreshByToken(token)
        setRefreshCookie(httpResponse, full.refreshToken)
        return ResponseEntity.ok(full.toPublic())
    }

    @PostMapping("/logout")
    fun logout(httpResponse: HttpServletResponse): ResponseEntity<Void> {
        clearRefreshCookie(httpResponse)
        return ResponseEntity.noContent().build()
    }

    @GetMapping("/me")
    fun me(
        @RequestHeader("Authorization") authHeader: String,
    ): ResponseEntity<UserInfoResponse> {
        val token = authHeader.removePrefix("Bearer ").trim()
        return ResponseEntity.ok(authService.getCurrentUser(token))
    }
}
