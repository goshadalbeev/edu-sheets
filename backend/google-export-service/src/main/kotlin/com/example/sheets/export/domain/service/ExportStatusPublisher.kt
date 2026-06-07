package com.example.sheets.export.domain.service

import com.example.sheets.export.contract.ExportJobStatus
import com.example.sheets.export.contract.ExportJobStatusMessage
import com.example.sheets.export.contract.ProviderType
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Service
import java.time.Instant

@Service
class ExportStatusPublisher(
    private val kafkaTemplate: KafkaTemplate<String, Any>,
    @Value("\${export.topics.job-status:statement.export.status}")
    private val statusTopic: String,
) {
    private val logger = LoggerFactory.getLogger(ExportStatusPublisher::class.java)

    fun publishStatus(
        jobId: Long,
        statementInstanceId: Long,
        status: ExportJobStatus,
        attemptCount: Int,
        errorMessage: String? = null,
        externalDocumentId: String? = null,
        externalUrl: String? = null,
        providerMetadata: Map<String, String> = emptyMap(),
    ) {
        val message =
            ExportJobStatusMessage(
                jobId = jobId,
                statementInstanceId = statementInstanceId,
                providerType = ProviderType.GOOGLE_SHEETS,
                status = status,
                attemptCount = attemptCount,
                errorMessage = errorMessage,
                externalDocumentId = externalDocumentId,
                externalUrl = externalUrl,
                providerMetadata = providerMetadata,
                updatedAt = Instant.now(),
            )

        kafkaTemplate.send(statusTopic, statementInstanceId.toString(), message)
        logger.info("Published status $status for job $jobId")
    }
}
