package com.example.sheets.core.academic.application

import com.example.sheets.core.academic.domain.model.Student
import com.example.sheets.core.academic.domain.repository.AcademicGroupRepository
import com.example.sheets.core.academic.domain.repository.StudentRepository
import com.example.sheets.core.academic.interfaces.rest.dto.BulkResult
import com.example.sheets.core.academic.interfaces.rest.dto.ImportStudentResult
import com.example.sheets.core.academic.interfaces.rest.dto.PageResponse
import com.example.sheets.core.academic.interfaces.rest.dto.StudentResponse
import com.example.sheets.core.academic.interfaces.rest.dto.StudentStatsResponse
import com.example.sheets.core.common.exception.ConflictException
import com.example.sheets.core.common.exception.NotFoundException
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile

@Service
@Transactional
class StudentApplicationService(
    private val students: StudentRepository,
    private val groups: AcademicGroupRepository,
) {
    fun create(command: CreateStudentCommand): Student {
        command.email?.let { email ->
            students.findByEmailIgnoreCase(email)?.let {
                throw ConflictException("Student with email=$email already exists (id=${it.id})")
            }
        }
        val student =
            Student.create(
                fullName = command.fullName,
                email = command.email,
                subgroup = command.subgroup,
                studentBookNumber = command.studentBookNumber,
            )
        return students.save(student)
    }

    fun update(
        id: Long,
        command: UpdateStudentCommand,
    ): Student {
        val student = loadRequired(id)
        command.fullName?.let { student.rename(it) }
        if (command.hasEmailUpdate) student.updateContact(command.email)
        if (command.hasSubgroupUpdate) student.assignSubgroup(command.subgroup)
        if (command.hasStudentBookNumberUpdate) student.assignStudentBookNumber(command.studentBookNumber)
        command.active?.let { if (it) student.activate() else student.deactivate() }
        return students.save(student)
    }

    fun setStatus(
        id: Long,
        active: Boolean,
    ): Student {
        val student = loadRequired(id)
        if (active) student.activate() else student.deactivate()
        return students.save(student)
    }

    @Transactional(readOnly = true)
    fun findById(id: Long): Student = loadRequired(id)

    @Transactional(readOnly = true)
    fun findAll(): List<Student> = students.findAll()

    @Transactional(readOnly = true)
    fun findPaged(command: PagedStudentsQuery): PageResponse<StudentResponse> {
        val direction = if (command.sortDir.equals("desc", ignoreCase = true)) Sort.Direction.DESC else Sort.Direction.ASC
        val sortField =
            when (command.sort) {
                "email" -> "email"
                "active" -> "active"
                "createdAt" -> "createdAt"
                else -> "fullName"
            }
        val pageable = PageRequest.of(command.page, command.size, Sort.by(direction, sortField))
        val page =
            students.findPagedFiltered(
                q = command.q?.takeIf { it.isNotBlank() },
                active = command.active,
                groupId = command.groupId,
                pageable = pageable,
            )

        val studentIds = page.content.mapNotNull { it.id }
        val groupCodesMap = buildGroupCodesMap(studentIds)

        return PageResponse(
            content = page.content.map { s -> StudentResponse.from(s, groupCodesMap[s.id!!] ?: emptyList()) },
            totalElements = page.totalElements,
            totalPages = page.totalPages,
            page = page.number,
            size = page.size,
        )
    }

    @Transactional(readOnly = true)
    fun stats(): StudentStatsResponse {
        val active = students.countByActive(true)
        val inactive = students.countByActive(false)
        return StudentStatsResponse(
            total = active + inactive,
            active = active,
            inactive = inactive,
            withEmail = students.countWithEmail(),
            orphan = students.countOrphans(),
        )
    }

    fun bulkOp(
        ids: List<Long>,
        operation: String,
    ): BulkResult {
        val existing = students.findAllByIds(ids)
        val existingIds = existing.map { it.id!! }
        val skipped = ids.size - existingIds.size

        when (operation.uppercase()) {
            "ACTIVATE" -> {
                existing.forEach {
                    it.activate()
                    students.save(it)
                }
            }

            "DEACTIVATE" -> {
                existing.forEach {
                    it.deactivate()
                    students.save(it)
                }
            }

            "DELETE" -> {
                students.deleteAllByIdIn(existingIds)
            }

            else -> {
                throw IllegalArgumentException("Unknown bulk operation: $operation")
            }
        }

        return BulkResult(
            requested = ids.size,
            affected = existingIds.size,
            skipped = skipped,
        )
    }

    fun delete(id: Long) {
        if (!students.existsById(id)) return
        students.deleteById(id)
    }

    fun importFromExcel(file: MultipartFile): ImportStudentResult {
        var created = 0
        var skipped = 0
        val errors = mutableListOf<String>()

        XSSFWorkbook(file.inputStream).use { wb ->
            val sheet =
                wb.getSheetAt(0)
                    ?: return ImportStudentResult(created = 0, skipped = 0, errors = listOf("Файл не содержит листов"))

            for (rowIndex in 1..sheet.lastRowNum) {
                val row = sheet.getRow(rowIndex)
                if (row == null) {
                    skipped++
                    continue
                }

                val fullName = excelCellText(row, 0).trim()
                if (fullName.isBlank()) {
                    skipped++
                    continue
                }

                val email = excelCellText(row, 1).trim().takeIf { e -> e.isNotBlank() }

                try {
                    students.save(
                        Student.create(
                            fullName = fullName,
                            email = email,
                            subgroup = null,
                            studentBookNumber = null,
                        ),
                    )
                    created++
                } catch (e: Exception) {
                    errors.add("Строка ${rowIndex + 1}: ${e.message}")
                }
            }
        }

        return ImportStudentResult(
            created = created,
            skipped = skipped,
            errors = errors,
        )
    }

    private val dataFormatter = DataFormatter()

    private fun excelCellText(
        row: org.apache.poi.ss.usermodel.Row,
        index: Int,
    ): String = dataFormatter.formatCellValue(row.getCell(index))

    private fun loadRequired(id: Long): Student = students.findByIdOrNull(id) ?: throw NotFoundException("Student id=$id not found")

    private fun buildGroupCodesMap(studentIds: Collection<Long>): Map<Long, List<String>> {
        if (studentIds.isEmpty()) return emptyMap()
        val pairs = groups.findStudentGroupCodes(studentIds)
        return pairs
            .groupBy({ row -> (row[0] as Number).toLong() }, { row -> row[1] as String })
    }
}

data class CreateStudentCommand(
    val fullName: String,
    val email: String?,
    val subgroup: String?,
    val studentBookNumber: String?,
)

data class UpdateStudentCommand(
    val fullName: String?,
    val email: String?,
    val hasEmailUpdate: Boolean,
    val subgroup: String?,
    val hasSubgroupUpdate: Boolean,
    val studentBookNumber: String?,
    val hasStudentBookNumberUpdate: Boolean,
    val active: Boolean?,
)

data class PagedStudentsQuery(
    val q: String? = null,
    val active: Boolean? = null,
    val groupId: Long? = null,
    val page: Int = 0,
    val size: Int = 50,
    val sort: String = "fullName",
    val sortDir: String = "asc",
)
