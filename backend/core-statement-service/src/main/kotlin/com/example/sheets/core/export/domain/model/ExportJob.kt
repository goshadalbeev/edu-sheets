package com.example.sheets.core.export.domain.model

import com.example.sheets.core.export.contract.ExportJobStatus
import com.example.sheets.core.export.contract.ProviderType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "export_jobs")
class ExportJob protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @Column(name = "statement_instance_id", nullable = false)
    var statementInstanceId: Long = 0
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_type", nullable = false)
    var providerType: ProviderType = ProviderType.GOOGLE_SHEETS
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: ExportJobStatus = ExportJobStatus.CREATED
        protected set

    @Column(name = "attempt_count", nullable = false)
    var attemptCount: Int = 0
        protected set

    @Column(name = "error_message", columnDefinition = "text")
    var errorMessage: String? = null
        protected set

    @Column(name = "requested_at", nullable = false, updatable = false)
    var requestedAt: Instant = Instant.now()
        protected set

    @Column(name = "started_at")
    var startedAt: Instant? = null
        protected set

    @Column(name = "finished_at")
    var finishedAt: Instant? = null
        protected set

    @Column(name = "requested_by")
    var requestedBy: String? = null
        protected set

    fun markQueued() {
        this.status = ExportJobStatus.QUEUED
        this.attemptCount = this.attemptCount + 1
    }

    fun markRunning() {
        this.status = ExportJobStatus.RUNNING
        this.startedAt = this.startedAt ?: Instant.now()
    }

    fun markSucceeded() {
        this.status = ExportJobStatus.SUCCEEDED
        this.finishedAt = Instant.now()
        this.errorMessage = null
    }

    fun markFailed(message: String?) {
        this.status = ExportJobStatus.FAILED
        this.finishedAt = Instant.now()
        this.errorMessage = message
    }

    companion object {
        fun create(
            statementInstanceId: Long,
            providerType: ProviderType,
            requestedBy: String?,
        ): ExportJob {
            require(statementInstanceId > 0) { "statementInstanceId must be set" }
            return ExportJob().apply {
                this.statementInstanceId = statementInstanceId
                this.providerType = providerType
                this.status = ExportJobStatus.CREATED
                this.attemptCount = 0
                this.requestedAt = Instant.now()
                this.requestedBy = requestedBy?.trim()?.takeIf { it.isNotBlank() }
            }
        }
    }
}
