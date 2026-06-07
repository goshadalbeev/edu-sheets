package com.example.sheets.core.academic.interfaces.rest

import com.example.sheets.core.academic.application.CreateOfferingCommand
import com.example.sheets.core.academic.application.DisciplineOfferingApplicationService
import com.example.sheets.core.academic.application.UpdateOfferingCommand
import com.example.sheets.core.academic.interfaces.rest.dto.AttachGroupRequest
import com.example.sheets.core.academic.interfaces.rest.dto.CreateOfferingRequest
import com.example.sheets.core.academic.interfaces.rest.dto.DisciplineOfferingResponse
import com.example.sheets.core.academic.interfaces.rest.dto.UpdateOfferingRequest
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
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/offerings")
class DisciplineOfferingController(
    private val service: DisciplineOfferingApplicationService,
) {
    @PostMapping
    fun create(
        @Valid @RequestBody request: CreateOfferingRequest,
    ): ResponseEntity<DisciplineOfferingResponse> {
        val created =
            service.create(
                CreateOfferingCommand(
                    title = request.title,
                    faculty = request.faculty,
                    semester = request.semester,
                    academicYear = request.academicYear,
                    teacherId = request.teacherId,
                    examType = request.examType,
                    description = request.description,
                ),
            )
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(DisciplineOfferingResponse.from(created))
    }

    @GetMapping
    fun list(): List<DisciplineOfferingResponse> = service.findAll().map(DisciplineOfferingResponse::from)

    @GetMapping("/{id}")
    fun get(
        @PathVariable id: Long,
    ): DisciplineOfferingResponse = DisciplineOfferingResponse.from(service.findById(id))

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @RequestBody request: UpdateOfferingRequest,
    ): DisciplineOfferingResponse =
        DisciplineOfferingResponse.from(
            service.update(
                id,
                UpdateOfferingCommand(
                    title = request.title,
                    faculty = request.faculty,
                    hasFacultyUpdate = request.setFaculty,
                    teacherId = request.teacherId,
                    hasTeacherUpdate = request.setTeacherId,
                    examType = request.examType,
                    hasExamTypeUpdate = request.setExamType,
                    description = request.description,
                    hasDescriptionUpdate = request.setDescription,
                    archive = request.archive,
                ),
            ),
        )

    @PostMapping("/{id}/groups")
    fun attachGroup(
        @PathVariable id: Long,
        @RequestBody request: AttachGroupRequest,
    ): DisciplineOfferingResponse = DisciplineOfferingResponse.from(service.attachGroup(id, request.groupId))

    @DeleteMapping("/{id}/groups/{groupId}")
    fun detachGroup(
        @PathVariable id: Long,
        @PathVariable groupId: Long,
    ): DisciplineOfferingResponse = DisciplineOfferingResponse.from(service.detachGroup(id, groupId))

    @DeleteMapping("/{id}")
    fun delete(
        @PathVariable id: Long,
    ): ResponseEntity<Void> {
        service.delete(id)
        return ResponseEntity.noContent().build()
    }
}
