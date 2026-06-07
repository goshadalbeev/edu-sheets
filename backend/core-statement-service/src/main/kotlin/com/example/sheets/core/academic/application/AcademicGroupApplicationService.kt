package com.example.sheets.core.academic.application

import com.example.sheets.core.academic.domain.model.AcademicGroup
import com.example.sheets.core.academic.domain.repository.AcademicGroupRepository
import com.example.sheets.core.academic.domain.repository.StudentRepository
import com.example.sheets.core.academic.interfaces.rest.dto.AcademicGroupResponse
import com.example.sheets.core.academic.interfaces.rest.dto.GroupStatsResponse
import com.example.sheets.core.academic.interfaces.rest.dto.PageResponse
import com.example.sheets.core.academic.interfaces.rest.dto.StudentResponse
import com.example.sheets.core.common.AcademicGroupStatus
import com.example.sheets.core.common.exception.ConflictException
import com.example.sheets.core.common.exception.NotFoundException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional
class AcademicGroupApplicationService(
    private val groups: AcademicGroupRepository,
    private val students: StudentRepository,
) {
    fun create(command: CreateGroupCommand): AcademicGroup {
        groups.findByCode(command.code)?.let {
            throw ConflictException("Group with code=${command.code} already exists (id=${it.id})")
        }
        val group = AcademicGroup.create(command.code, command.title, command.faculty)
        return groups.save(group)
    }

    fun update(
        id: Long,
        command: UpdateGroupCommand,
    ): AcademicGroup {
        val group = loadRequired(id)
        command.title?.let { group.rename(it) }
        if (command.hasFacultyUpdate) group.changeFaculty(command.faculty)
        command.archive?.let { if (it) group.archive() else group.activate() }
        return groups.save(group)
    }

    fun enrollStudent(
        groupId: Long,
        studentId: Long,
    ): AcademicGroup {
        val group = loadRequired(groupId)
        if (!students.existsById(studentId)) throw NotFoundException("Student id=$studentId not found")
        group.enroll(studentId)
        return groups.save(group)
    }

    fun expelStudent(
        groupId: Long,
        studentId: Long,
    ): AcademicGroup {
        val group = loadRequired(groupId)
        group.expel(studentId)
        return groups.save(group)
    }

    fun batchMembers(
        groupId: Long,
        add: List<Long>,
        remove: List<Long>,
    ): AcademicGroup {
        val group = loadRequired(groupId)

        if (add.isNotEmpty()) {
            val existingIds = students.findAllByIds(add).map { it.id!! }.toSet()
            val missing = add.filter { it !in existingIds }
            if (missing.isNotEmpty()) throw NotFoundException("Students not found: $missing")
        }

        add.forEach { group.enroll(it) }
        remove.forEach { group.expel(it) }

        return groups.save(group)
    }

    @Transactional(readOnly = true)
    fun findById(id: Long): AcademicGroup = loadRequired(id)

    @Transactional(readOnly = true)
    fun findAll(): List<AcademicGroup> = groups.findAll()

    @Transactional(readOnly = true)
    fun findPaged(command: PagedGroupsQuery): PageResponse<AcademicGroupResponse> {
        val direction = if (command.sortDir.equals("desc", ignoreCase = true)) Sort.Direction.DESC else Sort.Direction.ASC
        val sortField =
            when (command.sort) {
                "memberCount", "members" -> "id"
                "faculty" -> "faculty"
                "status" -> "status"
                "createdAt" -> "createdAt"
                else -> "code"
            }
        val pageable = PageRequest.of(command.page, command.size, Sort.by(direction, sortField))
        val page =
            groups.findPagedFiltered(
                q = command.q?.takeIf { it.isNotBlank() },
                faculty = command.faculty?.takeIf { it.isNotBlank() },
                pageable = pageable,
            )
        return PageResponse(
            content = page.content.map { AcademicGroupResponse.from(it) },
            totalElements = page.totalElements,
            totalPages = page.totalPages,
            page = page.number,
            size = page.size,
        )
    }

    @Transactional(readOnly = true)
    fun stats(): GroupStatsResponse {
        val all = groups.findAll()
        val total = all.size.toLong()
        val active = all.count { it.status == AcademicGroupStatus.ACTIVE }.toLong()
        return GroupStatsResponse(
            total = total,
            active = active,
            archived = total - active,
            withoutMembers = groups.countWithoutActiveMembers(),
        )
    }

    @Transactional(readOnly = true)
    fun findMembers(
        groupId: Long,
        command: PagedGroupMembersQuery,
    ): PageResponse<StudentResponse> {
        loadRequired(groupId)

        val direction = if (command.sortDir.equals("desc", ignoreCase = true)) Sort.Direction.DESC else Sort.Direction.ASC
        val pageable = PageRequest.of(command.page, command.size, Sort.by(direction, "fullName"))

        val page =
            students.findPagedFiltered(
                q = command.q?.takeIf { it.isNotBlank() },
                active = command.active,
                groupId = groupId,
                pageable = pageable,
            )

        val studentIds = page.content.mapNotNull { it.id }
        val groupCodesMap =
            if (studentIds.isNotEmpty()) {
                groups
                    .findStudentGroupCodes(studentIds)
                    .groupBy({ row -> (row[0] as Number).toLong() }, { row -> row[1] as String })
            } else {
                emptyMap()
            }

        return PageResponse(
            content = page.content.map { s -> StudentResponse.from(s, groupCodesMap[s.id!!] ?: emptyList()) },
            totalElements = page.totalElements,
            totalPages = page.totalPages,
            page = page.number,
            size = page.size,
        )
    }

    fun delete(id: Long) {
        if (!groups.existsById(id)) return
        groups.deleteById(id)
    }

    private fun loadRequired(id: Long): AcademicGroup =
        groups.findByIdOrNull(id) ?: throw NotFoundException("AcademicGroup id=$id not found")
}

data class CreateGroupCommand(
    val code: String,
    val title: String,
    val faculty: String?,
)

data class UpdateGroupCommand(
    val title: String?,
    val faculty: String?,
    val hasFacultyUpdate: Boolean,
    val archive: Boolean?,
)

data class PagedGroupsQuery(
    val q: String? = null,
    val faculty: String? = null,
    val page: Int = 0,
    val size: Int = 50,
    val sort: String = "code",
    val sortDir: String = "asc",
)

data class PagedGroupMembersQuery(
    val q: String? = null,
    val active: Boolean? = null,
    val page: Int = 0,
    val size: Int = 50,
    val sortDir: String = "asc",
)
