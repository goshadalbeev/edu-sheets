package com.example.sheets.core.infrastructure.config

import com.example.sheets.core.export.contract.ExportTopics
import org.apache.kafka.clients.admin.NewTopic
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.config.TopicBuilder

@Configuration
class KafkaConfig {
    @Bean
    fun exportJobRequestedTopic(): NewTopic =
        TopicBuilder
            .name(ExportTopics.EXPORT_JOB_REQUESTED)
            .partitions(1)
            .replicas(1)
            .build()

    @Bean
    fun exportJobStatusTopic(): NewTopic =
        TopicBuilder
            .name(ExportTopics.EXPORT_JOB_STATUS)
            .partitions(1)
            .replicas(1)
            .build()
}
