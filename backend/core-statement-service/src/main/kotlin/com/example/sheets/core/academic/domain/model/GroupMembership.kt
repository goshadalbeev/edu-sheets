package com.example.sheets.core.academic.domain.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "group_students")
class GroupMembership protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    var group: AcademicGroup? = null
        protected set

    @Column(name = "student_id", nullable = false)
    var studentId: Long = 0
        protected set

    @Column(name = "joined_at", nullable = false)
    var joinedAt: Instant = Instant.now()
        protected set

    @Column(name = "left_at")
    var leftAt: Instant? = null
        protected set

    @Column(name = "is_active", nullable = false)
    var active: Boolean = true
        protected set

    fun close() {
        if (active) {
            this.active = false
            this.leftAt = Instant.now()
        }
    }

    companion object {
        internal fun create(
            group: AcademicGroup,
            studentId: Long,
        ): GroupMembership =
            GroupMembership().apply {
                this.group = group
                this.studentId = studentId
                this.joinedAt = Instant.now()
                this.active = true
            }
    }
}
