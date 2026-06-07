package com.example.sheets.auth.service

import com.example.sheets.auth.domain.User
import com.example.sheets.auth.domain.UserRole
import com.example.sheets.auth.dto.*
import com.example.sheets.auth.repository.UserRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtService: JwtService,
) {
    @Transactional
    fun register(request: RegisterRequest): AuthResponseFull {
        if (userRepository.existsByEmail(request.email)) {
            throw IllegalArgumentException("Email already registered")
        }

        val user =
            User(
                email = request.email,
                passwordHash = passwordEncoder.encode(request.password),
                firstName = request.firstName,
                lastName = request.lastName,
                role = UserRole.TEACHER,
            )

        return buildFullResponse(userRepository.save(user))
    }

    fun login(request: LoginRequest): AuthResponseFull {
        val user =
            userRepository.findByEmail(request.email)
                ?: throw IllegalArgumentException("Invalid credentials")

        if (!passwordEncoder.matches(request.password, user.passwordHash)) {
            throw IllegalArgumentException("Invalid credentials")
        }

        if (!user.enabled) {
            throw IllegalArgumentException("Account disabled")
        }

        return buildFullResponse(user)
    }

    fun refreshByToken(rawToken: String): AuthResponseFull {
        if (!jwtService.validateToken(rawToken)) {
            throw IllegalArgumentException("Invalid refresh token")
        }

        if (!jwtService.isRefreshToken(rawToken)) {
            throw IllegalArgumentException("Not a refresh token")
        }

        val userId = jwtService.extractUserId(rawToken)
        val user =
            userRepository
                .findById(userId)
                .orElseThrow { IllegalArgumentException("User not found") }

        return buildFullResponse(user)
    }

    fun getCurrentUser(token: String): UserInfoResponse {
        val userId = jwtService.extractUserId(token)
        val user =
            userRepository
                .findById(userId)
                .orElseThrow { IllegalArgumentException("User not found") }

        return UserInfoResponse(
            id = user.id,
            email = user.email,
            firstName = user.firstName,
            lastName = user.lastName,
            role = user.role.name,
        )
    }

    private fun buildFullResponse(user: User): AuthResponseFull {
        val tokens = jwtService.generateTokens(user.id, user.email, user.role.name)
        return AuthResponseFull(
            userId = user.id,
            email = user.email,
            firstName = user.firstName,
            lastName = user.lastName,
            role = user.role.name,
            accessToken = tokens.accessToken,
            refreshToken = tokens.refreshToken,
            expiresIn = tokens.expiresIn,
        )
    }
}
