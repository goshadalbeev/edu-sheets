package com.example.sheets.export.contract

import java.time.Instant

data class ExportJobRequestedMessage(
    val jobId: Long,
    val statementInstanceId: Long,
    val providerType: ProviderType,
    val requestedAt: Instant,
    val requestedBy: String?,
    val googleAccountEmail: String?,
    val existingExternalDocumentId: String?,
    val existingAppsScriptId: String? = null,
    val renderPlan: RenderPlan,
)

data class ExportJobStatusMessage(
    val jobId: Long,
    val statementInstanceId: Long,
    val providerType: ProviderType,
    val status: ExportJobStatus,
    val attemptCount: Int,
    val errorMessage: String? = null,
    val externalDocumentId: String? = null,
    val externalUrl: String? = null,
    val providerMetadata: Map<String, String> = emptyMap(),
    val updatedAt: Instant,
)

data class ReverseSyncMessage(
    val statementInstanceId: Long,
    val providerType: ProviderType,
    val capturedAt: Instant,
    val updates: List<ReverseSyncCellUpdate>,
)

data class ReverseSyncCellUpdate(
    val columnBindingId: Long,
    val rowId: Long,
    val valueText: String? = null,
    val valueNumber: Double? = null,
    val valueBoolean: Boolean? = null,
)

object ExportTopics {
    const val EXPORT_JOB_REQUESTED = "statement.export.requested"
    const val EXPORT_JOB_STATUS = "statement.export.status"
    const val REVERSE_SYNC = "statement.export.reverse-sync"
}
