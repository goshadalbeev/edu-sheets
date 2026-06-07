package com.example.sheets.core.template.infrastructure.bootstrap

import com.example.sheets.core.common.AdmissionRule
import com.example.sheets.core.common.AggregationType
import com.example.sheets.core.common.ApplyScope
import com.example.sheets.core.common.ColumnKind
import com.example.sheets.core.common.ConditionType
import com.example.sheets.core.common.ControlType
import com.example.sheets.core.common.DataType
import com.example.sheets.core.common.FormatScope
import com.example.sheets.core.common.GradingMethod
import com.example.sheets.core.common.HorizontalAlignment
import com.example.sheets.core.common.IndicatorType
import com.example.sheets.core.common.InputType
import com.example.sheets.core.common.LessonFormat
import com.example.sheets.core.common.LessonType
import com.example.sheets.core.common.VerticalAlignment
import com.example.sheets.core.export.contract.EnumOption

data class SystemTemplateSpec(
    val code: String,
    val title: String,
    val description: String,
    val author: String = "Система",
    val sheets: List<SheetSpec>,
) {
    init {
        require(code.startsWith("SYSTEM_")) { "System template code must start with 'SYSTEM_'" }
        require(sheets.isNotEmpty()) { "Template '$code' must have at least one sheet" }
    }
}

data class SheetSpec(
    val title: String,
    val orderNum: Int,
    val columns: List<ColumnSpec>,
    val groups: List<GroupSpec> = emptyList(),
)

data class ColumnSpec(
    val key: String,
    val kind: ColumnKind,
    val title: String,
    val width: Int? = null,
    val editable: Boolean = false,
    val dataType: DataType? = null,
    val gradingMethod: GradingMethod? = null,
    val sourceRef: String? = null,
    val config: Map<String, Any?>? = null,
    val sources: List<SourceRef> = emptyList(),
    val sourceIndicator: SourceRef? = null,
    val validationRule: ValidationRuleSpec? = null,
    val formattingRules: List<FormattingRuleSpec> = emptyList(),
    val conditionalFormattingRules: List<ConditionalFormattingRuleSpec> = emptyList(),
)

data class GroupSpec(
    val title: String,
    val columnKeys: List<String>,
    val primaryColumnKey: String? = null,
    val collapsedByDefault: Boolean = false,
    val orderNum: Int = 0,
)

sealed class SourceRef {
    abstract val key: String

    data class Local(
        override val key: String,
    ) : SourceRef()

    data class CrossSheet(
        val sheetTitle: String,
        override val key: String,
    ) : SourceRef()

    companion object {
        fun local(key: String) = Local(key)

        fun cross(
            sheetTitle: String,
            key: String,
        ) = CrossSheet(sheetTitle, key)
    }
}

data class ValidationRuleSpec(
    val inputType: InputType,
    val editable: Boolean = true,
    val required: Boolean = false,
    val minValue: Double? = null,
    val maxValue: Double? = null,
    val defaultValue: String? = null,
    val errorMessage: String? = null,
    val options: List<EnumOption>? = null,
)

data class FormattingRuleSpec(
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

data class ConditionalFormattingRuleSpec(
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

fun templateSpec(
    code: String,
    title: String,
    block: TemplateBuilder.() -> Unit,
): SystemTemplateSpec {
    val b = TemplateBuilder(code, title)
    b.block()
    return b.build()
}

@DslMarker
annotation class SystemTemplateDsl

@SystemTemplateDsl
class TemplateBuilder(
    private val code: String,
    private val title: String,
) {
    private var description: String = ""
    private var author: String = "Система"
    private val sheets = mutableListOf<SheetSpec>()

    fun description(text: String) {
        description = text
    }

    fun author(name: String) {
        author = name
    }

    fun sheet(
        title: String,
        block: SheetBuilder.() -> Unit,
    ) {
        val sb = SheetBuilder(title, sheets.size)
        sb.block()
        sheets += sb.build()
    }

    internal fun build() =
        SystemTemplateSpec(
            code = code,
            title = title,
            description = description,
            author = author,
            sheets = sheets.toList(),
        )
}

@SystemTemplateDsl
class SheetBuilder(
    private val title: String,
    private val orderNum: Int,
) {
    private val columns = mutableListOf<ColumnSpec>()
    private val groups = mutableListOf<GroupSpec>()

    fun student(
        title: String = "Студент",
        key: String = "student",
        width: Int = 220,
    ) {
        columns +=
            ColumnSpec(
                key = key,
                kind = ColumnKind.SYSTEM,
                title = title,
                width = width,
                editable = false,
                sourceRef = "student.name",
                config = emptyMap(),
            )
    }

    @Suppress("LongParameterList")
    fun control(
        key: String,
        title: String,
        controlType: ControlType,
        gradingMethod: GradingMethod,
        maxScore: Double? = null,
        minScore: Double? = null,
        required: Boolean = false,
        weight: Double? = null,
        width: Int? = 100,
        validation: ValidationRuleSpec? = null,
        conditional: List<ConditionalFormattingRuleSpec> = emptyList(),
        formatting: List<FormattingRuleSpec> = emptyList(),
        attemptLog: Map<String, Any?>? = null,
    ) {
        val config =
            buildMap<String, Any?> {
                put("controlType", controlType.name)
                if (maxScore != null) put("maxScore", maxScore)
                if (minScore != null) put("minScore", minScore)
                if (required) put("required", true)
                if (weight != null) put("weight", weight)
                if (attemptLog != null) put("attemptLog", attemptLog)
            }
        columns +=
            ColumnSpec(
                key = key,
                kind = ColumnKind.CONTROL,
                title = title,
                width = width,
                editable = true,
                gradingMethod = gradingMethod,
                config = config,
                validationRule = validation ?: defaultValidation(gradingMethod, required, minScore, maxScore),
                conditionalFormattingRules = conditional,
                formattingRules = formatting,
            )
    }

    @Suppress("LongParameterList")
    fun lesson(
        key: String,
        title: String,
        lessonType: LessonType,
        format: LessonFormat = LessonFormat.IN_PERSON,
        topic: String? = null,
        date: String? = null,
        width: Int? = 60,
        gradingMethod: GradingMethod? = null,
    ) {
        val config =
            buildMap<String, Any?> {
                put("lessonType", lessonType.name)
                put("format", format.name)
                if (topic != null) put("topic", topic)
                if (date != null) put("date", date)
            }
        columns +=
            ColumnSpec(
                key = key,
                kind = ColumnKind.LESSON,
                title = title,
                width = width,
                editable = true,
                gradingMethod = gradingMethod,
                config = config,
                validationRule =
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
                        defaultValue = null,
                    ),
            )
    }

    fun extraField(
        key: String,
        title: String,
        dataType: DataType,
        defaultValue: String? = null,
        width: Int? = 160,
        required: Boolean = false,
        attemptLog: Map<String, Any?>? = null,
    ) {
        val config =
            buildMap<String, Any?> {
                if (defaultValue != null) put("defaultValue", defaultValue)
                if (attemptLog != null) put("attemptLog", attemptLog)
            }
        columns +=
            ColumnSpec(
                key = key,
                kind = ColumnKind.EXTRA_FIELD,
                title = title,
                width = width,
                editable = true,
                dataType = dataType,
                config = config,
                validationRule =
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
                        required = required,
                        defaultValue = defaultValue,
                    ),
            )
    }

    @Suppress("LongParameterList")
    fun indicator(
        key: String,
        title: String,
        indicatorType: IndicatorType,
        aggregation: AggregationType,
        gradingMethod: GradingMethod,
        sources: List<SourceRef> = emptyList(),
        sourceIndicator: SourceRef? = null,
        admissionRule: AdmissionRule? = null,
        threshold: Number? = null,
        scaleMapping: List<ScaleMappingRow>? = null,
        expression: String? = null,
        presentValues: List<String>? = null,
        condition: Map<String, Any?>? = null,
        rounding: String? = null,
        width: Int? = 110,
        conditional: List<ConditionalFormattingRuleSpec> = emptyList(),
    ) {
        require(sources.isEmpty() || sourceIndicator == null) {
            "indicator '$key': use either 'sources' or 'sourceIndicator', not both. " +
                "If both are set, 'sources' wins for sourceColumnIds but 'sourceIndicator' " +
                "takes precedence in SemesterGradeHandler.evaluate() — result is undefined."
        }
        val config =
            buildMap<String, Any?> {
                put("indicatorType", indicatorType.name)
                put("aggregationType", aggregation.name)
                if (admissionRule != null) put("admissionRule", admissionRule.name)
                if (threshold != null) put("threshold", threshold)
                if (scaleMapping != null) {
                    put(
                        "scaleMapping",
                        scaleMapping.map { row ->
                            mapOf(
                                "from" to row.from,
                                "to" to row.to,
                                "grade" to row.grade,
                            )
                        },
                    )
                }
                if (expression != null) put("expression", expression)
                if (presentValues != null) put("presentValues", presentValues)
                if (condition != null) put("condition", condition)
                if (rounding != null) put("rounding", rounding)
            }
        columns +=
            ColumnSpec(
                key = key,
                kind = ColumnKind.INDICATOR,
                title = title,
                width = width,
                editable = false,
                gradingMethod = gradingMethod,
                config = config,
                sources = sources,
                sourceIndicator = sourceIndicator,
                conditionalFormattingRules = conditional,
            )
    }

    fun group(
        title: String,
        columnKeys: List<String>,
        primaryKey: String? = null,
        collapsedByDefault: Boolean = false,
    ) {
        groups +=
            GroupSpec(
                title = title,
                columnKeys = columnKeys,
                primaryColumnKey = primaryKey,
                collapsedByDefault = collapsedByDefault,
                orderNum = groups.size,
            )
    }

    internal fun build() =
        SheetSpec(
            title = title,
            orderNum = orderNum,
            columns = columns.toList(),
            groups = groups.toList(),
        )

    private fun defaultValidation(
        gradingMethod: GradingMethod,
        required: Boolean,
        minScore: Double?,
        maxScore: Double?,
    ): ValidationRuleSpec =
        when (gradingMethod) {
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

            GradingMethod.POINTS, GradingMethod.HUNDRED_POINT, GradingMethod.PERCENTAGE -> {
                ValidationRuleSpec(
                    inputType = InputType.NUMBER,
                    editable = true,
                    required = required,
                    minValue = minScore ?: 0.0,
                    maxValue = maxScore ?: if (gradingMethod == GradingMethod.HUNDRED_POINT) 100.0 else null,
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

data class ScaleMappingRow(
    val from: Number,
    val to: Number,
    val grade: Any,
)
