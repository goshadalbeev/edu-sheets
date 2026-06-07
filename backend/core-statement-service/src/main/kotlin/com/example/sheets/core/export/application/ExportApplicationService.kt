package com.example.sheets.core.export.application

import com.example.sheets.core.common.exception.ExportAlreadyRunningException
import com.example.sheets.core.common.exception.NotFoundException
import com.example.sheets.core.export.contract.ExportJobRequestedMessage
import com.example.sheets.core.export.contract.ExportJobStatus
import com.example.sheets.core.export.contract.ProviderType
import com.example.sheets.core.export.contract.RenderOptions
import com.example.sheets.core.export.domain.model.ExportJob
import com.example.sheets.core.export.domain.model.StatementExport
import com.example.sheets.core.export.domain.repository.ExportJobRepository
import com.example.sheets.core.export.domain.repository.StatementExportRepository
import com.example.sheets.core.statement.application.StatementApplicationService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Service
@Transactional
class ExportApplicationService(
    private val exportJobs: ExportJobRepository,
    private val statementExports: StatementExportRepository,
    private val statements: StatementApplicationService,
    private val publisher: ExportJobPublisher,
) {
    fun requestExport(command: RequestExportCommand): ExportJob {
        val staleThreshold = Instant.now().minusSeconds(15 * 60)
        val staleJobs = exportJobs.findStaleActiveJobs(staleThreshold)
        staleJobs.forEach { stale ->
            stale.markFailed("Auto-failed: stale job (exceeded 15-minute timeout)")
            exportJobs.save(stale)
        }
        val active = exportJobs.findActiveForStatement(command.statementInstanceId)
        if (active.isNotEmpty()) {
            throw ExportAlreadyRunningException(
                "Export is already in progress for statement id=${command.statementInstanceId} " +
                    "(active jobs: ${active.mapNotNull { it.id }})",
            )
        }

        val statement = statements.findById(command.statementInstanceId)
        val job =
            ExportJob.create(
                statementInstanceId = command.statementInstanceId,
                providerType = command.providerType,
                requestedBy = command.requestedBy,
            )
        job.markQueued()
        val savedJob = exportJobs.save(job)

        val renderPlan = statements.compileRenderPlan(statement.id!!)
        val existingExport =
            statementExports.findByStatementInstanceIdAndProviderType(
                statement.id!!,
                command.providerType,
            )
        val renderPlanWithAuthor =
            renderPlan.copy(
                authorEmail = command.googleAccountEmail,
                options = RenderOptions(),
            )
        val message =
            ExportJobRequestedMessage(
                jobId = requireNotNull(savedJob.id),
                statementInstanceId = statement.id!!,
                providerType = command.providerType,
                requestedAt = savedJob.requestedAt,
                requestedBy = savedJob.requestedBy,
                googleAccountEmail = command.googleAccountEmail,
                existingExternalDocumentId = existingExport?.externalDocumentId,
                existingAppsScriptId = existingExport?.providerMetadata?.get("appsScriptId"),
                renderPlan = renderPlanWithAuthor,
            )
        publisher.publish(message)
        return savedJob
    }

    fun applyStatusUpdate(command: ApplyExportStatusCommand) {
        val job =
            exportJobs.findByIdOrNull(command.jobId)
                ?: throw NotFoundException("ExportJob id=${command.jobId} not found")

        when (command.status) {
            ExportJobStatus.QUEUED -> return
            ExportJobStatus.RUNNING -> job.markRunning()
            ExportJobStatus.SUCCEEDED -> job.markSucceeded()
            ExportJobStatus.FAILED -> job.markFailed(command.errorMessage)
            ExportJobStatus.CREATED -> Unit
        }
        exportJobs.save(job)

        if (command.status == ExportJobStatus.SUCCEEDED) {
            val export =
                statementExports
                    .findByStatementInstanceIdAndProviderType(job.statementInstanceId, job.providerType)
                    ?: statementExports.save(
                        StatementExport.create(job.statementInstanceId, job.providerType),
                    )
            export.updateResult(
                externalDocumentId = command.externalDocumentId,
                externalUrl = command.externalUrl,
                providerStatus = command.providerStatus,
                metadata = command.providerMetadata,
            )
            statementExports.save(export)

            val statement = statements.findById(job.statementInstanceId)
            statement.markExported()
        }
        if (command.status == ExportJobStatus.FAILED) {
            val statement = statements.findById(job.statementInstanceId)
            statement.markFailed()
        }
    }

    @Transactional(readOnly = true)
    fun findJob(id: Long): ExportJob = exportJobs.findByIdOrNull(id) ?: throw NotFoundException("ExportJob id=$id not found")

    @Transactional(readOnly = true)
    fun findJobWithExport(id: Long): Pair<ExportJob, StatementExport?> {
        val job = exportJobs.findByIdOrNull(id) ?: throw NotFoundException("ExportJob id=$id not found")
        val export = statementExports.findByStatementInstanceIdAndProviderType(job.statementInstanceId, job.providerType)
        return Pair(job, export)
    }

    @Transactional(readOnly = true)
    fun findAllJobs(): List<ExportJob> = exportJobs.findAll()

    @Transactional(readOnly = true)
    fun findAllJobsWithExports(): List<Pair<ExportJob, StatementExport?>> =
        exportJobs.findAll().map { job ->
            val export =
                statementExports.findByStatementInstanceIdAndProviderType(
                    job.statementInstanceId,
                    job.providerType,
                )
            Pair(job, export)
        }

    @Transactional(readOnly = true)
    fun findExportsForStatement(statementInstanceId: Long): List<StatementExport> =
        statementExports.findByStatementInstanceId(statementInstanceId)
}

data class RequestExportCommand(
    val statementInstanceId: Long,
    val providerType: ProviderType,
    val requestedBy: String?,
    val authorEmail: String? = null,
    val googleAccountEmail: String? = null,
)

data class ApplyExportStatusCommand(
    val jobId: Long,
    val statementInstanceId: Long,
    val status: ExportJobStatus,
    val attemptCount: Int,
    val errorMessage: String?,
    val externalDocumentId: String?,
    val externalUrl: String?,
    val providerStatus: String?,
    val providerMetadata: Map<String, String>?,
    val updatedAt: Instant,
)
