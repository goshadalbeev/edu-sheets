package com.example.sheets.core.export.interfaces.rest.dto

import com.example.sheets.core.export.contract.ExportJobStatus
import com.example.sheets.core.export.contract.ProviderType
import com.example.sheets.core.export.domain.model.ExportJob
import com.example.sheets.core.export.domain.model.StatementExport
import jakarta.validation.constraints.NotNull
import java.time.Instant

data class RequestExportRequest(
    @field:NotNull val statementInstanceId: Long,
    val providerType: ProviderType = ProviderType.GOOGLE_SHEETS,
    val requestedBy: String?,
)

data class ExportJobResponse(
    val id: Long,
    val statementInstanceId: Long,
    val providerType: ProviderType,
    val status: ExportJobStatus,
    val attemptCount: Int,
    val errorMessage: String?,
    val requestedAt: Instant,
    val startedAt: Instant?,
    val finishedAt: Instant?,
    val requestedBy: String?,
    val externalDocumentId: String? = null,
    val externalUrl: String? = null,
) {
    companion object {
        fun from(
            job: ExportJob,
            export: StatementExport? = null,
        ) = ExportJobResponse(
            id = job.id!!,
            statementInstanceId = job.statementInstanceId,
            providerType = job.providerType,
            status = job.status,
            attemptCount = job.attemptCount,
            errorMessage = job.errorMessage,
            requestedAt = job.requestedAt,
            startedAt = job.startedAt,
            finishedAt = job.finishedAt,
            requestedBy = job.requestedBy,
            externalDocumentId = export?.externalDocumentId,
            externalUrl = export?.externalUrl,
        )
    }
}

data class StatementExportResponse(
    val id: Long,
    val statementInstanceId: Long,
    val providerType: ProviderType,
    val externalDocumentId: String?,
    val externalUrl: String?,
    val providerStatus: String?,
    val providerMetadata: Map<String, String>?,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(export: StatementExport) =
            StatementExportResponse(
                id = export.id!!,
                statementInstanceId = export.statementInstanceId,
                providerType = export.providerType,
                externalDocumentId = export.externalDocumentId,
                externalUrl = export.externalUrl,
                providerStatus = export.providerStatus,
                providerMetadata = export.providerMetadata,
                createdAt = export.createdAt,
                updatedAt = export.updatedAt,
            )
    }
}
