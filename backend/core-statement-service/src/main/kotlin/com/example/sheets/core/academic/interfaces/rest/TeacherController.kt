package com.example.sheets.core.academic.interfaces.rest

import com.example.sheets.core.academic.application.CreateTeacherCommand
import com.example.sheets.core.academic.application.TeacherApplicationService
import com.example.sheets.core.academic.application.UpdateTeacherCommand
import com.example.sheets.core.academic.interfaces.rest.dto.CreateTeacherRequest
import com.example.sheets.core.academic.interfaces.rest.dto.TeacherResponse
import com.example.sheets.core.academic.interfaces.rest.dto.UpdateTeacherRequest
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
@RequestMapping("/api/teachers")
class TeacherController(
    private val service: TeacherApplicationService,
) {
    @PostMapping
    fun create(
        @Valid @RequestBody request: CreateTeacherRequest,
    ): ResponseEntity<TeacherResponse> {
        val created =
            service.create(
                CreateTeacherCommand(request.fullName, request.email, request.department),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(TeacherResponse.from(created))
    }

    @GetMapping
    fun list(): List<TeacherResponse> = service.findAll().map(TeacherResponse::from)

    @GetMapping("/{id}")
    fun get(
        @PathVariable id: Long,
    ): TeacherResponse = TeacherResponse.from(service.findById(id))

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @RequestBody request: UpdateTeacherRequest,
    ): TeacherResponse =
        TeacherResponse.from(
            service.update(id, UpdateTeacherCommand(request.fullName, request.email, request.department)),
        )

    @DeleteMapping("/{id}")
    fun delete(
        @PathVariable id: Long,
    ): ResponseEntity<Void> {
        service.delete(id)
        return ResponseEntity.noContent().build()
    }
}
