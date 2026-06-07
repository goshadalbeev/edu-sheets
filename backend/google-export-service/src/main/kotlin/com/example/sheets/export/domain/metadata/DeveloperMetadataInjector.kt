package com.example.sheets.export.domain.metadata

import com.example.sheets.export.contract.RenderPlan
import com.example.sheets.export.contract.RowKind
import com.example.sheets.export.domain.mapper.RowLayout
import com.fasterxml.jackson.databind.ObjectMapper
import com.google.api.services.sheets.v4.Sheets
import com.google.api.services.sheets.v4.model.BatchUpdateSpreadsheetRequest
import com.google.api.services.sheets.v4.model.CreateDeveloperMetadataRequest
import com.google.api.services.sheets.v4.model.DataFilter
import com.google.api.services.sheets.v4.model.DeleteDeveloperMetadataRequest
import com.google.api.services.sheets.v4.model.DeveloperMetadata
import com.google.api.services.sheets.v4.model.DeveloperMetadataLocation
import com.google.api.services.sheets.v4.model.DeveloperMetadataLookup
import com.google.api.services.sheets.v4.model.DimensionRange
import com.google.api.services.sheets.v4.model.Request
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class DeveloperMetadataInjector(
    private val objectMapper: ObjectMapper,
) {
    private val logger = LoggerFactory.getLogger(DeveloperMetadataInjector::class.java)

    companion object {
        private const val DM_CHUNK_SIZE = 100
    }

    fun injectAll(
        sheets: Sheets,
        spreadsheetId: String,
        renderPlan: RenderPlan,
        sheetIdMap: Map<String, Int>,
        layoutMap: Map<String, RowLayout> = emptyMap(),
        columnIndexMap: Map<String, Map<Long, Int>> = emptyMap(),
        isReExport: Boolean = false,
    ) {
        if (isReExport) {
            val cleanupRequests = buildCleanupRequests(renderPlan, sheetIdMap, layoutMap, columnIndexMap)
            if (cleanupRequests.isNotEmpty()) {
                cleanupRequests.chunked(DM_CHUNK_SIZE).forEach { chunk ->
                    sheets
                        .spreadsheets()
                        .batchUpdate(
                            spreadsheetId,
                            BatchUpdateSpreadsheetRequest().setRequests(chunk),
                        ).execute()
                }
                logger.info("Cleaned up ${cleanupRequests.size} stale DM locations before re-injection")
            }
        }

        val requests = mutableListOf<Request>()

        requests += createSpreadsheetDm(spreadsheetId, renderPlan.statementInstanceId.toString(), "edusheets.statementId")
        requests += createSpreadsheetDm(spreadsheetId, renderPlan.templateVersionId.toString(), "edusheets.templateVersionId")

        renderPlan.sheets.forEach { sheet ->
            val sheetId = sheetIdMap[sheet.title] ?: return@forEach

            requests += createSheetDm(sheetId, sheet.sheetInstanceId.toString(), "edusheets.sheetInstanceId")
            val layout = layoutMap[sheet.title]
            layout?.let { l ->
                requests += createSheetDm(sheetId, l.firstStudentRow.toString(), "edusheets.headerRowCount")
                val structuralRows = computeStructuralRows(l)
                if (structuralRows.isNotEmpty()) {
                    val oneBased = structuralRows.map { it + 1 }
                    requests +=
                        createSheetDm(
                            sheetId,
                            objectMapper.writeValueAsString(oneBased),
                            "edusheets.structuralRowIndices",
                        )
                }
            }
            val adjustedBtci: Map<Long, Int>? = columnIndexMap[sheet.title]
            sheet.columns.sortedBy { it.orderNum }.forEachIndexed { seqIdx, col ->
                val colIndex = adjustedBtci?.get(col.bindingId) ?: seqIdx
                requests += createColumnDm(sheetId, colIndex, col.bindingId.toString(), "edusheets.bindingId")
                requests += createColumnDm(sheetId, colIndex, col.bindingKey, "edusheets.bindingKey")
                requests += createColumnDm(sheetId, colIndex, col.columnKind.name, "edusheets.columnKind")
                requests += createColumnDm(sheetId, colIndex, col.editable.toString(), "edusheets.editable")
                col.dataType?.let { requests += createColumnDm(sheetId, colIndex, it.name, "edusheets.dataType") }
                col.gradingMethod?.let { requests += createColumnDm(sheetId, colIndex, it.name, "edusheets.gradingMethod") }
                col.attemptLog?.let { al ->
                    if (al.enabled && al.maxAttempts > 0) {
                        requests += createColumnDm(sheetId, colIndex, al.maxAttempts.toString(), "edusheets.maxAttempts")
                    }
                }

                val validation = sheet.validations.find { it.columnBindingId == col.bindingId }
                if (validation != null) {
                    if (validation.options.isNotEmpty()) {
                        val optionsJson = objectMapper.writeValueAsString(validation.options)
                        requests += createColumnDm(sheetId, colIndex, optionsJson, "edusheets.options")
                    }
                    validation.minValue?.let {
                        requests += createColumnDm(sheetId, colIndex, it.toString(), "edusheets.minValue")
                    }
                    validation.maxValue?.let {
                        requests += createColumnDm(sheetId, colIndex, it.toString(), "edusheets.maxValue")
                    }
                }
            }
            val nonEditableColIndices = mutableListOf<Int>()
            sheet.columns.sortedBy { it.orderNum }.forEachIndexed { seqIdx, col ->
                val colIndex = adjustedBtci?.get(col.bindingId) ?: seqIdx
                if (!col.editable) nonEditableColIndices.add(colIndex + 1)
            }
            if (nonEditableColIndices.isNotEmpty()) {
                requests +=
                    createSheetDm(
                        sheetId,
                        objectMapper.writeValueAsString(nonEditableColIndices),
                        "edusheets.nonEditableColumns",
                    )
            }
            val firstStudentRow =
                layout?.firstStudentRow
                    ?: if (sheet.groups.isNotEmpty()) 2 else 1

            sheet.rows
                .filter { it.rowKind == RowKind.STUDENT }
                .sortedBy { it.rowOrder }
                .forEachIndexed { rowOffset, row ->
                    val rowIndex = layout?.studentAbsoluteIndex(rowOffset) ?: (firstStudentRow + rowOffset)
                    requests += createRowDm(sheetId, rowIndex, row.rowId.toString(), "edusheets.rowId")
                    row.studentId?.let { requests += createRowDm(sheetId, rowIndex, it.toString(), "edusheets.studentId") }
                    row.groupId?.let { requests += createRowDm(sheetId, rowIndex, it.toString(), "edusheets.groupId") }
                    if (layout != null && layout.attemptRowsPerStudent > 0) {
                        for (attemptIdx in 1..layout.attemptRowsPerStudent) {
                            val attemptRowIndex = rowIndex + attemptIdx
                            requests += createRowDm(sheetId, attemptRowIndex, row.rowId.toString(), "edusheets.rowId")
                            requests += createRowDm(sheetId, attemptRowIndex, attemptIdx.toString(), "edusheets.attemptIndex")
                        }
                    }
                }
        }

        if (requests.isEmpty()) {
            logger.info("No DeveloperMetadata to inject for spreadsheet $spreadsheetId")
            return
        }

        val chunks = requests.chunked(DM_CHUNK_SIZE)
        chunks.forEachIndexed { idx, chunk ->
            sheets
                .spreadsheets()
                .batchUpdate(
                    spreadsheetId,
                    BatchUpdateSpreadsheetRequest().setRequests(chunk),
                ).execute()
            if (chunks.size > 1) {
                logger.debug(
                    "DeveloperMetadata chunk {}/{} injected ({} entries)",
                    idx + 1,
                    chunks.size,
                    chunk.size,
                )
            }
        }

        logger.info(
            "Injected ${requests.size} DeveloperMetadata entries into spreadsheet $spreadsheetId " +
                "(${chunks.size} batch(es))",
        )
    }

    private fun buildCleanupRequests(
        renderPlan: RenderPlan,
        sheetIdMap: Map<String, Int>,
        layoutMap: Map<String, RowLayout>,
        columnIndexMap: Map<String, Map<Long, Int>>,
    ): List<Request> {
        val requests = mutableListOf<Request>()

        requests += deleteByLocation(DeveloperMetadataLocation().setSpreadsheet(true))

        renderPlan.sheets.forEach { sheet ->
            val sheetId = sheetIdMap[sheet.title] ?: return@forEach
            val layout = layoutMap[sheet.title]
            val adjustedBtci: Map<Long, Int>? = columnIndexMap[sheet.title]

            requests += deleteByLocation(DeveloperMetadataLocation().setSheetId(sheetId))

            sheet.columns.sortedBy { it.orderNum }.forEachIndexed { seqIdx, col ->
                val colIndex = adjustedBtci?.get(col.bindingId) ?: seqIdx
                requests +=
                    deleteByLocation(
                        DeveloperMetadataLocation().setDimensionRange(
                            DimensionRange()
                                .setSheetId(sheetId)
                                .setDimension("COLUMNS")
                                .setStartIndex(colIndex)
                                .setEndIndex(colIndex + 1),
                        ),
                    )
            }

            if (layout != null) {
                sheet.rows
                    .filter { it.rowKind == RowKind.STUDENT }
                    .sortedBy { it.rowOrder }
                    .forEachIndexed { i, _ ->
                        val svodnyIdx = layout.studentAbsoluteIndex(i)
                        requests +=
                            deleteByLocation(
                                DeveloperMetadataLocation().setDimensionRange(
                                    DimensionRange()
                                        .setSheetId(sheetId)
                                        .setDimension("ROWS")
                                        .setStartIndex(svodnyIdx)
                                        .setEndIndex(svodnyIdx + 1),
                                ),
                            )
                        if (layout.attemptRowsPerStudent > 0) {
                            for (aIdx in 1..layout.attemptRowsPerStudent) {
                                val attemptRow = svodnyIdx + aIdx
                                requests +=
                                    deleteByLocation(
                                        DeveloperMetadataLocation().setDimensionRange(
                                            DimensionRange()
                                                .setSheetId(sheetId)
                                                .setDimension("ROWS")
                                                .setStartIndex(attemptRow)
                                                .setEndIndex(attemptRow + 1),
                                        ),
                                    )
                            }
                        }
                    }
            }
        }
        return requests
    }

    private fun deleteByLocation(location: DeveloperMetadataLocation): Request =
        Request().setDeleteDeveloperMetadata(
            DeleteDeveloperMetadataRequest().setDataFilter(
                DataFilter().setDeveloperMetadataLookup(
                    DeveloperMetadataLookup()
                        .setLocationMatchingStrategy("EXACT_LOCATION")
                        .setMetadataLocation(location),
                ),
            ),
        )

    private fun createSpreadsheetDm(
        spreadsheetId: String,
        value: String,
        key: String,
    ): Request =
        Request().setCreateDeveloperMetadata(
            CreateDeveloperMetadataRequest().setDeveloperMetadata(
                DeveloperMetadata()
                    .setMetadataKey(key)
                    .setMetadataValue(value)
                    .setVisibility("DOCUMENT")
                    .setLocation(
                        DeveloperMetadataLocation()
                            .setSpreadsheet(true),
                    ),
            ),
        )

    private fun computeStructuralRows(layout: RowLayout): List<Int> {
        if (layout.studentAbsoluteIndicesMap.isEmpty()) return emptyList()
        val studentRowSet = mutableSetOf<Int>()
        for (svodny in layout.studentAbsoluteIndicesMap) {
            for (r in svodny until svodny + layout.rowsPerStudent) {
                studentRowSet.add(r)
            }
        }
        return (layout.firstStudentRow until layout.lastContentRow).filter { it !in studentRowSet }
    }

    private fun createSheetDm(
        sheetId: Int,
        value: String,
        key: String,
    ): Request =
        Request().setCreateDeveloperMetadata(
            CreateDeveloperMetadataRequest().setDeveloperMetadata(
                DeveloperMetadata()
                    .setMetadataKey(key)
                    .setMetadataValue(value)
                    .setVisibility("DOCUMENT")
                    .setLocation(
                        DeveloperMetadataLocation()
                            .setSheetId(sheetId),
                    ),
            ),
        )

    private fun createColumnDm(
        sheetId: Int,
        colIndex: Int,
        value: String,
        key: String,
    ): Request =
        Request().setCreateDeveloperMetadata(
            CreateDeveloperMetadataRequest().setDeveloperMetadata(
                DeveloperMetadata()
                    .setMetadataKey(key)
                    .setMetadataValue(value)
                    .setVisibility("DOCUMENT")
                    .setLocation(
                        DeveloperMetadataLocation()
                            .setDimensionRange(
                                DimensionRange()
                                    .setSheetId(sheetId)
                                    .setDimension("COLUMNS")
                                    .setStartIndex(colIndex)
                                    .setEndIndex(colIndex + 1),
                            ),
                    ),
            ),
        )

    private fun createRowDm(
        sheetId: Int,
        rowIndex: Int,
        value: String,
        key: String,
    ): Request =
        Request().setCreateDeveloperMetadata(
            CreateDeveloperMetadataRequest().setDeveloperMetadata(
                DeveloperMetadata()
                    .setMetadataKey(key)
                    .setMetadataValue(value)
                    .setVisibility("DOCUMENT")
                    .setLocation(
                        DeveloperMetadataLocation()
                            .setDimensionRange(
                                DimensionRange()
                                    .setSheetId(sheetId)
                                    .setDimension("ROWS")
                                    .setStartIndex(rowIndex)
                                    .setEndIndex(rowIndex + 1),
                            ),
                    ),
            ),
        )
}
