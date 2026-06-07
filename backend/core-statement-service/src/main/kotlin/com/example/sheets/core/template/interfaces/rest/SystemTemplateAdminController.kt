package com.example.sheets.core.template.interfaces.rest

import com.example.sheets.core.template.application.SystemTemplateAdminService
import com.example.sheets.core.template.infrastructure.bootstrap.SystemTemplateApplicator
import com.example.sheets.core.template.interfaces.rest.dto.SystemTemplateSpecRequest
import com.example.sheets.core.template.interfaces.rest.dto.TemplateResponse
import com.example.sheets.core.template.interfaces.rest.dto.toSystemTemplateSpec
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/admin/system-templates")
class SystemTemplateAdminController(
    private val service: SystemTemplateAdminService,
) {
    @PostMapping
    fun seed(
        @Valid @RequestBody request: SystemTemplateSpecRequest,
    ): ResponseEntity<SeedResultResponse> {
        val spec = request.toSystemTemplateSpec()
        return when (val result = service.seed(spec)) {
            is SystemTemplateApplicator.ApplyResult.Created -> {
                ResponseEntity.status(HttpStatus.CREATED).body(
                    SeedResultResponse(
                        result = "CREATED",
                        templateId = result.templateId,
                        versionId = result.versionId,
                    ),
                )
            }

            is SystemTemplateApplicator.ApplyResult.AlreadyExists -> {
                ResponseEntity.ok(
                    SeedResultResponse(
                        result = "ALREADY_EXISTS",
                        templateId = result.templateId,
                        versionId = null,
                    ),
                )
            }
        }
    }

    @PostMapping("/{code}/reapply")
    fun reapply(
        @PathVariable code: String,
        @Valid @RequestBody request: SystemTemplateSpecRequest,
    ): ReapplyResultResponse {
        require(request.code == code) {
            "URL code='$code' does not match body code='${request.code}'"
        }
        val result = service.reapply(request.toSystemTemplateSpec())
        return ReapplyResultResponse(
            templateId = result.templateId,
            versionId = result.versionId,
            groupCount = result.groupCount,
            validationCount = result.validationCount,
            conditionalFormattingCount = result.conditionalFormattingCount,
        )
    }

    @DeleteMapping("/{code}")
    fun delete(
        @PathVariable code: String,
    ): ResponseEntity<Void> {
        service.delete(code)
        return ResponseEntity.noContent().build()
    }

    @GetMapping
    fun list(): List<TemplateResponse> = service.listAll().map(TemplateResponse::from)
}

data class SeedResultResponse(
    val result: String,
    val templateId: Long,
    val versionId: Long?,
)

data class ReapplyResultResponse(
    val templateId: Long,
    val versionId: Long,
    val groupCount: Int,
    val validationCount: Int,
    val conditionalFormattingCount: Int,
)
