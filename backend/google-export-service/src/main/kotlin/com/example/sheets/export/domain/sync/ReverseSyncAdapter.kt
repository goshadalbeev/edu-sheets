package com.example.sheets.export.domain.sync

import com.example.sheets.export.contract.CellUpdateDto
import com.google.api.services.sheets.v4.Sheets
import com.google.api.services.sheets.v4.model.DataFilter
import com.google.api.services.sheets.v4.model.DeveloperMetadataLookup
import com.google.api.services.sheets.v4.model.SearchDeveloperMetadataRequest
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.LocalDate

@Service
class ReverseSyncAdapter {
    private val logger = LoggerFactory.getLogger(ReverseSyncAdapter::class.java)

    fun readEditableValues(
        sheets: Sheets,
        spreadsheetId: String,
    ): List<CellUpdateDto> {
        try {
            val searchResponse =
                sheets
                    .spreadsheets()
                    .developerMetadata()
                    .search(
                        spreadsheetId,
                        SearchDeveloperMetadataRequest().setDataFilters(
                            listOf(
                                dmLookup("edusheets.editable", value = "true", locationType = "COLUMN"),
                                dmLookup("edusheets.bindingId", locationType = "COLUMN"),
                                dmLookup("edusheets.dataType", locationType = "COLUMN"),
                                dmLookup("edusheets.gradingMethod", locationType = "COLUMN"),
                                dmLookup("edusheets.columnKind", locationType = "COLUMN"),
                                dmLookup("edusheets.rowId", locationType = "ROW"),
                                dmLookup("edusheets.attemptIndex", locationType = "ROW"),
                            ),
                        ),
                    ).execute()

            val matched = searchResponse.matchedDeveloperMetadata ?: return emptyList()

            data class ColMeta(
                val colIndex: Int,
                val sheetId: Int?,
                val dm: MutableMap<String, String> = mutableMapOf(),
            )

            data class RowMeta(
                val rowIndex: Int,
                val rowId: Long,
                val sheetId: Int?,
                val attemptIndex: Int? = null,
            )

            val colMetaMap = mutableMapOf<Int, ColMeta>()
            val rowMetaMap = mutableMapOf<Int, RowMeta>()

            matched.forEach { entry ->
                val dm = entry.developerMetadata ?: return@forEach
                val key = dm.metadataKey ?: return@forEach
                val value = dm.metadataValue ?: return@forEach
                val dim = dm.location?.dimensionRange ?: return@forEach
                val idx = dim.startIndex ?: return@forEach
                val sheetId = dim.sheetId

                when (dim.dimension) {
                    "COLUMNS" -> colMetaMap.getOrPut(idx) { ColMeta(idx, sheetId) }.dm[key] = value
                    "ROWS" ->
                        when (key) {
                            "edusheets.rowId" -> {
                                val rowId = value.toLongOrNull() ?: return@forEach
                                val existing = rowMetaMap[idx]
                                rowMetaMap[idx] = existing?.copy(rowId = rowId)
                                    ?: RowMeta(idx, rowId, sheetId)
                            }
                            "edusheets.attemptIndex" -> {
                                val attemptIdx = value.toIntOrNull() ?: return@forEach
                                val existing = rowMetaMap[idx]
                                rowMetaMap[idx] = existing?.copy(attemptIndex = attemptIdx)
                                    ?: RowMeta(idx, -1L, sheetId, attemptIdx)
                            }
                        }
                }
            }

            val editableCols = colMetaMap.values.filter { it.dm["edusheets.editable"] == "true" }
            val indicatorCols =
                colMetaMap.values.filter {
                    it.dm["edusheets.columnKind"] == "INDICATOR" && it.dm["edusheets.editable"] != "true"
                }

            if ((editableCols.isEmpty() && indicatorCols.isEmpty()) || rowMetaMap.isEmpty()) return emptyList()

            val spreadsheet =
                sheets
                    .spreadsheets()
                    .get(spreadsheetId)
                    .setFields("sheets.properties")
                    .execute()
            val sheetNameById =
                spreadsheet.sheets
                    ?.associate { it.properties.sheetId to it.properties.title }
                    ?: emptyMap()

            data class CellCoord(
                val rowIndex: Int,
                val colIndex: Int,
                val bindingId: Long,
                val rowId: Long,
                val dataType: String?,
                val gradingMethod: String?,
                val a1Range: String,
                val attemptIndex: Int? = null,
                val isComputed: Boolean = false,
            )

            fun buildCoords(
                cols: List<ColMeta>,
                isComputed: Boolean,
            ): List<CellCoord> {
                val result = mutableListOf<CellCoord>()
                cols.forEach { col ->
                    val bindingId = col.dm["edusheets.bindingId"]?.toLongOrNull() ?: return@forEach
                    val dataType = col.dm["edusheets.dataType"]
                    val gradMethod = col.dm["edusheets.gradingMethod"]
                    val sheetName = sheetNameById[col.sheetId] ?: return@forEach

                    rowMetaMap.values
                        .filter { rowMeta ->
                            (rowMeta.sheetId == null || rowMeta.sheetId == col.sheetId) &&
                                rowMeta.rowId > 0L
                        }.forEach { rowMeta ->
                            val colLetter = colLetter(col.colIndex)
                            val rowNum = rowMeta.rowIndex + 1
                            val a1 = "'$sheetName'!${colLetter}$rowNum"
                            result.add(
                                CellCoord(
                                    rowIndex = rowMeta.rowIndex,
                                    colIndex = col.colIndex,
                                    bindingId = bindingId,
                                    rowId = rowMeta.rowId,
                                    dataType = dataType,
                                    gradingMethod = gradMethod,
                                    a1Range = a1,
                                    attemptIndex = rowMeta.attemptIndex,
                                    isComputed = isComputed,
                                ),
                            )
                        }
                }
                return result
            }

            val editableCoords = buildCoords(editableCols, isComputed = false)
            val indicatorCoords = buildCoords(indicatorCols, isComputed = true)

            val results = mutableListOf<CellUpdateDto>()

            if (editableCoords.isNotEmpty()) {
                val batchResponse =
                    sheets
                        .spreadsheets()
                        .values()
                        .batchGet(spreadsheetId)
                        .setRanges(editableCoords.map { it.a1Range })
                        .execute()
                val valueRanges = batchResponse.valueRanges ?: emptyList()
                editableCoords.zip(valueRanges).forEach { (coord, vr) ->
                    val raw = vr.getValues()?.firstOrNull()?.firstOrNull()
                    results.add(
                        parseCell(
                            raw,
                            coord.bindingId,
                            coord.rowId,
                            coord.dataType,
                            coord.gradingMethod,
                            coord.attemptIndex,
                            isComputed = false,
                        ),
                    )
                }
            }

            if (indicatorCoords.isNotEmpty()) {
                val batchResponse =
                    sheets
                        .spreadsheets()
                        .values()
                        .batchGet(spreadsheetId)
                        .setRanges(indicatorCoords.map { it.a1Range })
                        .setValueRenderOption("FORMATTED_VALUE")
                        .execute()
                val valueRanges = batchResponse.valueRanges ?: emptyList()
                indicatorCoords.zip(valueRanges).forEach { (coord, vr) ->
                    val raw = vr.getValues()?.firstOrNull()?.firstOrNull()
                    results.add(parseCellAsComputed(raw, coord.bindingId, coord.rowId))
                }
            }

            return results
        } catch (e: Exception) {
            logger.error("Failed to read editable values from $spreadsheetId: ${e.message}", e)
            return emptyList()
        }
    }

    private fun parseCell(
        raw: Any?,
        bindingId: Long,
        rowId: Long,
        dataType: String?,
        gradingMethod: String?,
        attemptIndex: Int? = null,
        isComputed: Boolean = false,
    ): CellUpdateDto {
        if (raw == null || raw.toString().isBlank()) {
            return CellUpdateDto(
                columnBindingId = bindingId,
                rowId = rowId,
                isEmpty = true,
                attemptIndex = attemptIndex,
                isComputed = isComputed,
            )
        }
        val str = raw.toString()

        return when {
            dataType == "BOOLEAN" || gradingMethod == "PASS_FAIL" -> {
                val bval =
                    when (str.lowercase().trim()) {
                        "true", "зачтено", "да", "yes", "1" -> true
                        "false", "не зачтено", "нет", "no", "0" -> false
                        else -> str.toDoubleOrNull()?.let { it != 0.0 }
                    }
                CellUpdateDto(
                    columnBindingId = bindingId,
                    rowId = rowId,
                    valueBoolean = bval,
                    attemptIndex = attemptIndex,
                    isComputed = isComputed,
                )
            }
            dataType == "DATE" -> {
                val serial = str.replace(",", ".").toDoubleOrNull()
                val date = serial?.let { serialToDate(it) }
                CellUpdateDto(
                    columnBindingId = bindingId,
                    rowId = rowId,
                    valueDate = date,
                    attemptIndex = attemptIndex,
                    isComputed = isComputed,
                )
            }
            dataType == "INTEGER" ||
                dataType == "DOUBLE" ||
                gradingMethod in setOf("POINTS", "FIVE_POINT", "HUNDRED_POINT", "PERCENTAGE") -> {
                val num = str.replace(",", ".").toDoubleOrNull()
                CellUpdateDto(
                    columnBindingId = bindingId,
                    rowId = rowId,
                    valueNumber = num,
                    attemptIndex = attemptIndex,
                    isComputed = isComputed,
                )
            }
            else ->
                CellUpdateDto(
                    columnBindingId = bindingId,
                    rowId = rowId,
                    valueText = str,
                    attemptIndex = attemptIndex,
                    isComputed = isComputed,
                )
        }
    }

    private fun parseCellAsComputed(
        raw: Any?,
        bindingId: Long,
        rowId: Long,
    ): CellUpdateDto {
        val display = raw?.toString()?.takeIf { it.isNotBlank() }
        return CellUpdateDto(
            columnBindingId = bindingId,
            rowId = rowId,
            valueText = display,
            isEmpty = display == null,
            isComputed = true,
        )
    }

    private fun serialToDate(serial: Double): LocalDate = LocalDate.of(1899, 12, 30).plusDays(serial.toLong())

    private fun colLetter(idx: Int): String {
        var n = idx
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun dmLookup(
        key: String,
        value: String? = null,
        locationType: String? = null,
    ): DataFilter {
        val lookup = DeveloperMetadataLookup().setMetadataKey(key)
        value?.let { lookup.setMetadataValue(it) }
        locationType?.let { lookup.setLocationType(it) }
        return DataFilter().setDeveloperMetadataLookup(lookup)
    }
}
