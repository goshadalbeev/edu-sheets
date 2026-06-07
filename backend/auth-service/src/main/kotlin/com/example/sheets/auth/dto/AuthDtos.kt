package com.example.sheets.auth.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class LoginRequest(
    @field:Email
    @field:NotBlank
    val email: String,
    @field:NotBlank
    val password: String,
)

data class RegisterRequest(
    @field:Email
    @field:NotBlank
    val email: String,
    @field:NotBlank
    @field:Size(min = 8, message = "Password must be at least 8 characters")
    val password: String,
    @field:NotBlank
    val firstName: String,
    @field:NotBlank
    val lastName: String,
)

data class AuthResponse(
    val userId: Long,
    val email: String,
    val firstName: String,
    val lastName: String,
    val role: String,
    val accessToken: String,
    val expiresIn: Long,
)

data class AuthResponseFull(
    val userId: Long,
    val email: String,
    val firstName: String,
    val lastName: String,
    val role: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
) {
    fun toPublic() = AuthResponse(userId, email, firstName, lastName, role, accessToken, expiresIn)
}

data class UserInfoResponse(
    val id: Long,
    val email: String,
    val firstName: String,
    val lastName: String,
    val role: String,
)

data class ErrorResponse(
    val error: String,
    val message: String,
    val timestamp: String =
        java.time.Instant
            .now()
            .toString(),
)
