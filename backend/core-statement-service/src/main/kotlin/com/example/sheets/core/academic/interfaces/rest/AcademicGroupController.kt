package com.example.sheets.core.academic.interfaces.rest

import com.example.sheets.core.academic.application.AcademicGroupApplicationService
import com.example.sheets.core.academic.application.CreateGroupCommand
import com.example.sheets.core.academic.application.PagedGroupMembersQuery
import com.example.sheets.core.academic.application.PagedGroupsQuery
import com.example.sheets.core.academic.application.UpdateGroupCommand
import com.example.sheets.core.academic.interfaces.rest.dto.AcademicGroupResponse
import com.example.sheets.core.academic.interfaces.rest.dto.BatchGroupMembersRequest
import com.example.sheets.core.academic.interfaces.rest.dto.CreateGroupRequest
import com.example.sheets.core.academic.interfaces.rest.dto.GroupStatsResponse
import com.example.sheets.core.academic.interfaces.rest.dto.PageResponse
import com.example.sheets.core.academic.interfaces.rest.dto.StudentResponse
import com.example.sheets.core.academic.interfaces.rest.dto.UpdateGroupRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/groups")
class AcademicGroupController(
    private val service: AcademicGroupApplicationService,
) {
    @GetMapping("/paged")
    fun listPaged(
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) faculty: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "50") size: Int,
        @RequestParam(defaultValue = "code") sort: String,
        @RequestParam(defaultValue = "asc") sortDir: String,
    ): PageResponse<AcademicGroupResponse> =
        service.findPaged(
            PagedGroupsQuery(
                q = q,
                faculty = faculty,
                page = page,
                size = size.coerceAtMost(200),
                sort = sort,
                sortDir = sortDir,
            ),
        )

    @GetMapping("/stats")
    fun stats(): GroupStatsResponse = service.stats()

    @PostMapping
    fun create(
        @Valid @RequestBody request: CreateGroupRequest,
    ): ResponseEntity<AcademicGroupResponse> {
        val created = service.create(CreateGroupCommand(request.code, request.title, request.faculty))
        return ResponseEntity.status(HttpStatus.CREATED).body(AcademicGroupResponse.from(created))
    }

    @GetMapping
    fun list(): List<AcademicGroupResponse> = service.findAll().map(AcademicGroupResponse::from)

    @GetMapping("/{id}")
    fun get(
        @PathVariable id: Long,
    ): AcademicGroupResponse = AcademicGroupResponse.from(service.findById(id))

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @RequestBody request: UpdateGroupRequest,
    ): AcademicGroupResponse =
        AcademicGroupResponse.from(
            service.update(
                id,
                UpdateGroupCommand(
                    title = request.title,
                    faculty = request.faculty,
                    hasFacultyUpdate = request.setFaculty,
                    archive = request.archive,
                ),
            ),
        )

    @PostMapping("/{id}/students/{studentId}")
    fun enroll(
        @PathVariable id: Long,
        @PathVariable studentId: Long,
    ): AcademicGroupResponse = AcademicGroupResponse.from(service.enrollStudent(id, studentId))

    @DeleteMapping("/{id}/students/{studentId}")
    fun expel(
        @PathVariable id: Long,
        @PathVariable studentId: Long,
    ): AcademicGroupResponse = AcademicGroupResponse.from(service.expelStudent(id, studentId))

    @PostMapping("/{id}/students:batch")
    fun batchMembers(
        @PathVariable id: Long,
        @Valid @RequestBody request: BatchGroupMembersRequest,
    ): AcademicGroupResponse =
        AcademicGroupResponse.from(
            service.batchMembers(id, request.add, request.remove),
        )

    @GetMapping("/{id}/members")
    fun listMembers(
        @PathVariable id: Long,
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) active: Boolean?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "50") size: Int,
        @RequestParam(defaultValue = "asc") sortDir: String,
    ): PageResponse<StudentResponse> =
        service.findMembers(
            id,
            PagedGroupMembersQuery(
                q = q,
                active = active,
                page = page,
                size = size.coerceAtMost(200),
                sortDir = sortDir,
            ),
        )

    @DeleteMapping("/{id}")
    fun delete(
        @PathVariable id: Long,
    ): ResponseEntity<Void> {
        service.delete(id)
        return ResponseEntity.noContent().build()
    }
}
