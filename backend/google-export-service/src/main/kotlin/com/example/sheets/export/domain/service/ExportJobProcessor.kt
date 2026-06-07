package com.example.sheets.export.domain.service

import com.example.sheets.export.contract.ExportJobRequestedMessage
import com.example.sheets.export.contract.ExportJobStatus
import com.example.sheets.export.domain.protection.AppsScriptApiNotEnabledException
import com.example.sheets.export.domain.protection.AppsScriptInjector
import com.example.sheets.export.domain.renderer.GoogleStatementRenderer
import com.example.sheets.export.infrastructure.google.GoogleClientsFactory
import com.example.sheets.export.infrastructure.google.GoogleNotConnectedException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
class ExportJobProcessor(
    private val renderer: GoogleStatementRenderer,
    private val appsScriptInjector: AppsScriptInjector,
    private val statusPublisher: ExportStatusPublisher,
    private val googleClientsFactory: GoogleClientsFactory,
) {
    private val logger = LoggerFactory.getLogger(ExportJobProcessor::class.java)

    fun processJob(message: ExportJobRequestedMessage) {
        val jobId = message.jobId
        val statementInstanceId = message.statementInstanceId
        val renderPlan = message.renderPlan

        logger.info("Processing export job: $jobId for statement: $statementInstanceId")
        if (logger.isDebugEnabled) {
            renderPlan.sheets.forEach { sheet ->
                sheet.columns.forEach { col ->
                    if (col.config.isNotEmpty()) {
                        logger.debug("P0.1 col-config [sheet=${sheet.title}][col=${col.title}]: ${col.config}")
                    }
                }
            }
        }

        try {
            statusPublisher.publishStatus(
                jobId = jobId,
                statementInstanceId = statementInstanceId,
                status = ExportJobStatus.RUNNING,
                attemptCount = 1,
            )

            val googleAccountEmail =
                message.googleAccountEmail
                    ?: throw GoogleNotConnectedException(
                        "Export job ${message.jobId} has no googleAccountEmail — " +
                            "the requesting user has not connected a Google account. " +
                            "Ask the user to open Settings → Connect Google account.",
                    )

            val clients = googleClientsFactory.create(googleAccountEmail)

            val result =
                renderer.renderSpreadsheet(
                    clients = clients,
                    renderPlan = renderPlan,
                    existingId = message.existingExternalDocumentId,
                )

            val providerMeta = result.metadata.toMutableMap()
            try {
                val scriptId =
                    appsScriptInjector.attachToSpreadsheet(
                        script = clients.script,
                        spreadsheetId = result.spreadsheetId,
                        existingScriptId = message.existingAppsScriptId,
                        googleAccountEmail = googleAccountEmail,
                    )
                if (scriptId != null) {
                    providerMeta["appsScriptId"] = scriptId
                }
            } catch (e: AppsScriptApiNotEnabledException) {
                providerMeta["appsScriptSkipped"] = "true"
                logger.warn("Job $jobId: Apps Script skipped for $googleAccountEmail — API not enabled")
            }

            statusPublisher.publishStatus(
                jobId = jobId,
                statementInstanceId = statementInstanceId,
                status = ExportJobStatus.SUCCEEDED,
                attemptCount = 1,
                externalDocumentId = result.spreadsheetId,
                externalUrl = result.spreadsheetUrl,
                providerMetadata = providerMeta,
            )

            logger.info("Export job $jobId completed successfully: ${result.spreadsheetUrl}")
        } catch (e: GoogleNotConnectedException) {
            logger.warn("Export job $jobId failed — Google not connected: ${e.message}")
            try {
                statusPublisher.publishStatus(
                    jobId = jobId,
                    statementInstanceId = statementInstanceId,
                    status = ExportJobStatus.FAILED,
                    attemptCount = 1,
                    errorMessage = "GOOGLE_NOT_CONNECTED: ${e.message}",
                )
            } catch (publishEx: Exception) {
                logger.error("Failed to publish FAILED status for job $jobId", publishEx)
            }
        } catch (e: Exception) {
            logger.error("Export job $jobId failed", e)
            try {
                statusPublisher.publishStatus(
                    jobId = jobId,
                    statementInstanceId = statementInstanceId,
                    status = ExportJobStatus.FAILED,
                    attemptCount = 1,
                    errorMessage = e.message ?: "Unknown error",
                )
            } catch (publishEx: Exception) {
                logger.error("Failed to publish FAILED status for job $jobId", publishEx)
            }
        }
    }
}
