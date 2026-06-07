package com.example.sheets.export.interfaces.rest

import com.example.sheets.export.contract.CellUpdateDto
import com.example.sheets.export.domain.sync.ReverseSyncAdapter
import com.example.sheets.export.infrastructure.google.GoogleClientsFactory
import com.example.sheets.export.infrastructure.google.GoogleNotConnectedException
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/internal/exports")
class ReverseSyncController(
    private val syncAdapter: ReverseSyncAdapter,
    private val googleClientsFactory: GoogleClientsFactory,
) {
    private val logger = LoggerFactory.getLogger(ReverseSyncController::class.java)

    data class ReadValuesRequest(
        val statementInstanceId: Long,
        val externalDocumentId: String,
        val googleAccountEmail: String,
    )

    data class ReadValuesResponse(
        val updates: List<CellUpdateDto>,
    )

    @PostMapping("/read-values")
    fun readValues(
        @RequestBody request: ReadValuesRequest,
    ): ResponseEntity<ReadValuesResponse> {
        logger.info(
            "Reading editable values for statement={} from spreadsheet={}",
            request.statementInstanceId,
            request.externalDocumentId,
        )
        return try {
            val clients = googleClientsFactory.create(request.googleAccountEmail)
            val updates = syncAdapter.readEditableValues(clients.sheets, request.externalDocumentId)
            ResponseEntity.ok(ReadValuesResponse(updates))
        } catch (e: GoogleNotConnectedException) {
            logger.warn("Reverse sync failed — Google not connected: ${e.message}")
            ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build()
        }
    }
}
