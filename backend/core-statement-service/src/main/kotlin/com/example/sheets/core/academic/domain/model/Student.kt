package com.example.sheets.core.academic.domain.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "students")
class Student protected constructor() {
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

    @Column(name = "is_active", nullable = false)
    var active: Boolean = true
        protected set

    @Column(name = "subgroup")
    var subgroup: String? = null
        protected set

    @Column(name = "student_book_number")
    var studentBookNumber: String? = null
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
        protected set

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
        protected set

    fun rename(newFullName: String) {
        require(newFullName.isNotBlank()) { "Student full name must not be blank" }
        this.fullName = newFullName.trim()
        touch()
    }

    fun updateContact(email: String?) {
        this.email = email?.trim()?.takeIf { it.isNotBlank() }
        touch()
    }

    fun assignSubgroup(subgroup: String?) {
        this.subgroup = subgroup?.trim()?.takeIf { it.isNotBlank() }
        touch()
    }

    fun assignStudentBookNumber(value: String?) {
        this.studentBookNumber = value?.trim()?.takeIf { it.isNotBlank() }
        touch()
    }

    fun activate() {
        if (!active) {
            this.active = true
            touch()
        }
    }

    fun deactivate() {
        if (active) {
            this.active = false
            touch()
        }
    }

    private fun touch() {
        this.updatedAt = Instant.now()
    }

    companion object {
        fun create(
            fullName: String,
            email: String?,
            subgroup: String?,
            studentBookNumber: String?,
        ): Student {
            require(fullName.isNotBlank()) { "Student full name must not be blank" }
            return Student().apply {
                this.fullName = fullName.trim()
                this.email = email?.trim()?.takeIf { it.isNotBlank() }
                this.subgroup = subgroup?.trim()?.takeIf { it.isNotBlank() }
                this.studentBookNumber = studentBookNumber?.trim()?.takeIf { it.isNotBlank() }
                this.active = true
                val now = Instant.now()
                this.createdAt = now
                this.updatedAt = now
            }
        }
    }
}
