package com.example.sheets.core.template.interfaces.rest.dto

import com.example.sheets.core.common.ApplyScope
import com.example.sheets.core.common.ColumnKind
import com.example.sheets.core.common.ConditionType
import com.example.sheets.core.common.DataType
import com.example.sheets.core.common.FormatScope
import com.example.sheets.core.common.GradingMethod
import com.example.sheets.core.common.HorizontalAlignment
import com.example.sheets.core.common.InputType
import com.example.sheets.core.common.VerticalAlignment
import com.example.sheets.core.export.contract.EnumOption
import com.example.sheets.core.template.infrastructure.bootstrap.ColumnSpec
import com.example.sheets.core.template.infrastructure.bootstrap.ConditionalFormattingRuleSpec
import com.example.sheets.core.template.infrastructure.bootstrap.FormattingRuleSpec
import com.example.sheets.core.template.infrastructure.bootstrap.GroupSpec
import com.example.sheets.core.template.infrastructure.bootstrap.SheetSpec
import com.example.sheets.core.template.infrastructure.bootstrap.SourceRef
import com.example.sheets.core.template.infrastructure.bootstrap.SystemTemplateSpec
import com.example.sheets.core.template.infrastructure.bootstrap.ValidationRuleSpec
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern

data class SystemTemplateSpecRequest(
    @field:NotBlank
    @field:Pattern(regexp = "SYSTEM_.+", message = "code must start with 'SYSTEM_'")
    val code: String,
    @field:NotBlank
    val title: String,
    val description: String? = null,
    val author: String? = null,
    val sheets: List<SheetSpecJson>,
)

data class SheetSpecJson(
    @field:NotBlank val title: String,
    val columns: List<ColumnSpecJson>,
    val groups: List<GroupSpecJson> = emptyList(),
)

data class ColumnSpecJson(
    @field:NotBlank val key: String,
    val kind: ColumnKind,
    @field:NotBlank val title: String,
    val width: Int? = null,
    val editable: Boolean = false,
    val dataType: DataType? = null,
    val gradingMethod: GradingMethod? = null,
    val sourceRef: String? = null,
    val config: Map<String, Any?>? = null,
    val sources: List<SourceRefJson> = emptyList(),
    val sourceIndicator: SourceRefJson? = null,
    val validationRule: ValidationRuleSpecJson? = null,
    val formattingRules: List<FormattingRuleSpecJson> = emptyList(),
    val conditionalFormattingRules: List<ConditionalFormattingRuleSpecJson> = emptyList(),
)

data class SourceRefJson(
    val type: String,
    val key: String,
    val sheetTitle: String? = null,
)

data class GroupSpecJson(
    @field:NotBlank val title: String,
    val columnKeys: List<String>,
    val primaryColumnKey: String? = null,
    val collapsedByDefault: Boolean = false,
)

data class ValidationRuleSpecJson(
    val inputType: InputType,
    val editable: Boolean = true,
    val required: Boolean = false,
    val minValue: Double? = null,
    val maxValue: Double? = null,
    val defaultValue: String? = null,
    val errorMessage: String? = null,
    val options: List<EnumOption>? = null,
)

data class FormattingRuleSpecJson(
    val scope: FormatScope = FormatScope.ALL,
    val dateFormat: String? = null,
    val fontFamily: String? = null,
    val fontSize: Int? = null,
    val textColor: String? = null,
    val backgroundColor: String? = null,
    val bold: Boolean? = null,
    val italic: Boolean? = null,
    val horizontalAlign: HorizontalAlignment? = null,
    val verticalAlign: VerticalAlignment? = null,
    val wrapText: Boolean? = null,
)

data class ConditionalFormattingRuleSpecJson(
    val applyTo: ApplyScope = ApplyScope.CELL,
    val conditionType: ConditionType,
    val conditionValue: String? = null,
    val textColor: String? = null,
    val backgroundColor: String? = null,
    val bold: Boolean? = null,
    val italic: Boolean? = null,
    val strikethrough: Boolean? = null,
    val priority: Int = 0,
)

fun SystemTemplateSpecRequest.toSystemTemplateSpec(): SystemTemplateSpec =
    SystemTemplateSpec(
        code = code,
        title = title,
        description = description ?: "",
        author = author ?: "Система",
        sheets = sheets.mapIndexed { idx, sheet -> sheet.toSheetSpec(idx) },
    )

private fun SheetSpecJson.toSheetSpec(orderNum: Int) =
    SheetSpec(
        title = title,
        orderNum = orderNum,
        columns = columns.map { it.toColumnSpec() },
        groups =
            groups.mapIndexed { idx, g ->
                GroupSpec(
                    title = g.title,
                    columnKeys = g.columnKeys,
                    primaryColumnKey = g.primaryColumnKey,
                    collapsedByDefault = g.collapsedByDefault,
                    orderNum = idx,
                )
            },
    )

private fun ColumnSpecJson.toColumnSpec() =
    ColumnSpec(
        key = key,
        kind = kind,
        title = title,
        width = width,
        editable = editable,
        dataType = dataType,
        gradingMethod = gradingMethod,
        sourceRef = sourceRef,
        config = config?.toMutableMap(),
        sources = sources.map { it.toSourceRef() },
        sourceIndicator = sourceIndicator?.toSourceRef(),
        validationRule = validationRule?.toSpec() ?: autoValidation(),
        formattingRules = formattingRules.map { it.toSpec() },
        conditionalFormattingRules = conditionalFormattingRules.map { it.toSpec() },
    )

private fun ColumnSpecJson.autoValidation(): ValidationRuleSpec? {
    return when (kind) {
        ColumnKind.SYSTEM, ColumnKind.INDICATOR -> {
            null
        }

        ColumnKind.LESSON -> {
            ValidationRuleSpec(
                inputType = InputType.DROPDOWN,
                editable = true,
                required = false,
                options =
                    listOf(
                        EnumOption("PRESENT", "Присутствовал", color = "#E6F4EA", textColor = "#137333"),
                        EnumOption("ABSENT", "Отсутствовал", color = "#FCE8E6", textColor = "#B31412"),
                        EnumOption("EXCUSED", "По уваж. причине", color = "#FEF7E0", textColor = "#B06000"),
                        EnumOption("LATE", "Опоздал", color = "#E8F0FE", textColor = "#1967D2"),
                    ),
            )
        }

        ColumnKind.EXTRA_FIELD -> {
            ValidationRuleSpec(
                inputType =
                    when (dataType) {
                        DataType.DATE, DataType.DATETIME -> InputType.DATE_PICKER
                        DataType.BOOLEAN -> InputType.CHECKBOX
                        DataType.INTEGER, DataType.DOUBLE -> InputType.NUMBER
                        DataType.ENUM -> InputType.DROPDOWN
                        else -> InputType.TEXT
                    },
                editable = true,
                required = false,
                defaultValue = config?.get("defaultValue") as? String,
            )
        }

        ColumnKind.CONTROL -> {
            val gm = gradingMethod ?: return null
            val required = (config?.get("required") as? Boolean) ?: false
            val minScore = (config?.get("minScore") as? Number)?.toDouble()
            val maxScore = (config?.get("maxScore") as? Number)?.toDouble()
            when (gm) {
                GradingMethod.PASS_FAIL -> {
                    ValidationRuleSpec(
                        inputType = InputType.DROPDOWN,
                        editable = true,
                        required = required,
                        options =
                            listOf(
                                EnumOption("Зачтено", "Зачтено", color = "#E6F4EA", textColor = "#137333"),
                                EnumOption("Не зачтено", "Не зачтено", color = "#FCE8E6", textColor = "#B31412"),
                            ),
                    )
                }

                GradingMethod.FIVE_POINT -> {
                    ValidationRuleSpec(
                        inputType = InputType.NUMBER,
                        editable = true,
                        required = required,
                        minValue = 2.0,
                        maxValue = 5.0,
                    )
                }

                GradingMethod.POINTS,
                GradingMethod.HUNDRED_POINT,
                GradingMethod.PERCENTAGE,
                -> {
                    ValidationRuleSpec(
                        inputType = InputType.NUMBER,
                        editable = true,
                        required = required,
                        minValue = minScore ?: 0.0,
                        maxValue = maxScore ?: if (gm == GradingMethod.HUNDRED_POINT) 100.0 else null,
                    )
                }

                GradingMethod.LETTER -> {
                    ValidationRuleSpec(
                        inputType = InputType.DROPDOWN,
                        editable = true,
                        required = required,
                        options =
                            listOf(
                                EnumOption("A", "A", color = "#E6F4EA", textColor = "#137333"),
                                EnumOption("B", "B", color = "#E8F0FE", textColor = "#1967D2"),
                                EnumOption("C", "C", color = "#FEF7E0", textColor = "#B06000"),
                                EnumOption("D", "D", color = "#FEF7E0", textColor = "#B06000"),
                                EnumOption("E", "E", color = "#FCE8E6", textColor = "#B31412"),
                                EnumOption("F", "F", color = "#FCE8E6", textColor = "#B31412"),
                            ),
                    )
                }
            }
        }
    }
}

private fun SourceRefJson.toSourceRef(): SourceRef =
    when (type.uppercase().trim()) {
        "LOCAL" -> {
            SourceRef.Local(key)
        }

        "CROSS_SHEET" -> {
            SourceRef.CrossSheet(
                sheetTitle =
                    sheetTitle
                        ?: error("SourceRef type=CROSS_SHEET requires 'sheetTitle', got null for key='$key'"),
                key = key,
            )
        }

        else -> {
            error("Unknown SourceRef type='$type'. Allowed values: LOCAL, CROSS_SHEET")
        }
    }

private fun ValidationRuleSpecJson.toSpec() =
    ValidationRuleSpec(
        inputType = inputType,
        editable = editable,
        required = required,
        minValue = minValue,
        maxValue = maxValue,
        defaultValue = defaultValue,
        errorMessage = errorMessage,
        options = options,
    )

private fun FormattingRuleSpecJson.toSpec() =
    FormattingRuleSpec(
        scope = scope,
        dateFormat = dateFormat,
        fontFamily = fontFamily,
        fontSize = fontSize,
        textColor = textColor,
        backgroundColor = backgroundColor,
        bold = bold,
        italic = italic,
        horizontalAlign = horizontalAlign,
        verticalAlign = verticalAlign,
        wrapText = wrapText,
    )

private fun ConditionalFormattingRuleSpecJson.toSpec() =
    ConditionalFormattingRuleSpec(
        applyTo = applyTo,
        conditionType = conditionType,
        conditionValue = conditionValue,
        textColor = textColor,
        backgroundColor = backgroundColor,
        bold = bold,
        italic = italic,
        strikethrough = strikethrough,
        priority = priority,
    )
