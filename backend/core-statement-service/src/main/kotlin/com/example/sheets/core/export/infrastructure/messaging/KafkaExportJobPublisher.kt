package com.example.sheets.core.export.infrastructure.messaging

import com.example.sheets.core.export.application.ExportJobPublisher
import com.example.sheets.core.export.contract.ExportJobRequestedMessage
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component

@Component
class KafkaExportJobPublisher(
    private val kafkaTemplate: KafkaTemplate<String, Any>,
    @Value("\${core.export.topic-requested}") private val topic: String,
) : ExportJobPublisher {
    private val log = LoggerFactory.getLogger(KafkaExportJobPublisher::class.java)

    override fun publish(message: ExportJobRequestedMessage) {
        val key = message.statementInstanceId.toString()
        log.info(
            "Publishing export job request: jobId={}, statementId={}, topic={}",
            message.jobId,
            message.statementInstanceId,
            topic,
        )
        kafkaTemplate.send(topic, key, message)
    }
}
