package com.example.sheets.core.academic.domain.model

import com.example.sheets.core.common.AcademicGroupStatus
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "academic_groups")
class AcademicGroup protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @Column(name = "code", nullable = false, unique = true)
    var code: String = ""
        protected set

    @Column(name = "title", nullable = false)
    var title: String = ""
        protected set

    @Column(name = "faculty")
    var faculty: String? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: AcademicGroupStatus = AcademicGroupStatus.ACTIVE
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
        protected set

    @OneToMany(
        mappedBy = "group",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    private val _memberships: MutableList<GroupMembership> = mutableListOf()

    val memberships: List<GroupMembership>
        get() = _memberships.toList()

    fun rename(newTitle: String) {
        require(newTitle.isNotBlank()) { "Group title must not be blank" }
        this.title = newTitle.trim()
    }

    fun changeFaculty(newFaculty: String?) {
        this.faculty = newFaculty?.trim()?.takeIf { it.isNotBlank() }
    }

    fun archive() {
        this.status = AcademicGroupStatus.ARCHIVED
    }

    fun activate() {
        this.status = AcademicGroupStatus.ACTIVE
    }

    fun enroll(studentId: Long): GroupMembership {
        val existing = _memberships.find { it.studentId == studentId && it.active }
        if (existing != null) return existing

        val membership = GroupMembership.create(this, studentId)
        _memberships.add(membership)
        return membership
    }

    fun expel(studentId: Long) {
        val membership =
            _memberships.find { it.studentId == studentId && it.active }
                ?: return
        membership.close()
    }

    fun activeStudentIds(): List<Long> =
        _memberships
            .asSequence()
            .filter { it.active }
            .map { it.studentId }
            .toList()

    companion object {
        fun create(
            code: String,
            title: String,
            faculty: String?,
        ): AcademicGroup {
            require(code.isNotBlank()) { "Group code must not be blank" }
            require(title.isNotBlank()) { "Group title must not be blank" }
            return AcademicGroup().apply {
                this.code = code.trim()
                this.title = title.trim()
                this.faculty = faculty?.trim()?.takeIf { it.isNotBlank() }
                this.status = AcademicGroupStatus.ACTIVE
                this.createdAt = Instant.now()
            }
        }
    }
}
