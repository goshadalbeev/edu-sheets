package com.example.sheets.export.infrastructure.messaging

import com.example.sheets.export.contract.ExportJobRequestedMessage
import com.example.sheets.export.domain.service.ExportJobProcessor
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component

@Component
class ExportJobConsumer(
    private val processor: ExportJobProcessor,
) {
    private val logger = LoggerFactory.getLogger(ExportJobConsumer::class.java)

    @KafkaListener(
        topics = ["\${export.topics.job-requested:statement.export.requested}"],
        groupId = "\${spring.kafka.consumer.group-id}",
        containerFactory = "kafkaListenerContainerFactory",
    )
    fun consumeExportJob(message: ExportJobRequestedMessage) {
        logger.info("Received export job: ${message.jobId} for statement: ${message.statementInstanceId}")

        try {
            processor.processJob(message)
        } catch (e: Exception) {
            logger.error("Failed to process export job: ${message.jobId}", e)
            throw e
        }
    }
}
