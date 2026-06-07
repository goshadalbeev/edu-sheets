package com.example.sheets.export.domain.mapper

import com.example.sheets.export.contract.ColumnKind
import com.example.sheets.export.contract.GradingMethod
import com.example.sheets.export.contract.RenderColumn
import com.example.sheets.export.contract.RenderSheet
import com.example.sheets.export.contract.RowKind
import com.google.api.services.sheets.v4.model.CellData
import com.google.api.services.sheets.v4.model.ExtendedValue
import com.google.api.services.sheets.v4.model.GridCoordinate
import com.google.api.services.sheets.v4.model.Request
import com.google.api.services.sheets.v4.model.RowData
import com.google.api.services.sheets.v4.model.UpdateCellsRequest

object IndicatorFormulaBuilder {
    private const val ARG_SEP = ";"

    data class CrossSheetRef(
        val sheetTitle: String,
        val colIndex: Int,
        val layout: RowLayout,
        val columnKind: ColumnKind,
        val gradingMethod: GradingMethod?,
        val config: Map<String, Any?> = emptyMap(),
    )

    fun buildIndicatorFormulas(
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
        layout: RowLayout,
        allSheetRefs: Map<Long, CrossSheetRef> = emptyMap(),
    ): List<Request> {
        val studentRows =
            sheet.rows
                .filter { row -> row.rowKind == RowKind.STUDENT }
                .sortedBy { row -> row.rowOrder }
        if (studentRows.isEmpty()) return emptyList()

        val keyToColIndex: Map<String, Int> =
            sheet.columns
                .mapNotNull { col ->
                    bindingToColumnIndex[col.bindingId]?.let { idx -> col.bindingKey to idx }
                }.toMap()

        val idToColIndex: Map<Long, Int> =
            sheet.columns
                .mapNotNull { col ->
                    bindingToColumnIndex[col.bindingId]?.let { idx -> col.templateColumnId to idx }
                }.toMap()

        val requests = mutableListOf<Request>()

        sheet.columns
            .filter { col -> col.columnKind == ColumnKind.INDICATOR }
            .forEach { col ->
                val colIndex = bindingToColumnIndex[col.bindingId] ?: return@forEach
                val sources = resolveSourceRefs(col, bindingToColumnIndex, allSheetRefs, sheet.title)

                val isCustomWithExpr =
                    col.config["aggregationType"]?.toString() == "CUSTOM" &&
                        !col.config["expression"]?.toString().isNullOrBlank()
                if (sources.isEmpty() && !isCustomWithExpr) return@forEach

                val hasCrossSheet = sources.any { it.crossSheetTitle != null }

                if (!hasCrossSheet && layout.attemptRowsPerStudent == 0 && layout.studentAbsoluteIndicesMap.isEmpty()) {
                    val rows =
                        studentRows.indices.map { i ->
                            RowData().setValues(
                                listOf(
                                    CellData()
                                        .setUserEnteredValue(
                                            ExtendedValue()
                                                .setFormulaValue(buildFormula(col, sources, i, layout, keyToColIndex, idToColIndex)),
                                        ),
                                ),
                            )
                        }
                    requests.add(
                        Request().setUpdateCells(
                            UpdateCellsRequest()
                                .setStart(
                                    GridCoordinate()
                                        .setRowIndex(layout.firstStudentRow)
                                        .setColumnIndex(colIndex),
                                ).setRows(rows)
                                .setFields("userEnteredValue"),
                        ),
                    )
                } else {
                    for (i in studentRows.indices) {
                        val rowIndex = layout.studentAbsoluteIndex(i)
                        requests.add(
                            Request().setUpdateCells(
                                UpdateCellsRequest()
                                    .setStart(
                                        GridCoordinate()
                                            .setRowIndex(rowIndex)
                                            .setColumnIndex(colIndex),
                                    ).setRows(
                                        listOf(
                                            RowData().setValues(
                                                listOf(
                                                    CellData()
                                                        .setUserEnteredValue(
                                                            ExtendedValue()
                                                                .setFormulaValue(
                                                                    buildFormula(col, sources, i, layout, keyToColIndex, idToColIndex),
                                                                ),
                                                        ),
                                                ),
                                            ),
                                        ),
                                    ).setFields("userEnteredValue"),
                            ),
                        )
                    }
                }
            }

        return requests
    }

    internal data class SourceRef(
        val colIndex: Int,
        val crossSheetTitle: String? = null,
        val crossSheetLayout: RowLayout? = null,
        val columnKind: ColumnKind? = null,
        val gradingMethod: GradingMethod? = null,
        val config: Map<String, Any?> = emptyMap(),
    ) {
        fun cellRef(
            studentIndex: Int,
            currentLayout: RowLayout,
        ): String {
            val row =
                if (crossSheetTitle == null) {
                    currentLayout.studentAbsoluteIndex(studentIndex) + 1
                } else {
                    crossSheetLayout!!.studentAbsoluteIndex(studentIndex) + 1
                }
            val bare = "${letter(colIndex)}$row"
            return if (crossSheetTitle == null) bare else "'${crossSheetTitle.escapeSQ()}'!$bare"
        }
    }

    private fun resolveSourceRefs(
        col: RenderColumn,
        @Suppress("UNUSED_PARAMETER")
        bindingToColumnIndex: Map<Long, Int>,
        allSheetRefs: Map<Long, CrossSheetRef>,
        currentSheetTitle: String,
    ): List<SourceRef> {
        val rawIds = col.config["sourceColumnIds"] ?: return emptyList()
        val ids: List<Long> =
            when (rawIds) {
                is List<*> ->
                    rawIds.mapNotNull { id ->
                        when (id) {
                            is Number -> id.toLong()
                            is String -> id.toLongOrNull()
                            else -> null
                        }
                    }
                is String -> rawIds.split(",", ";").mapNotNull { it.trim().toLongOrNull() }
                else -> emptyList()
            }
        return ids
            .mapNotNull { id ->
                val ref = allSheetRefs[id] ?: return@mapNotNull null
                if (ref.sheetTitle == currentSheetTitle) {
                    SourceRef(
                        colIndex = ref.colIndex,
                        columnKind = ref.columnKind,
                        gradingMethod = ref.gradingMethod,
                        config = ref.config,
                    )
                } else {
                    SourceRef(ref.colIndex, ref.sheetTitle, ref.layout, ref.columnKind, ref.gradingMethod, ref.config)
                }
            }.filter { it.columnKind != ColumnKind.SYSTEM }
            .distinctBy { it.colIndex to it.crossSheetTitle }
            .sortedBy { it.colIndex }
    }

    internal fun buildFormula(
        col: RenderColumn,
        sources: List<SourceRef>,
        studentIndex: Int,
        currentLayout: RowLayout,
        keyToColIndex: Map<String, Int> = emptyMap(),
        idToColIndex: Map<Long, Int> = emptyMap(),
    ): String {
        val aggregation = col.config["aggregationType"]?.toString() ?: "SUM"
        val indicatorType = col.config["indicatorType"]?.toString() ?: "TOTAL_SCORE"
        val admissionRule =
            col.config["admissionRule"]?.toString()
                ?: if (indicatorType == "ADMISSION") aggregation else null
        val threshold = col.config["threshold"]?.toString()?.toDoubleOrNull()

        return when {
            indicatorType == "ATTENDANCE_RATE" ||
                aggregation == "PERCENTAGE" ->
                attendanceFormula(col, sources, studentIndex, currentLayout)

            indicatorType == "ADMISSION" ->
                admissionFormula(admissionRule, threshold, col, sources, studentIndex, currentLayout)

            aggregation == "CUSTOM" -> {
                val expr = col.config["expression"]?.toString()
                if (!expr.isNullOrBlank() && keyToColIndex.isNotEmpty()) {
                    val rowIdx = currentLayout.studentAbsoluteIndex(studentIndex)
                    FormulaTranslator.translate(expr, keyToColIndex, rowIdx, idToColIndex)
                } else {
                    "=0"
                }
            }
            aggregation == "SUM" -> {
                val c = cells(sources, studentIndex, currentLayout)
                "=IF(COUNTA($c)>0${ARG_SEP}SUM($c)${ARG_SEP}\"\")"
            }

            aggregation == "AVERAGE" ||
                aggregation == "WEIGHTED_AVERAGE" ->
                "=IFERROR(AVERAGE(${cells(sources, studentIndex, currentLayout)})${ARG_SEP}\"\")"

            aggregation == "MIN" ->
                "=IFERROR(MIN(${cells(sources, studentIndex, currentLayout)})${ARG_SEP}\"\")"

            aggregation == "MAX" ->
                "=IFERROR(MAX(${cells(sources, studentIndex, currentLayout)})${ARG_SEP}\"\")"

            aggregation == "COUNT" ||
                aggregation == "COUNT_IF" ->
                "=IFERROR(COUNTA(${cells(sources, studentIndex, currentLayout)})${ARG_SEP}\"\")"

            else ->
                "=IFERROR(SUM(${cells(sources, studentIndex, currentLayout)})${ARG_SEP}\"\")"
        }
    }

    private fun attendanceFormula(
        col: RenderColumn,
        sources: List<SourceRef>,
        i: Int,
        layout: RowLayout,
    ): String {
        val pv = resolvePresentValues(col).first().esc()
        val countPresent =
            sources.joinToString("+") { src ->
                "COUNTIF(${src.cellRef(i, layout)}${ARG_SEP}\"$pv\")"
            }
        return "=IFERROR(($countPresent)/${sources.size}${ARG_SEP}\"\")"
    }

    private fun admissionFormula(
        rule: String?,
        threshold: Double?,
        col: RenderColumn,
        sources: List<SourceRef>,
        i: Int,
        layout: RowLayout,
    ): String {
        val pass = "Допущен"
        val fail = "Не допущен"
        val allCells = cells(sources, i, layout)

        return when (rule) {
            "ALL_REQUIRED_PASSED" -> {
                val requiredSources = sources.filter { sourceRequired(it) }
                if (requiredSources.isEmpty()) {
                    "=\"$fail\""
                } else {
                    val checks = requiredSources.joinToString(ARG_SEP) { passedByMinScoreExpr(it, i, layout) }
                    "=IF(AND($checks)${ARG_SEP}\"$pass\"${ARG_SEP}\"$fail\")"
                }
            }

            "MIN_COUNT" -> {
                val thr = fmtNum(threshold ?: 1.0)
                val passedCount =
                    sources
                        .joinToString("+") { src ->
                            "IF(${passedByMinScoreExpr(src, i, layout)}${ARG_SEP}1${ARG_SEP}0)"
                        }.ifBlank { "0" }
                "=IF(($passedCount)>=$thr${ARG_SEP}\"$pass\"${ARG_SEP}\"$fail\")"
            }

            "MIN_TOTAL_SCORE" -> {
                val thr = fmtNum(threshold ?: 0.0)
                val filled = nonBlankCountExpr(sources, i, layout)
                "=IF(AND(($filled)>0${ARG_SEP}IFERROR(SUM($allCells)${ARG_SEP}0)>=$thr)${ARG_SEP}\"$pass\"${ARG_SEP}\"$fail\")"
            }

            "MIN_ATTENDANCE" -> {
                val thrPct = (threshold ?: 75.0) / 100.0
                val thrStr = fmtFormulaNum(thrPct)
                val pv = resolvePresentValues(col).first().esc()
                val cnt =
                    sources.joinToString("+") { src ->
                        "COUNTIF(${src.cellRef(i, layout)}${ARG_SEP}\"$pv\")"
                    }
                "=IF(IFERROR(($cnt)/${sources.size}${ARG_SEP}0)>=$thrStr${ARG_SEP}\"$pass\"${ARG_SEP}\"$fail\")"
            }

            else -> "=IF((${nonBlankCountExpr(sources, i, layout)})>0${ARG_SEP}\"$pass\"${ARG_SEP}\"$fail\")"
        }
    }

    private fun passedByMinScoreExpr(
        src: SourceRef,
        studentIndex: Int,
        layout: RowLayout,
    ): String {
        val cell = src.cellRef(studentIndex, layout)
        val minScore = fmtFormulaNum(sourceMinScore(src))
        return "AND(LEN(TO_TEXT($cell))>0${ARG_SEP}IFERROR(VALUE($cell)${ARG_SEP}-1E+99)>=$minScore)"
    }

    private fun nonBlankCountExpr(
        sources: List<SourceRef>,
        studentIndex: Int,
        layout: RowLayout,
    ): String =
        sources
            .joinToString("+") { src ->
                val cell = src.cellRef(studentIndex, layout)
                "IF(LEN(TO_TEXT($cell))>0${ARG_SEP}1${ARG_SEP}0)"
            }.ifBlank { "0" }

    private fun sourceRequired(src: SourceRef): Boolean =
        when (val raw = src.config["required"]) {
            is Boolean -> raw
            is String -> raw.toBooleanStrictOrNull() ?: true
            else -> true
        }

    private fun sourceMinScore(src: SourceRef): Double =
        when (val raw = src.config["minScore"]) {
            is Number -> raw.toDouble()
            is String -> raw.replace(',', '.').toDoubleOrNull() ?: 0.0
            else -> 0.0
        }

    private fun cells(
        sources: List<SourceRef>,
        studentIndex: Int,
        layout: RowLayout,
    ): String = sources.joinToString(ARG_SEP) { it.cellRef(studentIndex, layout) }

    private fun resolvePresentValues(col: RenderColumn): List<String> {
        val default = listOf("Присутствовал")
        return when (val raw = col.config["presentValues"]) {
            null -> default
            is List<*> ->
                raw
                    .mapNotNull { it?.toString() }
                    .filter { s -> s.isNotBlank() }
                    .ifEmpty { default }
            is String ->
                raw
                    .split(",")
                    .map { it.trim() }
                    .filter { s -> s.isNotBlank() }
                    .ifEmpty { default }
            else -> default
        }
    }

    internal fun letter(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val r = (n - 1) % 26
            sb.insert(0, ('A'.code + r).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun fmtNum(d: Double): String = if (d == kotlin.math.floor(d) && !d.isInfinite()) d.toLong().toString() else d.toString()

    private fun fmtFormulaNum(d: Double): String = fmtNum(d).replace('.', ',')

    private fun String.esc() = replace("\"", "\"\"")

    private fun String.escapeSQ() = replace("'", "''")
}
