package com.example.sheets.core.academic.interfaces.rest.dto

import com.example.sheets.core.academic.domain.model.AcademicGroup
import com.example.sheets.core.academic.domain.model.DisciplineOffering
import com.example.sheets.core.academic.domain.model.Student
import com.example.sheets.core.academic.domain.model.Teacher
import com.example.sheets.core.common.AcademicGroupStatus
import com.example.sheets.core.common.ExamType
import com.example.sheets.core.common.OfferingStatus
import com.example.sheets.core.common.Semester
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import java.time.Instant

data class PageResponse<T>(
    val content: List<T>,
    val totalElements: Long,
    val totalPages: Int,
    val page: Int,
    val size: Int,
)

data class TeacherResponse(
    val id: Long,
    val fullName: String,
    val email: String?,
    val department: String?,
    val createdAt: Instant,
) {
    companion object {
        fun from(teacher: Teacher) =
            TeacherResponse(
                id = teacher.id!!,
                fullName = teacher.fullName,
                email = teacher.email,
                department = teacher.department,
                createdAt = teacher.createdAt,
            )
    }
}

data class CreateTeacherRequest(
    @field:NotBlank val fullName: String,
    val email: String?,
    val department: String?,
)

data class UpdateTeacherRequest(
    val fullName: String?,
    val email: String?,
    val department: String?,
)

data class StudentResponse(
    val id: Long,
    val fullName: String,
    val email: String?,
    val active: Boolean,
    val subgroup: String?,
    val studentBookNumber: String?,
    val groupCodes: List<String> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(
            student: Student,
            groupCodes: List<String> = emptyList(),
        ) = StudentResponse(
            id = student.id!!,
            fullName = student.fullName,
            email = student.email,
            active = student.active,
            subgroup = student.subgroup,
            studentBookNumber = student.studentBookNumber,
            groupCodes = groupCodes,
            createdAt = student.createdAt,
            updatedAt = student.updatedAt,
        )
    }
}

data class CreateStudentRequest(
    @field:NotBlank val fullName: String,
    val email: String?,
    val subgroup: String?,
    val studentBookNumber: String?,
)

data class UpdateStudentRequest(
    val fullName: String?,
    val email: String?,
    val setEmail: Boolean = false,
    val subgroup: String?,
    val setSubgroup: Boolean = false,
    val studentBookNumber: String?,
    val setStudentBookNumber: Boolean = false,
    val active: Boolean?,
)

data class SetStudentStatusRequest(
    @field:NotNull val active: Boolean,
)

data class BulkStudentsRequest(
    @field:NotEmpty val ids: List<Long>,
    @field:NotBlank val operation: String,
)

data class BulkResult(
    val requested: Int,
    val affected: Int,
    val skipped: Int,
)

data class StudentStatsResponse(
    val total: Long,
    val active: Long,
    val inactive: Long,
    val withEmail: Long,
    val orphan: Long,
)

data class ImportStudentResult(
    val created: Int,
    val skipped: Int,
    val errors: List<String>,
)

data class AcademicGroupResponse(
    val id: Long,
    val code: String,
    val title: String,
    val faculty: String?,
    val status: AcademicGroupStatus,
    val memberCount: Int,
    val createdAt: Instant,
    val activeStudentIds: List<Long>,
) {
    companion object {
        fun from(group: AcademicGroup) =
            AcademicGroupResponse(
                id = group.id!!,
                code = group.code,
                title = group.title,
                faculty = group.faculty,
                status = group.status,
                memberCount = group.activeStudentIds().size,
                createdAt = group.createdAt,
                activeStudentIds = group.activeStudentIds(),
            )
    }
}

data class CreateGroupRequest(
    @field:NotBlank val code: String,
    @field:NotBlank val title: String,
    val faculty: String?,
)

data class UpdateGroupRequest(
    val title: String?,
    val faculty: String?,
    val setFaculty: Boolean = false,
    val archive: Boolean?,
)

data class BatchGroupMembersRequest(
    val add: List<Long> = emptyList(),
    val remove: List<Long> = emptyList(),
)

data class GroupStatsResponse(
    val total: Long,
    val active: Long,
    val archived: Long,
    val withoutMembers: Long,
)

data class DisciplineOfferingResponse(
    val id: Long,
    val title: String,
    val faculty: String?,
    val semester: Semester,
    val academicYear: String,
    val teacherId: Long?,
    val examType: ExamType?,
    val description: String?,
    val status: OfferingStatus,
    val groupIds: List<Long>,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(offering: DisciplineOffering) =
            DisciplineOfferingResponse(
                id = offering.id!!,
                title = offering.title,
                faculty = offering.faculty,
                semester = offering.semester,
                academicYear = offering.academicYear,
                teacherId = offering.teacherId,
                examType = offering.examType,
                description = offering.description,
                status = offering.status,
                groupIds = offering.groupIds(),
                createdAt = offering.createdAt,
                updatedAt = offering.updatedAt,
            )
    }
}

data class CreateOfferingRequest(
    @field:NotBlank val title: String,
    val faculty: String?,
    @field:NotNull val semester: Semester,
    @field:NotBlank val academicYear: String,
    val teacherId: Long?,
    val examType: ExamType?,
    val description: String?,
)

data class UpdateOfferingRequest(
    val title: String?,
    val faculty: String?,
    val setFaculty: Boolean = false,
    val semester: Semester?,
    val academicYear: String?,
    val teacherId: Long?,
    val setTeacherId: Boolean = false,
    val examType: ExamType?,
    val setExamType: Boolean = false,
    val description: String?,
    val setDescription: Boolean = false,
    val status: OfferingStatus?,
    val archive: Boolean?,
)

data class AttachGroupRequest(
    val groupId: Long,
)
