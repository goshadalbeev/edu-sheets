package com.example.sheets.core.academic.domain.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "teachers")
class Teacher protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @Column(name = "full_name", nullable = false)
    var fullName: String = ""
        protected set

    @Column(name = "email")
    var email: String? = null
        protected set

    @Column(name = "department")
    var department: String? = null
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
        protected set

    fun rename(newFullName: String) {
        require(newFullName.isNotBlank()) { "Teacher full name must not be blank" }
        this.fullName = newFullName.trim()
    }

    fun updateContactInfo(
        email: String?,
        department: String?,
    ) {
        this.email = email?.trim()?.takeIf { it.isNotBlank() }
        this.department = department?.trim()?.takeIf { it.isNotBlank() }
    }

    companion object {
        fun create(
            fullName: String,
            email: String?,
            department: String?,
        ): Teacher {
            require(fullName.isNotBlank()) { "Teacher full name must not be blank" }
            return Teacher().apply {
                this.fullName = fullName.trim()
                this.email = email?.trim()?.takeIf { it.isNotBlank() }
                this.department = department?.trim()?.takeIf { it.isNotBlank() }
                this.createdAt = Instant.now()
            }
        }
    }
}
