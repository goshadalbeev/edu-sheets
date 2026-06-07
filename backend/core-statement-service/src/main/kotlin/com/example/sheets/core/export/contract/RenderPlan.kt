package com.example.sheets.core.export.contract

import java.time.Instant
import java.time.LocalDate

data class RenderPlan(
    val statementInstanceId: Long,
    val templateVersionId: Long,
    val disciplineOfferingId: Long,
    val documentTitle: String,
    val author: String?,
    val authorEmail: String? = null,
    val compiledAt: Instant,
    val sheets: List<RenderSheet>,
    val options: RenderOptions = RenderOptions(),
)

data class RenderOptions(
    val columnConfigDrawer: Boolean = false,
    val attemptLogEnabled: Boolean = true,
    val attemptLogHardCap: Int = 20,
    val locale: String = "ru",
)

enum class AttemptAggregation { LAST_FILLED, FIRST_FILLED, BEST, AVG }

data class RenderAttemptLogSpec(
    val enabled: Boolean,
    val maxAttempts: Int,
    val aggregation: AttemptAggregation,
    val slotLabelTemplate: String = "Итерация {n}",
)

data class RenderAttemptSlot(
    val attemptIndex: Int,
    val cells: List<RenderAttemptCell>,
)

data class RenderAttemptCell(
    val columnBindingId: Long,
    val valueText: String? = null,
    val valueNumber: Double? = null,
    val valueBoolean: Boolean? = null,
    val valueDate: LocalDate? = null,
    val valueDatetime: Instant? = null,
    val valueJson: String? = null,
    val notedAt: LocalDate? = null,
    val note: String? = null,
    val valueSource: CellValueSource,
)

data class RenderSheet(
    val sheetInstanceId: Long,
    val title: String,
    val orderNum: Int,
    val columns: List<RenderColumn>,
    val groups: List<RenderColumnGroup>,
    val rows: List<RenderRow>,
    val cells: List<RenderCell>,
    val validations: List<RenderValidation>,
    val formatting: List<RenderFormatting>,
    val conditionalFormatting: List<RenderConditionalFormatting>,
    val formulas: List<RenderFormula>,
)

data class RenderColumn(
    val bindingId: Long,
    val bindingKey: String,
    val templateColumnId: Long,
    val columnKind: ColumnKind,
    val title: String,
    val orderNum: Int,
    val width: Int?,
    val editable: Boolean,
    val dataType: DataType?,
    val gradingMethod: GradingMethod?,
    val config: Map<String, Any?> = emptyMap(),
    val attemptLog: RenderAttemptLogSpec? = null,
)

data class RenderColumnGroup(
    val groupId: Long,
    val parentGroupId: Long?,
    val title: String,
    val orderNum: Int,
    val collapsedByDefault: Boolean,
    val primaryColumnBindingId: Long?,
    val columnBindingIds: List<Long>,
)

data class RenderRow(
    val rowId: Long,
    val rowKind: RowKind,
    val rowOrder: Int,
    val displayLabel: String,
    val studentId: Long? = null,
    val groupId: Long? = null,
    val groupTitle: String? = null,
    val metadata: Map<String, String> = emptyMap(),
    val attempts: List<RenderAttemptSlot> = emptyList(),
)

data class RenderCell(
    val rowId: Long,
    val columnBindingId: Long,
    val valueSource: CellValueSource,
    val valueText: String? = null,
    val valueNumber: Double? = null,
    val valueBoolean: Boolean? = null,
    val valueDate: LocalDate? = null,
    val valueDatetime: Instant? = null,
    val valueJson: String? = null,
    val displayValue: String? = null,
)

data class RenderValidation(
    val columnBindingId: Long,
    val inputType: InputType,
    val editable: Boolean,
    val required: Boolean,
    val minValue: Double?,
    val maxValue: Double?,
    val defaultValue: String?,
    val errorMessage: String?,
    val options: List<EnumOption> = emptyList(),
)

data class RenderFormatting(
    val columnBindingId: Long,
    val scope: FormatScope,
    val dateFormat: String?,
    val fontFamily: String?,
    val fontSize: Int?,
    val textColor: String?,
    val backgroundColor: String?,
    val bold: Boolean?,
    val italic: Boolean?,
    val horizontalAlign: HorizontalAlign?,
    val verticalAlign: VerticalAlign?,
    val wrapText: Boolean?,
)

data class RenderConditionalFormatting(
    val columnBindingId: Long,
    val applyTo: ApplyScope,
    val conditionType: ConditionType,
    val conditionValue: String?,
    val textColor: String?,
    val backgroundColor: String?,
    val bold: Boolean?,
    val italic: Boolean?,
    val strikethrough: Boolean?,
    val priority: Int,
)

data class RenderFormula(
    val formulaId: Long,
    val title: String?,
    val targetColumnBindingId: Long,
    val expression: String,
    val dependencyColumnBindingIds: List<Long>,
)
