package com.example.sheets.export.domain.mapper

import com.example.sheets.export.contract.RenderColumn
import com.example.sheets.export.contract.RenderOptions
import com.example.sheets.export.contract.RenderSheet
import com.example.sheets.export.domain.i18n.EnumLabels
import com.google.api.services.sheets.v4.model.Border
import com.google.api.services.sheets.v4.model.Borders
import com.google.api.services.sheets.v4.model.CellData
import com.google.api.services.sheets.v4.model.CellFormat
import com.google.api.services.sheets.v4.model.Color
import com.google.api.services.sheets.v4.model.ExtendedValue
import com.google.api.services.sheets.v4.model.Request
import com.google.api.services.sheets.v4.model.RowData
import com.google.api.services.sheets.v4.model.TextFormat

class ColumnConfigMetaRowBuilder(
    private val sheet: RenderSheet,
    private val options: RenderOptions,
) {
    private val sortedColumns: List<RenderColumn> = sheet.columns.sortedBy { it.orderNum }

    data class MetaBlock(
        val rows: List<RowData>,
        val optionColorRequests: List<Request>,
    )

    fun build(): MetaBlock {
        if (!options.columnConfigDrawer) return MetaBlock(emptyList(), emptyList())

        val rows = mutableListOf<RowData>()

        for ((label, fn) in buildParamDefs()) {
            val hasValue = sortedColumns.drop(1).any { col -> fn(col) != null }
            if (hasValue) {
                rows.add(buildRow(label, fn))
            }
        }

        return MetaBlock(rows, emptyList())
    }

    private fun buildParamDefs(): List<Pair<String, (RenderColumn) -> String?>> {
        val defs = mutableListOf<Pair<String, (RenderColumn) -> String?>>()
        defs.add(
            "Макс. балл" to { col: RenderColumn ->
                col.config["maxScore"]?.let { v -> formatNumber(v) }
            },
        )
        defs.add(
            "Мин. балл (зачётный)" to { col: RenderColumn ->
                col.config["minScore"]?.let { v ->
                    val n = toDoubleOrNull(v) ?: return@let null
                    if (n == 0.0) null else formatNumber(v)
                }
            },
        )
        defs.add(
            "Вес, %" to { col: RenderColumn ->
                col.config["weight"]?.let { v ->
                    val n = toDoubleOrNull(v) ?: return@let null
                    if (n == 0.0) null else formatNumber(v)
                }
            },
        )
        defs.add(
            "Срок сдачи" to { col: RenderColumn ->
                col.config["deadline"]?.toString()?.takeIf { s -> s.isNotBlank() }
            },
        )
        defs.add(
            "Обязательный" to { col: RenderColumn ->
                col.config["required"]?.let { v -> boolLabel(v) }
            },
        )

        defs.add(
            "Дата занятия" to { col: RenderColumn ->
                col.config["date"]?.toString()?.takeIf { s -> s.isNotBlank() }
            },
        )
        defs.add(
            "Тема" to { col: RenderColumn ->
                col.config["topic"]
                    ?.toString()
                    ?.takeIf { s -> s.isNotBlank() }
                    ?.let { s -> if (s.length > 60) s.take(57) + "…" else s }
            },
        )
        defs.add(
            "Агрегация" to { col: RenderColumn ->
                col.config["aggregationType"]
                    ?.toString()
                    ?.let { EnumLabels.resolve("aggregationType", it) }
            },
        )
        defs.add(
            "Правило допуска" to { col: RenderColumn ->
                col.config["admissionRule"]
                    ?.toString()
                    ?.let { EnumLabels.resolve("admissionRule", it) }
            },
        )
        defs.add(
            "Порог" to { col: RenderColumn ->
                col.config["threshold"]?.let { v -> formatNumber(v) }
                    ?: col.config["thresholds"]?.let { v ->
                        when (v) {
                            is List<*> -> v.joinToString("; ") { it.toString() }.takeIf { s -> s.isNotBlank() }
                            else -> v.toString().takeIf { s -> s.isNotBlank() }
                        }
                    }
            },
        )
        defs.add(
            "Шкала" to { col: RenderColumn ->
                col.config["scaleMapping"]?.let { v -> formatScaleMapping(v) }
            },
        )

        return defs
    }

    private fun formatScaleMapping(raw: Any): String? =
        when (raw) {
            is Map<*, *> ->
                raw.entries
                    .joinToString("; ") { (k, v) -> "$k→$v" }
                    .takeIf { it.isNotBlank() }
            is List<*> ->
                raw
                    .mapNotNull { entry ->
                        if (entry is Map<*, *>) {
                            val from = entry["from"] ?: entry["min"]
                            val to = entry["to"] ?: entry["max"]
                            val grade = entry["grade"] ?: entry["value"]
                            if (from != null && grade != null) "$from${if (to != null) "-$to" else ""}→$grade" else null
                        } else {
                            null
                        }
                    }.joinToString("; ")
                    .takeIf { it.isNotBlank() }
            is String -> raw.takeIf { it.isNotBlank() }
            else -> null
        }

    private fun buildRow(
        label: String,
        valueFn: (RenderColumn) -> String?,
    ): RowData {
        val cells =
            sortedColumns.mapIndexed { idx, col ->
                if (idx == 0) {
                    labelCell(label)
                } else {
                    val value = valueFn(col)
                    if (value != null) metaValueCell(value) else metaEmptyCell()
                }
            }
        return RowData().setValues(cells)
    }

    private fun labelCell(label: String): CellData =
        CellData()
            .setUserEnteredValue(ExtendedValue().setStringValue(label))
            .setUserEnteredFormat(buildMetaLabelFormat())

    private fun metaValueCell(value: String): CellData =
        CellData()
            .setUserEnteredValue(ExtendedValue().setStringValue(value))
            .setUserEnteredFormat(buildMetaValueFormat())

    private fun metaEmptyCell(): CellData =
        CellData()
            .setUserEnteredValue(ExtendedValue().setStringValue(""))
            .setUserEnteredFormat(buildMetaValueFormat())

    private fun buildMetaLabelFormat(): CellFormat =
        CellFormat()
            .setBackgroundColor(Color().setRed(0.90f).setGreen(0.94f).setBlue(0.98f))
            .setTextFormat(TextFormat().setItalic(true).setFontSize(8))
            .setHorizontalAlignment("LEFT")
            .setWrapStrategy("WRAP")
            .setBorders(buildMetaBorder())

    private fun buildMetaValueFormat(): CellFormat =
        CellFormat()
            .setBackgroundColor(Color().setRed(0.96f).setGreen(0.98f).setBlue(1.0f))
            .setTextFormat(TextFormat().setFontSize(8))
            .setHorizontalAlignment("CENTER")
            .setWrapStrategy("CLIP")
            .setBorders(buildMetaBorder())

    private fun buildMetaBorder(): Borders {
        val border =
            Border()
                .setStyle("SOLID")
                .setColor(Color().setRed(0.78f).setGreen(0.85f).setBlue(0.93f))
        return Borders()
            .setTop(border)
            .setBottom(border)
            .setLeft(border)
            .setRight(border)
    }

    private fun formatNumber(v: Any): String? {
        val d = toDoubleOrNull(v) ?: return null
        return if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()
    }

    private fun toDoubleOrNull(v: Any): Double? =
        when (v) {
            is Number -> v.toDouble()
            is String -> v.toDoubleOrNull()
            else -> null
        }

    private fun boolLabel(v: Any): String =
        when {
            v is Boolean -> if (v) "Да" else "Нет"
            v.toString().lowercase() in listOf("true", "1", "yes", "да") -> "Да"
            else -> "Нет"
        }
}
