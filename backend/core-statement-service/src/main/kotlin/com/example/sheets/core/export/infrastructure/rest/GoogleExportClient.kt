package com.example.sheets.core.export.infrastructure.rest

import com.example.sheets.core.export.contract.CellUpdateDto
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient

@Component
class GoogleExportClient(
    @Value("\${google-export-service.base-url:http://localhost:8081}")
    private val baseUrl: String,
) {
    private val logger = LoggerFactory.getLogger(GoogleExportClient::class.java)

    private val restClient: RestClient =
        RestClient
            .builder()
            .baseUrl(baseUrl)
            .build()

    data class ReadValuesRequest(
        val statementInstanceId: Long,
        val externalDocumentId: String,
        val googleAccountEmail: String,
    )

    data class ReadValuesResponse(
        val updates: List<CellUpdateDto>,
    )

    fun readValues(
        externalDocumentId: String,
        statementInstanceId: Long,
        googleAccountEmail: String,
    ): List<CellUpdateDto> =
        try {
            val response =
                restClient
                    .post()
                    .uri("/internal/exports/read-values")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(ReadValuesRequest(statementInstanceId, externalDocumentId, googleAccountEmail))
                    .retrieve()
                    .body(ReadValuesResponse::class.java)
            response?.updates ?: emptyList()
        } catch (e: Exception) {
            logger.error(
                "Failed to read values from GES for statement={} doc={}: {}",
                statementInstanceId,
                externalDocumentId,
                e.message,
            )
            throw e
        }
}
