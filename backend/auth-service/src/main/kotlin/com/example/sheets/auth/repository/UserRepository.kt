package com.example.sheets.auth.repository

import com.example.sheets.auth.domain.User
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface UserRepository : JpaRepository<User, Long> {
    fun findByEmail(email: String): User?

    fun findByGoogleId(googleId: String): User?

    fun findByGoogleEmail(googleEmail: String): User?

    fun existsByEmail(email: String): Boolean
}
