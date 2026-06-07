package com.example.sheets.core.template.interfaces.rest

import com.example.sheets.core.template.application.CloneTemplateCommand
import com.example.sheets.core.template.application.CreateTemplateCommand
import com.example.sheets.core.template.application.TemplateApplicationService
import com.example.sheets.core.template.application.UpdateTemplateCommand
import com.example.sheets.core.template.interfaces.rest.dto.CloneTemplateRequest
import com.example.sheets.core.template.interfaces.rest.dto.CreateTemplateRequest
import com.example.sheets.core.template.interfaces.rest.dto.TemplateResponse
import com.example.sheets.core.template.interfaces.rest.dto.UpdateTemplateRequest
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
@RequestMapping("/api/templates")
class TemplateController(
    private val templateService: TemplateApplicationService,
) {
    @PostMapping
    fun create(
        @Valid @RequestBody request: CreateTemplateRequest,
    ): ResponseEntity<TemplateResponse> {
        val created =
            templateService.create(
                CreateTemplateCommand(
                    code = request.code,
                    title = request.title,
                    description = request.description,
                    authorName = request.authorName,
                ),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(TemplateResponse.from(created))
    }

    @GetMapping
    fun list(): List<TemplateResponse> = templateService.findAll().map(TemplateResponse::from)

    @GetMapping("/{id}")
    fun get(
        @PathVariable id: Long,
    ): TemplateResponse = TemplateResponse.from(templateService.findById(id))

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @RequestBody request: UpdateTemplateRequest,
    ): TemplateResponse =
        TemplateResponse.from(
            templateService.update(
                id,
                UpdateTemplateCommand(
                    title = request.title,
                    description = request.description,
                    hasDescriptionUpdate = request.setDescription,
                    authorName = request.authorName,
                    hasAuthorUpdate = request.setAuthor,
                ),
            ),
        )

    @PostMapping("/{id}/restore")
    fun restore(
        @PathVariable id: Long,
    ): TemplateResponse = TemplateResponse.from(templateService.restore(id))

    @PostMapping("/{id}/clone")
    fun clone(
        @PathVariable id: Long,
        @RequestBody request: CloneTemplateRequest,
    ): ResponseEntity<TemplateResponse> {
        val clone =
            templateService.cloneFrom(
                id,
                CloneTemplateCommand(
                    newCode = request.newCode,
                    newTitle = request.newTitle,
                    authorName = request.authorName,
                ),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(TemplateResponse.from(clone))
    }

    @DeleteMapping("/{id}")
    fun archiveOrDelete(
        @PathVariable id: Long,
        @RequestParam(value = "force", defaultValue = "false") force: Boolean,
    ): ResponseEntity<*> =
        if (force) {
            templateService.delete(id)
            ResponseEntity.noContent().build<Void>()
        } else {
            ResponseEntity.ok(TemplateResponse.from(templateService.archive(id)))
        }
}
