package com.example.sheets.core.export.infrastructure.messaging

import com.example.sheets.core.export.application.ApplyExportStatusCommand
import com.example.sheets.core.export.application.ExportApplicationService
import com.example.sheets.core.export.contract.ExportJobStatusMessage
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component

@Component
class ExportJobStatusConsumer(
    private val exportService: ExportApplicationService,
) {
    private val log = LoggerFactory.getLogger(ExportJobStatusConsumer::class.java)

    @KafkaListener(
        topics = ["\${core.export.topic-status}"],
        groupId = "core-statement-service",
        containerFactory = "kafkaListenerContainerFactory",
    )
    fun onStatus(message: ExportJobStatusMessage) {
        log.info(
            "Received export status: jobId={}, statementId={}, status={}",
            message.jobId,
            message.statementInstanceId,
            message.status,
        )
        exportService.applyStatusUpdate(
            ApplyExportStatusCommand(
                jobId = message.jobId,
                statementInstanceId = message.statementInstanceId,
                status = message.status,
                attemptCount = message.attemptCount,
                errorMessage = message.errorMessage,
                externalDocumentId = message.externalDocumentId,
                externalUrl = message.externalUrl,
                providerStatus = message.status.name,
                providerMetadata = message.providerMetadata,
                updatedAt = message.updatedAt,
            ),
        )
    }
}
