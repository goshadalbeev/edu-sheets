package com.example.sheets.core.export.interfaces.rest

import com.example.sheets.core.export.application.ExportApplicationService
import com.example.sheets.core.export.application.RequestExportCommand
import com.example.sheets.core.export.infrastructure.AuthServiceClient
import com.example.sheets.core.export.interfaces.rest.dto.ExportJobResponse
import com.example.sheets.core.export.interfaces.rest.dto.RequestExportRequest
import com.example.sheets.core.export.interfaces.rest.dto.StatementExportResponse
import com.example.sheets.core.infrastructure.security.JwtService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class ExportController(
    private val service: ExportApplicationService,
    private val authServiceClient: AuthServiceClient,
    private val jwtService: JwtService,
) {
    @PostMapping("/statements/{id}/export")
    fun request(
        @PathVariable id: Long,
        @Valid @RequestBody request: RequestExportRequest?,
        @RequestHeader(value = "Authorization", required = false) authHeader: String?,
    ): ResponseEntity<ExportJobResponse> {
        val authorEmail = jwtService.extractEmail(authHeader)
        val googleAccountEmail = authServiceClient.getGoogleAccountEmail(authorEmail)

        val command =
            RequestExportCommand(
                statementInstanceId = id,
                providerType = request?.providerType ?: com.example.sheets.core.export.contract.ProviderType.GOOGLE_SHEETS,
                requestedBy = request?.requestedBy,
                authorEmail = authorEmail,
                googleAccountEmail = googleAccountEmail,
            )
        val job = service.requestExport(command)
        return ResponseEntity.status(HttpStatus.CREATED).body(ExportJobResponse.from(job))
    }

    @GetMapping("/export-jobs/{id}")
    fun getJob(
        @PathVariable id: Long,
    ): ExportJobResponse {
        val (job, export) = service.findJobWithExport(id)
        return ExportJobResponse.from(job, export)
    }

    @GetMapping("/export-jobs")
    fun listJobs(): List<ExportJobResponse> = service.findAllJobsWithExports().map { (job, export) -> ExportJobResponse.from(job, export) }

    @GetMapping("/statements/{id}/exports")
    fun listExports(
        @PathVariable id: Long,
    ): List<StatementExportResponse> = service.findExportsForStatement(id).map(StatementExportResponse::from)
}
