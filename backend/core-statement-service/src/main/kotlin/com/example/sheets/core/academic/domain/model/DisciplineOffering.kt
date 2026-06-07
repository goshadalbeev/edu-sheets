package com.example.sheets.core.academic.domain.model

import com.example.sheets.core.common.ExamType
import com.example.sheets.core.common.OfferingStatus
import com.example.sheets.core.common.Semester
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
@Table(name = "discipline_offerings")
class DisciplineOffering protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @Column(name = "title", nullable = false)
    var title: String = ""
        protected set

    @Column(name = "faculty")
    var faculty: String? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "semester", nullable = false)
    var semester: Semester = Semester.AUTUMN
        protected set

    @Column(name = "academic_year", nullable = false)
    var academicYear: String = ""
        protected set

    @Column(name = "teacher_id")
    var teacherId: Long? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "exam_type")
    var examType: ExamType? = null
        protected set

    @Column(name = "description")
    var description: String? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: OfferingStatus = OfferingStatus.ACTIVE
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
        protected set

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
        protected set

    @OneToMany(
        mappedBy = "offering",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    private val _groupLinks: MutableList<OfferingGroupLink> = mutableListOf()

    val groupLinks: List<OfferingGroupLink>
        get() = _groupLinks.toList()

    fun rename(newTitle: String) {
        require(newTitle.isNotBlank()) { "Offering title must not be blank" }
        this.title = newTitle.trim()
        touch()
    }

    fun assignTeacher(teacherId: Long?) {
        this.teacherId = teacherId
        touch()
    }

    fun changeExamType(examType: ExamType?) {
        this.examType = examType
        touch()
    }

    fun updateDescription(description: String?) {
        this.description = description?.trim()?.takeIf { it.isNotBlank() }
        touch()
    }

    fun updateFaculty(faculty: String?) {
        this.faculty = faculty?.trim()?.takeIf { it.isNotBlank() }
        touch()
    }

    fun archive() {
        this.status = OfferingStatus.ARCHIVED
        touch()
    }

    fun attachGroup(groupId: Long): OfferingGroupLink {
        val existing = _groupLinks.find { it.groupId == groupId }
        if (existing != null) return existing
        val link = OfferingGroupLink.create(this, groupId)
        _groupLinks.add(link)
        touch()
        return link
    }

    fun detachGroup(groupId: Long) {
        _groupLinks.removeIf { it.groupId == groupId }
        touch()
    }

    fun groupIds(): List<Long> = _groupLinks.map { it.groupId }

    private fun touch() {
        this.updatedAt = Instant.now()
    }

    companion object {
        fun create(
            title: String,
            faculty: String?,
            semester: Semester,
            academicYear: String,
            teacherId: Long?,
            examType: ExamType?,
            description: String?,
        ): DisciplineOffering {
            require(title.isNotBlank()) { "Offering title must not be blank" }
            require(academicYear.isNotBlank()) { "Academic year must not be blank" }
            return DisciplineOffering().apply {
                this.title = title.trim()
                this.faculty = faculty?.trim()?.takeIf { it.isNotBlank() }
                this.semester = semester
                this.academicYear = academicYear.trim()
                this.teacherId = teacherId
                this.examType = examType
                this.description = description?.trim()?.takeIf { it.isNotBlank() }
                this.status = OfferingStatus.ACTIVE
                val now = Instant.now()
                this.createdAt = now
                this.updatedAt = now
            }
        }
    }
}
