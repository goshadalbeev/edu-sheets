package com.example.sheets.export.domain.mapper

import com.example.sheets.export.contract.RenderColumn
import com.example.sheets.export.contract.RenderSheet
import com.example.sheets.export.contract.RowKind
import com.google.api.services.sheets.v4.model.CellData
import com.google.api.services.sheets.v4.model.ExtendedValue
import com.google.api.services.sheets.v4.model.GridCoordinate
import com.google.api.services.sheets.v4.model.Request
import com.google.api.services.sheets.v4.model.RowData
import com.google.api.services.sheets.v4.model.UpdateCellsRequest

object AttemptFormulaBuilder {
    fun buildAttemptAggFormulas(
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
        layout: RowLayout,
    ): List<Request> {
        if (layout.attemptRowsPerStudent == 0) return emptyList()

        val attemptCols: List<RenderColumn> =
            sheet.columns
                .sortedBy { it.orderNum }
                .filter { it.attemptLog?.enabled == true }
        if (attemptCols.isEmpty()) return emptyList()

        val studentRows =
            sheet.rows
                .filter { it.rowKind == RowKind.STUDENT }
                .sortedBy { it.rowOrder }

        return buildList {
            studentRows.forEachIndexed { studentIdx, _ ->
                val svodnyRow = layout.studentAbsoluteIndex(studentIdx)
                val firstSlot = svodnyRow + 1

                attemptCols.forEach { col: RenderColumn ->
                    val colIdx = bindingToColumnIndex[col.bindingId] ?: return@forEach
                    val colEffectiveMax =
                        minOf(
                            col.attemptLog?.maxAttempts ?: layout.attemptRowsPerStudent,
                            layout.attemptRowsPerStudent,
                        )
                    val lastSlot = svodnyRow + colEffectiveMax
                    val formula = lastFilledFormula(colIdx, firstSlot, lastSlot)

                    add(
                        Request().setUpdateCells(
                            UpdateCellsRequest()
                                .setStart(
                                    GridCoordinate()
                                        .setRowIndex(svodnyRow)
                                        .setColumnIndex(colIdx),
                                ).setRows(
                                    listOf(
                                        RowData().setValues(
                                            listOf(
                                                CellData().setUserEnteredValue(
                                                    ExtendedValue().setFormulaValue(formula),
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
    }

    fun lastFilledFormula(
        colIndex: Int,
        firstRow: Int,
        lastRow: Int,
    ): String {
        val col = columnToLetter(colIndex)
        val r1 = firstRow + 1
        val r2 = lastRow + 1
        val range = "$col$r1:$col$r2"
        return """=IFERROR(INDEX($range;MATCH(2;1/(LEN($range)>0)));"")"""
    }

    fun columnToLetter(idx: Int): String {
        var n = idx
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }
}
