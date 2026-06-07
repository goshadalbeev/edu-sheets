package com.example.sheets.core.template.domain.service

import com.example.sheets.core.common.AdmissionRule
import com.example.sheets.core.common.AggregationType
import com.example.sheets.core.common.ColumnKind
import com.example.sheets.core.common.ControlType
import com.example.sheets.core.common.GradingMethod
import com.example.sheets.core.common.IndicatorType
import com.example.sheets.core.template.domain.model.StatementTemplateVersion
import com.example.sheets.core.template.domain.model.TemplateColumn

class TemplateValidator {
    fun validate(version: StatementTemplateVersion): ValidationReport {
        val violations = mutableListOf<String>()

        val sheets = version.sheets
        if (sheets.isEmpty()) {
            violations += "Template version must contain at least one sheet"
        }

        val allColumnIds = mutableSetOf<Long>()
        val columnKindsById = mutableMapOf<Long, ColumnKind>()
        val columnById = mutableMapOf<Long, TemplateColumn>()
        val columnKeysBySheet = mutableMapOf<Long, MutableSet<String>>()

        sheets.forEach { sheet ->
            val sheetId = sheet.id ?: 0L
            val keys = columnKeysBySheet.getOrPut(sheetId) { mutableSetOf() }
            if (sheet.columns.isEmpty()) {
                violations += "Sheet '${sheet.title}' must contain at least one column"
            }
            sheet.columns.forEach { column ->
                val columnId = column.id ?: 0L
                if (!keys.add(column.columnKey)) {
                    violations += "Sheet '${sheet.title}' has duplicate column key '${column.columnKey}'"
                }
                allColumnIds.add(columnId)
                columnKindsById[columnId] = column.columnKind
                columnById[columnId] = column
                validateColumnKindConfig(column.columnKind, column, violations)
            }
            sheet.columnGroups.forEach { group ->
                val referencedIds = group.groupColumns.map { it.columnId }
                referencedIds.forEach { refId ->
                    if (!allColumnIds.contains(refId) && refId != 0L) {
                        violations += "Group '${group.title}' references unknown column id=$refId"
                    }
                    if (columnKindsById[refId] == ColumnKind.SYSTEM) {
                        violations += "Group '${group.title}' must not include SYSTEM column id=$refId"
                    }
                }
                group.primaryColumnId?.let { pc ->
                    if (!referencedIds.contains(pc)) {
                        violations += "Group '${group.title}' primary column must be part of the group"
                    }
                    if (columnKindsById[pc] == ColumnKind.SYSTEM) {
                        violations += "Group '${group.title}' primary column must not be SYSTEM"
                    }
                }
            }
        }

        val finalControlColumns =
            sheets.flatMap { sheet ->
                sheet.columns.filter { col ->
                    col.columnKind == ColumnKind.CONTROL &&
                        (col.config?.get("controlType") as? String)
                            ?.let { runCatching { ControlType.valueOf(it) }.getOrNull() }
                            ?.let { it in FINAL_CONTROL_TYPES } == true
                }
            }
        if (finalControlColumns.size > 1) {
            val names = finalControlColumns.joinToString { "'${it.title}'" }
            violations +=
                "Template version must contain at most one final CONTROL column (EXAM/PASS/SCORE); found ${finalControlColumns.size}: $names"
        }

        finalControlColumns.forEach { col ->
            val controlTypeRaw = col.config?.get("controlType") as? String ?: return@forEach
            val controlType = runCatching { ControlType.valueOf(controlTypeRaw) }.getOrNull() ?: return@forEach
            val expectedGrading = FINAL_CONTROL_GRADING[controlType] ?: return@forEach
            if (col.gradingMethod != expectedGrading) {
                violations += "Column '${col.title}' is a final CONTROL column (controlType=$controlType) " +
                    "but gradingMethod=${col.gradingMethod}; expected $expectedGrading"
            }
        }

        sheets.forEach { sheet ->
            sheet.columns.filter { it.columnKind == ColumnKind.INDICATOR }.forEach { column ->
                validateIndicatorSources(column, columnKindsById, columnById, violations)
            }
        }

        val allColumnKeys: Set<String> = columnKeysBySheet.values.flatMap { it }.toSet()

        version.formulas.forEach { formula ->
            if (formula.targetColumnId !in allColumnIds && formula.targetColumnId != 0L) {
                violations += "Formula '${formula.title ?: formula.expression}' targets unknown column id=${formula.targetColumnId}"
            }
            formula.dependencies.forEach { dep ->
                if (dep.dependsOnColumnId !in allColumnIds && dep.dependsOnColumnId != 0L) {
                    violations += "Formula '${formula.title ?: formula.expression}' depends on unknown column id=${dep.dependsOnColumnId}"
                }
            }
            val targetKind = columnKindsById[formula.targetColumnId]
            if (targetKind != null && targetKind !in allowedFormulaTargetKinds) {
                val reason =
                    if (targetKind == ColumnKind.INDICATOR) {
                        "Formula cannot target column of kind=INDICATOR — use column.config.indicatorType=CUSTOM instead"
                    } else {
                        "Formula cannot target column of kind=$targetKind"
                    }
                violations += reason
            }
            validateIflExpression(
                expression = formula.expression,
                context = "Formula '${formula.title ?: "unnamed"}'",
                knownKeys = allColumnKeys,
                knownIds = allColumnIds,
                violations = violations,
            )
        }
        sheets.forEach { sheet ->
            sheet.columns
                .filter { it.columnKind == ColumnKind.INDICATOR }
                .forEach { column ->
                    val aggType = column.config?.get("aggregationType") as? String
                    if (aggType == "CUSTOM") {
                        val expr = column.config?.get("expression") as? String
                        if (!expr.isNullOrBlank()) {
                            validateIflExpression(
                                expression = expr,
                                context = "Column '${column.title}'",
                                knownKeys = allColumnKeys,
                                knownIds = allColumnIds,
                                violations = violations,
                            )
                        }
                    }
                }
        }

        return ValidationReport(violations)
    }

    private fun validateColumnKindConfig(
        kind: ColumnKind,
        column: TemplateColumn,
        violations: MutableList<String>,
    ) {
        val config = column.config.orEmpty()
        when (kind) {
            ColumnKind.CONTROL -> {
                if (config["controlType"] == null) {
                    violations += "Column '${column.title}' of kind=CONTROL must declare controlType in config"
                } else {
                    val controlTypeRaw = config["controlType"] as? String
                    val controlType = controlTypeRaw?.let { runCatching { ControlType.valueOf(it) }.getOrNull() }
                    if (controlType != null) {
                        when {
                            controlType == ControlType.LECTURE -> {
                                if (column.gradingMethod != null) {
                                    violations +=
                                        "Column '${column.title}' is LECTURE control: gradingMethod must be null, got ${column.gradingMethod}"
                                }
                                listOf("maxScore", "minScore", "weight", "maxAttempts").forEach { f ->
                                    if (config[f] != null) {
                                        violations += "Column '${column.title}' is LECTURE: '$f' must be absent"
                                    }
                                }
                            }

                            controlType in FINAL_CONTROL_TYPES -> {
                                Unit
                            }

                            else -> {
                                val gradedGradingMethods =
                                    setOf(
                                        GradingMethod.POINTS,
                                        GradingMethod.HUNDRED_POINT,
                                        GradingMethod.FIVE_POINT,
                                        GradingMethod.PERCENTAGE,
                                        GradingMethod.PASS_FAIL,
                                        GradingMethod.LETTER,
                                    )
                                if (column.gradingMethod == null || column.gradingMethod !in gradedGradingMethods) {
                                    violations += "Column '${column.title}' (controlType=$controlType) must have gradingMethod " +
                                        "from ${gradedGradingMethods.map { it.name }}, got ${column.gradingMethod}"
                                }
                            }
                        }
                    }
                }
            }

            ColumnKind.LESSON -> {
                if (config["lessonType"] == null) {
                    violations += "Column '${column.title}' of kind=LESSON must declare lessonType in config"
                }
            }

            ColumnKind.INDICATOR -> {
                validateIndicatorConfig(column, violations)
            }

            ColumnKind.EXTRA_FIELD -> {
                if (column.dataType == null) {
                    violations += "Extra field '${column.title}' must declare dataType"
                }
            }

            ColumnKind.SYSTEM -> {
                Unit
            }
        }
    }

    private fun validateIndicatorConfig(
        column: TemplateColumn,
        violations: MutableList<String>,
    ) {
        val config = column.config.orEmpty()
        val title = column.title

        val indicatorTypeRaw = config["indicatorType"] as? String
        if (indicatorTypeRaw == null) {
            violations += "Column '$title' of kind=INDICATOR must declare indicatorType in config"
            return
        }
        val indicatorType = runCatching { IndicatorType.valueOf(indicatorTypeRaw) }.getOrNull()
        if (indicatorType == null) {
            violations += "Column '$title' has unknown indicatorType='$indicatorTypeRaw'"
            return
        }

        val preset =
            INDICATOR_MATRIX[indicatorType] ?: run {
                violations += "Column '$title' uses indicatorType=$indicatorType which has no validation preset"
                return
            }

        val aggregationRaw = config["aggregationType"] as? String
        if (aggregationRaw == null) {
            violations += "Column '$title' (indicatorType=$indicatorType) must declare aggregationType"
            return
        }
        val aggregation = runCatching { AggregationType.valueOf(aggregationRaw) }.getOrNull()
        if (aggregation == null || aggregation !in preset.allowedAggregations) {
            val allowed = preset.allowedAggregations.joinToString()
            violations += "Column '$title' (indicatorType=$indicatorType) uses aggregationType=$aggregationRaw; allowed: [$allowed]"
            return
        }

        when (indicatorType) {
            IndicatorType.TOTAL_SCORE,
            IndicatorType.AVERAGE_SCORE,
            -> {
                requireNonEmptyList(config, "sourceColumnIds", title, indicatorType, violations)
            }

            IndicatorType.ADMISSION -> {
                requireNonEmptyList(config, "sourceColumnIds", title, indicatorType, violations)
                val ruleRaw = config["admissionRule"] as? String
                val rule = runCatching { ruleRaw?.let { AdmissionRule.valueOf(it) } }.getOrNull()
                if (rule == null) {
                    violations += "Column '$title' (ADMISSION) must declare admissionRule"
                } else {
                    val expectedAggregation =
                        when (rule) {
                            AdmissionRule.ALL_REQUIRED_PASSED -> AggregationType.ALL_REQUIRED_PASSED
                            AdmissionRule.MIN_COUNT -> AggregationType.MIN_COUNT
                            AdmissionRule.MIN_TOTAL_SCORE -> AggregationType.MIN_TOTAL_SCORE
                            AdmissionRule.MIN_ATTENDANCE -> AggregationType.MIN_ATTENDANCE
                        }
                    if (aggregation != expectedAggregation) {
                        violations +=
                            "Column '$title' (ADMISSION) has admissionRule=$rule but aggregationType=$aggregation; expected aggregationType=$expectedAggregation"
                    }
                    if (rule != AdmissionRule.ALL_REQUIRED_PASSED && config["threshold"] == null) {
                        violations += "Column '$title' (ADMISSION.$rule) must declare threshold"
                    }
                }
            }

            IndicatorType.SEMESTER_GRADE -> {
                requireNonEmptyList(config, "sourceColumnIds", title, indicatorType, violations)
                if (aggregation == AggregationType.SCALE_MAPPING) {
                    val mapping = config["scaleMapping"] as? List<*>
                    if (mapping.isNullOrEmpty()) {
                        violations += "Column '$title' (SEMESTER_GRADE × SCALE_MAPPING) must declare non-empty scaleMapping"
                    } else {
                        mapping.forEachIndexed { idx, entry ->
                            val map = entry as? Map<*, *>
                            if (map == null || map["from"] == null || map["to"] == null || map["grade"] == null) {
                                violations += "Column '$title' scaleMapping[$idx] must have from, to, grade"
                            }
                        }
                    }
                } else if (aggregation == AggregationType.CUSTOM) {
                    if ((config["expression"] as? String).isNullOrBlank()) {
                        violations += "Column '$title' (SEMESTER_GRADE × CUSTOM) must declare non-empty expression"
                    }
                }
            }

            IndicatorType.ATTENDANCE_RATE -> {
                requireNonEmptyList(config, "sourceColumnIds", title, indicatorType, violations)
                val present = config["presentValues"] as? List<*>
                if (present.isNullOrEmpty()) {
                    violations += "Column '$title' (ATTENDANCE_RATE) must declare non-empty presentValues"
                }
            }

            IndicatorType.CUSTOM -> {
                if ((config["expression"] as? String).isNullOrBlank()) {
                    violations += "Column '$title' (CUSTOM) must declare non-empty expression"
                }
                val deps = config["dependencyColumnIds"] as? List<*>
                if (deps.isNullOrEmpty()) {
                    violations += "Column '$title' (CUSTOM) must declare dependencyColumnIds"
                }
            }
        }
    }

    private fun validateIndicatorSources(
        column: TemplateColumn,
        columnKindsById: Map<Long, ColumnKind>,
        columnById: Map<Long, TemplateColumn>,
        violations: MutableList<String>,
    ) {
        val config = column.config.orEmpty()
        val indicatorTypeRaw = config["indicatorType"] as? String ?: return
        val indicatorType = runCatching { IndicatorType.valueOf(indicatorTypeRaw) }.getOrNull() ?: return
        val preset = INDICATOR_MATRIX[indicatorType] ?: return

        val numericGradingMethods =
            setOf(
                GradingMethod.POINTS,
                GradingMethod.FIVE_POINT,
                GradingMethod.HUNDRED_POINT,
                GradingMethod.PERCENTAGE,
            )

        val sources = (config["sourceColumnIds"] as? List<*>).orEmpty()
        sources.forEach { raw ->
            val id = (raw as? Number)?.toLong() ?: return@forEach
            val kind =
                columnKindsById[id] ?: run {
                    violations += "Column '${column.title}' references unknown source column id=$id"
                    return@forEach
                }
            val src = columnById[id]
            if (!isValidIndicatorSource(src, indicatorType, config, numericGradingMethods)) {
                val allowed =
                    if (indicatorType == IndicatorType.ADMISSION) {
                        when (config["admissionRule"] as? String) {
                            AdmissionRule.MIN_ATTENDANCE.name -> "LESSON or INDICATOR"
                            AdmissionRule.ALL_REQUIRED_PASSED.name -> "CONTROL or INDICATOR"
                            else -> "numeric CONTROL or INDICATOR"
                        }
                    } else {
                        preset.allowedSourceKinds.joinToString()
                    }
                violations += "Column '${column.title}' (indicatorType=$indicatorType) source id=$id has kind=$kind; allowed: [$allowed]"
            }
            if (preset.requiresNumericSources) {
                if (src != null && src.gradingMethod != null && src.gradingMethod !in numericGradingMethods) {
                    violations += "Column '${column.title}' (indicatorType=$indicatorType) source '${src.title}' " +
                        "has non-numeric gradingMethod=${src.gradingMethod}; expected one of $numericGradingMethods"
                }
            }
        }

        val indicatorRef = config["sourceIndicatorId"] as? Number
        if (indicatorRef != null) {
            val refKind = columnKindsById[indicatorRef.toLong()]
            if (refKind != ColumnKind.INDICATOR) {
                violations += "Column '${column.title}' sourceIndicatorId=$indicatorRef must reference another INDICATOR column"
            }
        }
    }

    private fun isValidIndicatorSource(
        source: TemplateColumn?,
        indicatorType: IndicatorType,
        config: Map<String, Any?>,
        numericGradingMethods: Set<GradingMethod>,
    ): Boolean {
        if (source == null) return false
        if (indicatorType == IndicatorType.ADMISSION) {
            if (source.columnKind == ColumnKind.INDICATOR) return true
            val rule =
                (config["admissionRule"] as? String)
                    ?.let { runCatching { AdmissionRule.valueOf(it) }.getOrNull() }
                    ?: AdmissionRule.ALL_REQUIRED_PASSED
            return when (rule) {
                AdmissionRule.MIN_ATTENDANCE -> source.columnKind == ColumnKind.LESSON
                AdmissionRule.ALL_REQUIRED_PASSED -> source.columnKind == ColumnKind.CONTROL
                else -> source.columnKind == ColumnKind.CONTROL && source.gradingMethod in numericGradingMethods
            }
        }

        val preset = INDICATOR_MATRIX[indicatorType] ?: return false
        if (source.columnKind !in preset.allowedSourceKinds) return false
        return !preset.requiresNumericSources || source.gradingMethod in numericGradingMethods
    }

    private fun requireNonEmptyList(
        config: Map<String, Any?>,
        key: String,
        title: String,
        indicatorType: IndicatorType,
        violations: MutableList<String>,
    ) {
        val list = config[key] as? List<*>
        if (list.isNullOrEmpty()) {
            violations += "Column '$title' (indicatorType=$indicatorType) must declare non-empty $key"
        }
    }

    private fun validateIflExpression(
        expression: String,
        context: String,
        knownKeys: Set<String>,
        knownIds: Set<Long>,
        violations: MutableList<String>,
    ) {
        val syntaxErrors = FormulaParser.checkSyntax(expression)
        syntaxErrors.forEach { err ->
            violations += "$context expression syntax error: $err"
        }
        val unknownIds = FormulaParser.extractColumnIdRefs(expression) - knownIds
        if (unknownIds.isNotEmpty()) {
            violations += "$context expression references unknown column ids: ${unknownIds.joinToString { "{$it}" }}"
        }
        val unknownKeys = FormulaParser.extractColumnKeyRefs(expression) - knownKeys
        if (unknownKeys.isNotEmpty()) {
            violations += "$context expression references unknown column keys: ${unknownKeys.joinToString()}"
        }
    }

    companion object {
        internal val FINAL_CONTROL_TYPES: Set<ControlType> =
            setOf(ControlType.EXAM, ControlType.PASS, ControlType.SCORE)

        internal val FINAL_CONTROL_GRADING: Map<ControlType, GradingMethod> =
            mapOf(
                ControlType.EXAM to GradingMethod.FIVE_POINT,
                ControlType.SCORE to GradingMethod.FIVE_POINT,
                ControlType.PASS to GradingMethod.PASS_FAIL,
            )

        private val allowedFormulaTargetKinds: Set<ColumnKind> =
            setOf(ColumnKind.CONTROL, ColumnKind.EXTRA_FIELD)

        internal val INDICATOR_MATRIX: Map<IndicatorType, IndicatorPreset> =
            mapOf(
                IndicatorType.TOTAL_SCORE to
                    IndicatorPreset(
                        allowedAggregations = setOf(AggregationType.SUM, AggregationType.WEIGHTED_AVERAGE),
                        allowedSourceKinds = setOf(ColumnKind.CONTROL),
                        requiresNumericSources = true,
                    ),
                IndicatorType.AVERAGE_SCORE to
                    IndicatorPreset(
                        allowedAggregations = setOf(AggregationType.AVERAGE, AggregationType.WEIGHTED_AVERAGE),
                        allowedSourceKinds = setOf(ColumnKind.CONTROL),
                        requiresNumericSources = true,
                    ),
                IndicatorType.ADMISSION to
                    IndicatorPreset(
                        allowedAggregations =
                            setOf(
                                AggregationType.ALL_REQUIRED_PASSED,
                                AggregationType.MIN_COUNT,
                                AggregationType.MIN_TOTAL_SCORE,
                                AggregationType.MIN_ATTENDANCE,
                            ),
                        allowedSourceKinds = setOf(ColumnKind.CONTROL, ColumnKind.LESSON, ColumnKind.INDICATOR),
                    ),
                IndicatorType.SEMESTER_GRADE to
                    IndicatorPreset(
                        allowedAggregations = setOf(AggregationType.SCALE_MAPPING, AggregationType.CUSTOM),
                        allowedSourceKinds = setOf(ColumnKind.CONTROL, ColumnKind.INDICATOR),
                        requiresNumericSources = true,
                    ),
                IndicatorType.ATTENDANCE_RATE to
                    IndicatorPreset(
                        allowedAggregations = setOf(AggregationType.PERCENTAGE),
                        allowedSourceKinds = setOf(ColumnKind.LESSON),
                    ),
                IndicatorType.CUSTOM to
                    IndicatorPreset(
                        allowedAggregations = setOf(AggregationType.CUSTOM),
                        allowedSourceKinds = ColumnKind.values().toSet(),
                    ),
            )
    }
}

internal data class IndicatorPreset(
    val allowedAggregations: Set<AggregationType>,
    val allowedSourceKinds: Set<ColumnKind>,
    val requiresNumericSources: Boolean = false,
)

data class ValidationReport(
    val violations: List<String>,
) {
    val valid: Boolean get() = violations.isEmpty()
}
