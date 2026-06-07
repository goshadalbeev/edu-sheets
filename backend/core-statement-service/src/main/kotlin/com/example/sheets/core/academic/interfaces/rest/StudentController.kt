package com.example.sheets.core.academic.interfaces.rest

import com.example.sheets.core.academic.application.CreateStudentCommand
import com.example.sheets.core.academic.application.PagedStudentsQuery
import com.example.sheets.core.academic.application.StudentApplicationService
import com.example.sheets.core.academic.application.UpdateStudentCommand
import com.example.sheets.core.academic.interfaces.rest.dto.BulkResult
import com.example.sheets.core.academic.interfaces.rest.dto.BulkStudentsRequest
import com.example.sheets.core.academic.interfaces.rest.dto.CreateStudentRequest
import com.example.sheets.core.academic.interfaces.rest.dto.ImportStudentResult
import com.example.sheets.core.academic.interfaces.rest.dto.PageResponse
import com.example.sheets.core.academic.interfaces.rest.dto.SetStudentStatusRequest
import com.example.sheets.core.academic.interfaces.rest.dto.StudentResponse
import com.example.sheets.core.academic.interfaces.rest.dto.StudentStatsResponse
import com.example.sheets.core.academic.interfaces.rest.dto.UpdateStudentRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

@RestController
@RequestMapping("/api/students")
class StudentController(
    private val service: StudentApplicationService,
) {
    @GetMapping("/paged")
    fun listPaged(
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) active: Boolean?,
        @RequestParam(required = false) groupId: Long?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "50") size: Int,
        @RequestParam(defaultValue = "fullName") sort: String,
        @RequestParam(defaultValue = "asc") sortDir: String,
    ): PageResponse<StudentResponse> =
        service.findPaged(
            PagedStudentsQuery(
                q = q,
                active = active,
                groupId = groupId,
                page = page,
                size = size.coerceAtMost(200),
                sort = sort,
                sortDir = sortDir,
            ),
        )

    @GetMapping("/stats")
    fun stats(): StudentStatsResponse = service.stats()

    @PostMapping
    fun create(
        @Valid @RequestBody request: CreateStudentRequest,
    ): ResponseEntity<StudentResponse> {
        val created =
            service.create(
                CreateStudentCommand(
                    fullName = request.fullName,
                    email = request.email,
                    subgroup = request.subgroup,
                    studentBookNumber = request.studentBookNumber,
                ),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(StudentResponse.from(created))
    }

    @GetMapping
    fun list(): List<StudentResponse> = service.findAll().map { StudentResponse.from(it) }

    @GetMapping("/{id}")
    fun get(
        @PathVariable id: Long,
    ): StudentResponse = StudentResponse.from(service.findById(id))

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @RequestBody request: UpdateStudentRequest,
    ): StudentResponse =
        StudentResponse.from(
            service.update(
                id,
                UpdateStudentCommand(
                    fullName = request.fullName,
                    email = request.email,
                    hasEmailUpdate = request.setEmail,
                    subgroup = request.subgroup,
                    hasSubgroupUpdate = request.setSubgroup,
                    studentBookNumber = request.studentBookNumber,
                    hasStudentBookNumberUpdate = request.setStudentBookNumber,
                    active = request.active,
                ),
            ),
        )

    @PatchMapping("/{id}/status")
    fun setStatus(
        @PathVariable id: Long,
        @Valid @RequestBody request: SetStudentStatusRequest,
    ): StudentResponse = StudentResponse.from(service.setStatus(id, request.active))

    @PostMapping(":bulk")
    fun bulk(
        @Valid @RequestBody request: BulkStudentsRequest,
    ): BulkResult = service.bulkOp(request.ids, request.operation)

    @PostMapping("/import", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun importExcel(
        @RequestParam("file") file: MultipartFile,
    ): ImportStudentResult = service.importFromExcel(file)

    @DeleteMapping("/{id}")
    fun delete(
        @PathVariable id: Long,
    ): ResponseEntity<Void> {
        service.delete(id)
        return ResponseEntity.noContent().build()
    }
}
