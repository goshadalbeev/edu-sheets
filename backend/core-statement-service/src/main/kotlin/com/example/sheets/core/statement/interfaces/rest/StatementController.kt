package com.example.sheets.core.statement.interfaces.rest

import com.example.sheets.core.common.exception.GoogleAccountNotConnectedException
import com.example.sheets.core.common.exception.NotFoundException
import com.example.sheets.core.export.contract.ProviderType
import com.example.sheets.core.export.contract.RenderPlan
import com.example.sheets.core.export.domain.repository.StatementExportRepository
import com.example.sheets.core.export.infrastructure.AuthServiceClient
import com.example.sheets.core.export.infrastructure.rest.GoogleExportClient
import com.example.sheets.core.infrastructure.security.JwtService
import com.example.sheets.core.statement.application.GenerateStatementCommand
import com.example.sheets.core.statement.application.StatementApplicationService
import com.example.sheets.core.statement.interfaces.rest.dto.GenerateStatementRequest
import com.example.sheets.core.statement.interfaces.rest.dto.StatementCellResponse
import com.example.sheets.core.statement.interfaces.rest.dto.StatementResponse
import com.example.sheets.core.statement.interfaces.rest.dto.StatementStructureResponse
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/statements")
class StatementController(
    private val service: StatementApplicationService,
    private val statementExports: StatementExportRepository,
    private val googleExportClient: GoogleExportClient,
    private val authServiceClient: AuthServiceClient,
    private val jwtService: JwtService,
) {
    @PostMapping("/generate")
    fun generate(
        @Valid @RequestBody request: GenerateStatementRequest,
    ): ResponseEntity<StatementResponse> {
        val instance =
            service.generate(
                GenerateStatementCommand(
                    templateVersionId = request.templateVersionId,
                    disciplineOfferingId = request.disciplineOfferingId,
                    mode = request.mode,
                    title = request.title,
                    createdBy = request.createdBy,
                ),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(StatementResponse.from(instance))
    }

    @GetMapping
    fun list(): List<StatementResponse> = service.findAll().map(StatementResponse::from)

    @GetMapping("/{id}")
    fun get(
        @PathVariable id: Long,
    ): StatementResponse = StatementResponse.from(service.findById(id))

    @GetMapping("/{id}/structure")
    fun structure(
        @PathVariable id: Long,
    ): StatementStructureResponse = service.findStructureById(id)

    @GetMapping("/{id}/cells")
    fun cells(
        @PathVariable id: Long,
    ): List<StatementCellResponse> = service.findCellsById(id)

    @GetMapping("/{id}/render-plan")
    fun renderPlan(
        @PathVariable id: Long,
    ): RenderPlan = service.compileRenderPlan(id)

    @DeleteMapping("/{id}")
    fun archive(
        @PathVariable id: Long,
    ): StatementResponse = StatementResponse.from(service.archive(id))

    @PostMapping("/{id}/sync-from-google")
    fun syncFromGoogle(
        @PathVariable id: Long,
        @RequestHeader(value = "Authorization", required = false) authHeader: String?,
    ): ResponseEntity<Map<String, Int>> {
        val userEmail = jwtService.extractEmail(authHeader)
        requireNotNull(userEmail) {
            "Authorization header with valid JWT is required for sync-from-google"
        }

        val googleAccountEmail =
            authServiceClient.getGoogleAccountEmail(userEmail)
                ?: throw GoogleAccountNotConnectedException(
                    "User '$userEmail' has not connected a Google account — " +
                        "open Settings and click 'Connect Google account'.",
                )

        val export =
            statementExports.findByStatementInstanceIdAndProviderType(id, ProviderType.GOOGLE_SHEETS)
                ?: throw NotFoundException("No Google Sheets export found for statement id=$id")

        val externalDocumentId =
            export.externalDocumentId
                ?: throw NotFoundException("Statement id=$id has no externalDocumentId yet — export may still be in progress")

        val updates = googleExportClient.readValues(externalDocumentId, id, googleAccountEmail)
        val appliedCount = service.applyReverseSync(id, updates)
        return ResponseEntity.ok(mapOf("appliedCount" to appliedCount))
    }
}
