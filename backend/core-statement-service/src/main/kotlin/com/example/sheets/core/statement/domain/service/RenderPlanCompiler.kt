package com.example.sheets.core.statement.domain.service

import com.example.sheets.core.export.contract.ApplyScope
import com.example.sheets.core.export.contract.AttemptAggregation
import com.example.sheets.core.export.contract.CellValueSource
import com.example.sheets.core.export.contract.ColumnKind
import com.example.sheets.core.export.contract.ConditionType
import com.example.sheets.core.export.contract.DataType
import com.example.sheets.core.export.contract.FormatScope
import com.example.sheets.core.export.contract.GradingMethod
import com.example.sheets.core.export.contract.HorizontalAlign
import com.example.sheets.core.export.contract.InputType
import com.example.sheets.core.export.contract.RenderAttemptLogSpec
import com.example.sheets.core.export.contract.RenderCell
import com.example.sheets.core.export.contract.RenderColumn
import com.example.sheets.core.export.contract.RenderColumnGroup
import com.example.sheets.core.export.contract.RenderConditionalFormatting
import com.example.sheets.core.export.contract.RenderFormatting
import com.example.sheets.core.export.contract.RenderFormula
import com.example.sheets.core.export.contract.RenderPlan
import com.example.sheets.core.export.contract.RenderRow
import com.example.sheets.core.export.contract.RenderSheet
import com.example.sheets.core.export.contract.RenderValidation
import com.example.sheets.core.export.contract.RowKind
import com.example.sheets.core.export.contract.VerticalAlign
import com.example.sheets.core.statement.domain.model.StatementCell
import com.example.sheets.core.statement.domain.model.StatementColumnBinding
import com.example.sheets.core.statement.domain.model.StatementInstance
import com.example.sheets.core.statement.domain.model.StatementRow
import com.example.sheets.core.statement.domain.model.StatementSheetInstance
import com.example.sheets.core.template.domain.model.StatementTemplateVersion
import com.example.sheets.core.template.domain.model.TemplateColumn
import com.example.sheets.core.template.domain.model.TemplateColumnGroup
import com.example.sheets.core.template.domain.model.TemplateConditionalFormattingRule
import com.example.sheets.core.template.domain.model.TemplateFormattingRule
import com.example.sheets.core.template.domain.model.TemplateFormula
import com.example.sheets.core.template.domain.model.TemplateSheet
import com.example.sheets.core.template.domain.model.TemplateValidationRule
import java.time.Instant
import com.example.sheets.core.common.ApplyScope as DomainApplyScope
import com.example.sheets.core.common.CellValueSource as DomainCellValueSource
import com.example.sheets.core.common.ColumnKind as DomainColumnKind
import com.example.sheets.core.common.ConditionType as DomainConditionType
import com.example.sheets.core.common.DataType as DomainDataType
import com.example.sheets.core.common.FormatScope as DomainFormatScope
import com.example.sheets.core.common.GradingMethod as DomainGradingMethod
import com.example.sheets.core.common.HorizontalAlignment as DomainHorizontalAlignment
import com.example.sheets.core.common.InputType as DomainInputType
import com.example.sheets.core.common.RowKind as DomainRowKind
import com.example.sheets.core.common.VerticalAlignment as DomainVerticalAlignment

class RenderPlanCompiler {
    data class CompileInput(
        val statement: StatementInstance,
        val templateVersion: StatementTemplateVersion,
        val documentTitle: String,
        val author: String?,
        val groupTitles: Map<Long, String> = emptyMap(),
    )

    fun compile(input: CompileInput): RenderPlan {
        val statement = input.statement
        val templateVersion = input.templateVersion
        val templateSheetsById = templateVersion.sheets.associateBy { it.id!! }
        val templateColumnsByIdGlobal =
            templateVersion.sheets
                .flatMap { it.columns }
                .associateBy { it.id!! }
        val formulasByTarget = templateVersion.formulas.groupBy { it.targetColumnId }

        val renderSheets =
            statement.sheets.map { sheetInstance ->
                val templateSheet =
                    templateSheetsById[sheetInstance.templateSheetId]
                        ?: error("Template sheet id=${sheetInstance.templateSheetId} not found in version")
                compileSheet(sheetInstance, templateSheet, templateColumnsByIdGlobal, formulasByTarget, input.groupTitles)
            }

        return RenderPlan(
            statementInstanceId = requireNotNull(statement.id) { "StatementInstance must be persisted" },
            templateVersionId = statement.templateVersionId,
            disciplineOfferingId = statement.disciplineOfferingId,
            documentTitle = input.documentTitle,
            author = input.author,
            compiledAt = Instant.now(),
            sheets = renderSheets,
        )
    }

    private fun compileSheet(
        sheetInstance: StatementSheetInstance,
        templateSheet: TemplateSheet,
        templateColumnsByIdGlobal: Map<Long, TemplateColumn>,
        formulasByTarget: Map<Long, List<TemplateFormula>>,
        groupTitles: Map<Long, String> = emptyMap(),
    ): RenderSheet {
        val templateColumnIdToBinding: Map<Long, StatementColumnBinding> =
            sheetInstance.columnBindings.associateBy { it.templateColumnId }

        val renderColumns =
            sheetInstance.columnBindings
                .sortedBy { it.columnOrder }
                .map { binding ->
                    val tcol =
                        templateColumnsByIdGlobal[binding.templateColumnId]
                            ?: error("Template column id=${binding.templateColumnId} not found")
                    toRenderColumn(binding, tcol)
                }

        val renderGroups =
            templateSheet.columnGroups.map { group ->
                toRenderGroup(group, templateColumnIdToBinding, templateColumnsByIdGlobal)
            }

        val renderRows =
            sheetInstance.rows
                .sortedBy { it.rowOrder }
                .map { toRenderRow(it, groupTitles) }

        val renderCells =
            sheetInstance.rows.flatMap { row ->
                row.cells.mapNotNull { cell -> toRenderCell(row, cell) }
            }

        val validations =
            sheetInstance.columnBindings.mapNotNull { binding ->
                val tcol = templateColumnsByIdGlobal[binding.templateColumnId] ?: return@mapNotNull null
                tcol.validationRule?.let { rule -> toRenderValidation(binding, rule) }
            }

        val formatting =
            sheetInstance.columnBindings.flatMap { binding ->
                val tcol =
                    templateColumnsByIdGlobal[binding.templateColumnId]
                        ?: return@flatMap emptyList<RenderFormatting>()
                tcol.formattingRules.map { rule -> toRenderFormatting(binding, rule) }
            }

        val conditionalFormatting =
            sheetInstance.columnBindings.flatMap { binding ->
                val tcol =
                    templateColumnsByIdGlobal[binding.templateColumnId]
                        ?: return@flatMap emptyList<RenderConditionalFormatting>()
                tcol.conditionalFormattingRules
                    .sortedBy { it.priority }
                    .map { rule -> toRenderConditionalFormatting(binding, rule) }
            }

        val formulas =
            sheetInstance.columnBindings.flatMap { binding ->
                val formulas = formulasByTarget[binding.templateColumnId].orEmpty()
                formulas.map { formula ->
                    toRenderFormula(binding, formula, templateColumnIdToBinding)
                }
            }

        return RenderSheet(
            sheetInstanceId = sheetInstance.id!!,
            title = sheetInstance.title,
            orderNum = sheetInstance.orderNum,
            columns = renderColumns,
            groups = renderGroups,
            rows = renderRows,
            cells = renderCells,
            validations = validations,
            formatting = formatting,
            conditionalFormatting = conditionalFormatting,
            formulas = formulas,
        )
    }

    private fun toRenderColumn(
        binding: StatementColumnBinding,
        tcol: TemplateColumn,
    ): RenderColumn {
        val config = tcol.config.orEmpty()
        val attemptLog = parseAttemptLogSpec(config)
        val editable =
            when (binding.columnKind) {
                com.example.sheets.core.common.ColumnKind.INDICATOR,
                com.example.sheets.core.common.ColumnKind.SYSTEM,
                -> false

                else -> binding.editable
            }
        return RenderColumn(
            bindingId = binding.id!!,
            bindingKey = binding.bindingKey,
            templateColumnId = tcol.id!!,
            columnKind = mapColumnKind(binding.columnKind),
            title = binding.titleSnapshot,
            orderNum = binding.columnOrder,
            width = tcol.width,
            editable = editable,
            dataType = tcol.dataType?.let(::mapDataType),
            gradingMethod = tcol.gradingMethod?.let(::mapGradingMethod),
            config = config,
            attemptLog = attemptLog,
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseAttemptLogSpec(config: Map<String, Any?>): RenderAttemptLogSpec? {
        val al = config["attemptLog"] as? Map<String, Any?> ?: return null
        val enabled = al["enabled"] as? Boolean ?: return null
        if (!enabled) return null

        val maxAttempts =
            when (val v = al["maxAttempts"]) {
                is Number -> v.toInt()
                is String -> v.toIntOrNull() ?: 10
                else -> 10
            }.coerceIn(1, 20)

        val aggregation =
            runCatching {
                AttemptAggregation.valueOf(al["aggregation"]?.toString() ?: "LAST_FILLED")
            }.getOrDefault(AttemptAggregation.LAST_FILLED)

        val slotLabelTemplate =
            al["slotLabelTemplate"]
                ?.toString()
                ?.takeIf { it.isNotBlank() } ?: "Итерация {n}"

        return RenderAttemptLogSpec(
            enabled = true,
            maxAttempts = maxAttempts,
            aggregation = aggregation,
            slotLabelTemplate = slotLabelTemplate,
        )
    }

    private fun toRenderGroup(
        group: TemplateColumnGroup,
        bindingByTemplateColumnId: Map<Long, StatementColumnBinding>,
        templateColumnsById: Map<Long, TemplateColumn>,
    ): RenderColumnGroup {
        val memberBindingIds =
            group.groupColumns.mapNotNull { groupColumn ->
                val templateColumn = templateColumnsById[groupColumn.columnId] ?: return@mapNotNull null
                if (templateColumn.columnKind == DomainColumnKind.SYSTEM) return@mapNotNull null
                bindingByTemplateColumnId[groupColumn.columnId]?.id
            }
        val primaryBindingId =
            group.primaryColumnId
                ?.takeIf { templateColumnsById[it]?.columnKind != DomainColumnKind.SYSTEM }
                ?.let { bindingByTemplateColumnId[it]?.id }
        return RenderColumnGroup(
            groupId = group.id!!,
            parentGroupId = group.parent?.id,
            title = group.title,
            orderNum = group.orderNum,
            collapsedByDefault = group.collapsedByDefault,
            primaryColumnBindingId = primaryBindingId,
            columnBindingIds = memberBindingIds,
        )
    }

    private fun toRenderRow(
        row: StatementRow,
        groupTitles: Map<Long, String> = emptyMap(),
    ): RenderRow =
        RenderRow(
            rowId = row.id!!,
            rowKind = mapRowKind(row.rowKind),
            rowOrder = row.rowOrder,
            displayLabel = row.displayLabel,
            studentId = row.studentId,
            groupId = row.groupId,
            groupTitle = row.groupId?.let { groupTitles[it] },
            metadata =
                buildMap {
                    put("rowId", row.id.toString())
                    row.studentId?.let { put("studentId", it.toString()) }
                },
        )

    private fun toRenderCell(
        row: StatementRow,
        cell: StatementCell,
    ): RenderCell? {
        val binding = cell.columnBinding ?: return null
        return RenderCell(
            rowId = row.id!!,
            columnBindingId = binding.id!!,
            valueSource = mapCellSource(cell.valueSource),
            valueText = cell.valueText,
            valueNumber = cell.valueNumber,
            valueBoolean = cell.valueBoolean,
            valueDate = cell.valueDate,
            valueDatetime = cell.valueDatetime,
            valueJson = cell.valueJson,
            displayValue = cell.computedDisplay,
        )
    }

    private fun toRenderValidation(
        binding: StatementColumnBinding,
        rule: TemplateValidationRule,
    ): RenderValidation =
        RenderValidation(
            columnBindingId = binding.id!!,
            inputType = mapInputType(rule.inputType),
            editable = rule.editable,
            required = rule.required,
            minValue = rule.minValue,
            maxValue = rule.maxValue,
            defaultValue = rule.defaultValue,
            errorMessage = rule.errorMessage,
            options = rule.options ?: emptyList(),
        )

    private fun toRenderFormatting(
        binding: StatementColumnBinding,
        rule: TemplateFormattingRule,
    ): RenderFormatting =
        RenderFormatting(
            columnBindingId = binding.id!!,
            scope = mapFormatScope(rule.scope),
            dateFormat = rule.dateFormat,
            fontFamily = rule.fontFamily,
            fontSize = rule.fontSize,
            textColor = rule.textColor,
            backgroundColor = rule.backgroundColor,
            bold = rule.bold,
            italic = rule.italic,
            horizontalAlign = rule.horizontalAlign?.let(::mapHorizontalAlign),
            verticalAlign = rule.verticalAlign?.let(::mapVerticalAlign),
            wrapText = rule.wrapText,
        )

    private fun toRenderConditionalFormatting(
        binding: StatementColumnBinding,
        rule: TemplateConditionalFormattingRule,
    ): RenderConditionalFormatting =
        RenderConditionalFormatting(
            columnBindingId = binding.id!!,
            applyTo = mapApplyScope(rule.applyTo),
            conditionType = mapConditionType(rule.conditionType),
            conditionValue = rule.conditionValue,
            textColor = rule.textColor,
            backgroundColor = rule.backgroundColor,
            bold = rule.bold,
            italic = rule.italic,
            strikethrough = rule.strikethrough,
            priority = rule.priority,
        )

    private fun toRenderFormula(
        binding: StatementColumnBinding,
        formula: TemplateFormula,
        bindingByTemplateColumnId: Map<Long, StatementColumnBinding>,
    ): RenderFormula {
        val depIds =
            formula.dependencies.mapNotNull {
                bindingByTemplateColumnId[it.dependsOnColumnId]?.id
            }
        return RenderFormula(
            formulaId = formula.id!!,
            title = formula.title,
            targetColumnBindingId = binding.id!!,
            expression = formula.expression,
            dependencyColumnBindingIds = depIds,
        )
    }

    private fun mapColumnKind(v: DomainColumnKind): ColumnKind =
        when (v) {
            DomainColumnKind.CONTROL -> ColumnKind.CONTROL
            DomainColumnKind.LESSON -> ColumnKind.LESSON
            DomainColumnKind.INDICATOR -> ColumnKind.INDICATOR
            DomainColumnKind.EXTRA_FIELD -> ColumnKind.EXTRA_FIELD
            DomainColumnKind.SYSTEM -> ColumnKind.SYSTEM
        }

    private fun mapRowKind(v: DomainRowKind): RowKind =
        when (v) {
            DomainRowKind.STUDENT -> RowKind.STUDENT
            DomainRowKind.SUMMARY -> RowKind.SUMMARY
            DomainRowKind.TECHNICAL -> RowKind.TECHNICAL
        }

    private fun mapDataType(v: DomainDataType): DataType = DataType.valueOf(v.name)

    private fun mapGradingMethod(v: DomainGradingMethod): GradingMethod = GradingMethod.valueOf(v.name)

    private fun mapInputType(v: DomainInputType): InputType = InputType.valueOf(v.name)

    private fun mapFormatScope(v: DomainFormatScope): FormatScope = FormatScope.valueOf(v.name)

    private fun mapHorizontalAlign(v: DomainHorizontalAlignment): HorizontalAlign = HorizontalAlign.valueOf(v.name)

    private fun mapVerticalAlign(v: DomainVerticalAlignment): VerticalAlign = VerticalAlign.valueOf(v.name)

    private fun mapApplyScope(v: DomainApplyScope): ApplyScope = ApplyScope.valueOf(v.name)

    private fun mapConditionType(v: DomainConditionType): ConditionType = ConditionType.valueOf(v.name)

    private fun mapCellSource(v: DomainCellValueSource): CellValueSource = CellValueSource.valueOf(v.name)
}
