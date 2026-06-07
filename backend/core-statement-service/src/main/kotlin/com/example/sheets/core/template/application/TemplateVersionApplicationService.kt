package com.example.sheets.core.template.application

import com.example.sheets.core.common.ApplyScope
import com.example.sheets.core.common.ColumnKind
import com.example.sheets.core.common.ConditionType
import com.example.sheets.core.common.ControlType
import com.example.sheets.core.common.DataType
import com.example.sheets.core.common.FormatScope
import com.example.sheets.core.common.FormulaScope
import com.example.sheets.core.common.GradingMethod
import com.example.sheets.core.common.HorizontalAlignment
import com.example.sheets.core.common.InputType
import com.example.sheets.core.common.TemplateVersionStatus
import com.example.sheets.core.common.VerticalAlignment
import com.example.sheets.core.common.exception.ConflictException
import com.example.sheets.core.common.exception.NotFoundException
import com.example.sheets.core.common.exception.TemplateInvalidException
import com.example.sheets.core.common.exception.TemplateNotPublishedException
import com.example.sheets.core.export.contract.EnumOption
import com.example.sheets.core.statement.domain.repository.StatementInstanceRepository
import com.example.sheets.core.template.domain.model.StatementTemplateVersion
import com.example.sheets.core.template.domain.model.TemplateColumn
import com.example.sheets.core.template.domain.model.TemplateColumnGroup
import com.example.sheets.core.template.domain.model.TemplateConditionalFormattingRule
import com.example.sheets.core.template.domain.model.TemplateFormattingRule
import com.example.sheets.core.template.domain.model.TemplateFormula
import com.example.sheets.core.template.domain.model.TemplateSheet
import com.example.sheets.core.template.domain.model.TemplateValidationRule
import com.example.sheets.core.template.domain.repository.StatementTemplateRepository
import com.example.sheets.core.template.domain.repository.StatementTemplateVersionRepository
import com.example.sheets.core.template.domain.service.TemplateValidator
import com.example.sheets.core.template.interfaces.rest.dto.ColumnGroupResponse
import com.example.sheets.core.template.interfaces.rest.dto.ColumnResponse
import com.example.sheets.core.template.interfaces.rest.dto.ConditionalFormattingRuleResponse
import com.example.sheets.core.template.interfaces.rest.dto.FormattingRuleResponse
import com.example.sheets.core.template.interfaces.rest.dto.FormulaResponse
import com.example.sheets.core.template.interfaces.rest.dto.SheetResponse
import com.example.sheets.core.template.interfaces.rest.dto.TemplateVersionDetailedResponse
import com.example.sheets.core.template.interfaces.rest.dto.TemplateVersionResponse
import com.example.sheets.core.template.interfaces.rest.dto.ValidationReportResponse
import com.example.sheets.core.template.interfaces.rest.dto.ValidationRuleResponse
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional
class TemplateVersionApplicationService(
    private val templates: StatementTemplateRepository,
    private val versions: StatementTemplateVersionRepository,
    private val statements: StatementInstanceRepository,
) {
    private val log = LoggerFactory.getLogger(TemplateVersionApplicationService::class.java)
    private val validator = TemplateValidator()

    fun createDraftVersion(
        templateId: Long,
        command: CreateVersionCommand,
    ): TemplateVersionResponse {
        val template =
            templates.findByIdOrNull(templateId)
                ?: throw NotFoundException("Template id=$templateId not found")
        if (template.isSystem) {
            throw ConflictException(
                "Системный шаблон '${template.title}' нельзя редактировать. Создайте копию через «Скопировать как мой».",
            )
        }
        val nextNumber = (versions.findLatestVersionNumber(templateId) ?: 0) + 1
        val draft =
            StatementTemplateVersion.createDraft(
                templateId = templateId,
                versionNumber = nextNumber,
                createdBy = command.createdBy,
                changeComment = command.changeComment,
            )
        val saved = versions.save(draft)
        return TemplateVersionResponse.from(saved)
    }

    fun createDraftFrom(
        templateId: Long,
        sourceVersionId: Long,
        command: CreateVersionCommand,
    ): TemplateVersionResponse {
        val template =
            templates.findByIdOrNull(templateId)
                ?: throw NotFoundException("Template id=$templateId not found")
        if (template.isSystem) {
            throw ConflictException(
                "Системный шаблон '${template.title}' нельзя редактировать. Создайте копию через «Скопировать как мой».",
            )
        }
        val source = loadRequired(sourceVersionId)
        val nextNumber = (versions.findLatestVersionNumber(templateId) ?: 0) + 1

        val draft =
            StatementTemplateVersion.createDraft(
                templateId = templateId,
                versionNumber = nextNumber,
                createdBy = command.createdBy,
                changeComment = command.changeComment,
                parentVersionId = source.id,
            )

        source.sheets.forEach { srcSheet ->
            val newSheet =
                TemplateSheet.create(
                    title = srcSheet.title,
                    orderNum = srcSheet.orderNum,
                    settingsJson = srcSheet.settingsJson,
                )
            draft.addSheet(newSheet)
            srcSheet.columns.forEach { srcCol ->
                val newCol =
                    TemplateColumn.create(
                        columnKey = srcCol.columnKey,
                        columnKind = srcCol.columnKind,
                        title = srcCol.title,
                        orderNum = srcCol.orderNum,
                        width = srcCol.width,
                        editable = srcCol.editable,
                        dataType = srcCol.dataType,
                        gradingMethod = srcCol.gradingMethod,
                        sourceRef = srcCol.sourceRef,
                        config = srcCol.config?.toMutableMap(),
                    )
                newSheet.addColumn(newCol)
            }
        }

        val saved = versions.save(draft)

        val columnIdMap = mutableMapOf<Long, Long>()
        source.sheets.forEach { srcSheet ->
            val newSheet =
                saved.sheets.find {
                    it.title == srcSheet.title && it.orderNum == srcSheet.orderNum
                } ?: return@forEach
            srcSheet.columns.forEach { srcCol ->
                val newCol = newSheet.findColumnByKey(srcCol.columnKey)
                if (srcCol.id != null && newCol?.id != null) {
                    columnIdMap[srcCol.id!!] = newCol.id!!
                }
            }
        }

        source.sheets.forEach { srcSheet ->
            val newSheet =
                saved.sheets.find {
                    it.title == srcSheet.title && it.orderNum == srcSheet.orderNum
                } ?: return@forEach

            srcSheet.columns.forEach { srcCol ->
                val newCol =
                    columnIdMap[srcCol.id]?.let { newId ->
                        newSheet.findColumn(newId)
                    } ?: return@forEach

                srcCol.validationRule?.let { rule ->
                    newCol.replaceValidationRule(
                        TemplateValidationRule.create(
                            inputType = rule.inputType,
                            editable = rule.editable,
                            required = rule.required,
                            minValue = rule.minValue,
                            maxValue = rule.maxValue,
                            defaultValue = rule.defaultValue,
                            errorMessage = rule.errorMessage,
                            options = rule.options,
                        ),
                    )
                }

                srcCol.formattingRules.forEach { rule ->
                    newCol.addFormattingRule(
                        TemplateFormattingRule.create(
                            scope = rule.scope,
                            dateFormat = rule.dateFormat,
                            fontFamily = rule.fontFamily,
                            fontSize = rule.fontSize,
                            textColor = rule.textColor,
                            backgroundColor = rule.backgroundColor,
                            bold = rule.bold,
                            italic = rule.italic,
                            horizontalAlign = rule.horizontalAlign,
                            verticalAlign = rule.verticalAlign,
                            wrapText = rule.wrapText,
                        ),
                    )
                }

                srcCol.conditionalFormattingRules.forEach { rule ->
                    newCol.addConditionalFormattingRule(
                        TemplateConditionalFormattingRule.create(
                            applyTo = rule.applyTo,
                            conditionType = rule.conditionType,
                            conditionValue = rule.conditionValue,
                            textColor = rule.textColor,
                            backgroundColor = rule.backgroundColor,
                            bold = rule.bold,
                            italic = rule.italic,
                            strikethrough = rule.strikethrough,
                            priority = rule.priority,
                        ),
                    )
                }
            }

            srcSheet.columnGroups.forEach { srcGroup ->
                val newPrimaryColId = srcGroup.primaryColumnId?.let { columnIdMap[it] }
                val newGroup =
                    TemplateColumnGroup.create(
                        title = srcGroup.title,
                        orderNum = srcGroup.orderNum,
                        collapsedByDefault = srcGroup.collapsedByDefault,
                        primaryColumnId = newPrimaryColId,
                    )
                newSheet.addColumnGroup(newGroup)
            }
        }

        val flushed = versions.saveAndFlush(saved)

        source.sheets.forEach { srcSheet ->
            val flushedSheet =
                flushed.sheets.find {
                    it.title == srcSheet.title && it.orderNum == srcSheet.orderNum
                } ?: return@forEach
            srcSheet.columnGroups.forEach { srcGroup ->
                val flushedGroup =
                    flushedSheet.columnGroups.find {
                        it.title == srcGroup.title && it.orderNum == srcGroup.orderNum
                    } ?: return@forEach
                srcGroup.groupColumns.forEach { gc ->
                    val newColId = columnIdMap[gc.columnId] ?: return@forEach
                    val newCol = flushedSheet.findColumn(newColId) ?: return@forEach
                    flushedGroup.addColumn(newCol, gc.orderNum)
                }
            }
        }

        source.formulas.forEach { srcFormula ->
            val newTargetColId = columnIdMap[srcFormula.targetColumnId] ?: return@forEach
            val newDepIds = srcFormula.dependencies.mapNotNull { columnIdMap[it.dependsOnColumnId] }
            flushed.addFormula(
                TemplateFormula.create(
                    targetColumnId = newTargetColId,
                    title = srcFormula.title,
                    expression = remapExpression(srcFormula.expression, columnIdMap),
                    scope = srcFormula.scope,
                    dependencies = newDepIds,
                ),
            )
        }

        flushed.sheets.forEach { newSheet ->
            newSheet.columns.forEach { newCol ->
                if (newCol.columnKind != ColumnKind.INDICATOR) return@forEach
                val cfg = newCol.config ?: return@forEach
                val patched = cfg.toMutableMap()

                @Suppress("UNCHECKED_CAST")
                (cfg["sourceColumnIds"] as? List<Number>)?.let { oldIds ->
                    patched["sourceColumnIds"] =
                        oldIds.mapNotNull { raw ->
                            val oldId = raw.toLong()
                            columnIdMap[oldId] ?: run {
                                log.warn("createDraftFrom: sourceColumnId $oldId не найден в columnIdMap для column ${newCol.id}")
                                null
                            }
                        }
                }

                (cfg["sourceIndicatorId"] as? Number)?.let { raw ->
                    val oldId = raw.toLong()
                    patched["sourceIndicatorId"] = columnIdMap[oldId]
                }

                @Suppress("UNCHECKED_CAST")
                (cfg["dependencyColumnIds"] as? List<Number>)?.let { oldIds ->
                    patched["dependencyColumnIds"] =
                        oldIds.mapNotNull { raw ->
                            columnIdMap[raw.toLong()]
                        }
                }

                (cfg["expression"] as? String)?.let { expr ->
                    if (expr.contains('{')) {
                        patched["expression"] = remapExpression(expr, columnIdMap)
                    }
                }

                newCol.updateConfig(patched)
            }
        }

        val finalSaved = versions.save(flushed)
        return TemplateVersionResponse.from(finalSaved)
    }

    @Transactional(readOnly = true)
    fun listByTemplate(templateId: Long): List<TemplateVersionResponse> =
        versions
            .findByTemplateIdOrderByVersionNumberDesc(templateId)
            .map(TemplateVersionResponse::from)

    @Transactional(readOnly = true)
    fun listAll(): List<TemplateVersionResponse> = versions.findAll().map(TemplateVersionResponse::from)

    @Transactional(readOnly = true)
    fun findDetailedById(versionId: Long): TemplateVersionDetailedResponse = TemplateVersionDetailedResponse.from(loadRequired(versionId))

    @Transactional(readOnly = true)
    fun validateVersion(versionId: Long): ValidationReportResponse {
        val version = loadRequired(versionId)
        val report = validator.validate(version)
        return ValidationReportResponse(
            valid = report.valid,
            violations = report.violations,
        )
    }

    fun publishVersion(versionId: Long): TemplateVersionResponse {
        val version = loadRequired(versionId)

        version.sheets.flatMap { it.columns }.forEach { col ->
            if (col.columnKind == ColumnKind.CONTROL) {
                val ct =
                    col.config
                        ?.get("controlType")
                        ?.toString()
                        ?.let { runCatching { ControlType.valueOf(it) }.getOrNull() }
                val required = TemplateValidator.FINAL_CONTROL_GRADING[ct]
                if (required != null && col.gradingMethod != required) {
                    col.changeGradingMethod(required)
                }
            }
        }

        val report = validator.validate(version)
        if (!report.valid) {
            throw TemplateInvalidException("Template version cannot be published", report.violations)
        }
        version.publish()
        val saved = versions.save(version)

        val template =
            templates.findByIdOrNull(version.templateId)
                ?: throw NotFoundException("Template id=${version.templateId} not found")
        template.markPublished(saved.id!!)
        templates.save(template)

        return TemplateVersionResponse.from(saved)
    }

    fun archiveVersion(versionId: Long): TemplateVersionResponse {
        val version = loadRequired(versionId)
        version.archive()
        val saved = versions.save(version)
        return TemplateVersionResponse.from(saved)
    }

    fun updateChangeComment(
        versionId: Long,
        comment: String?,
    ): TemplateVersionResponse {
        val version = loadRequired(versionId)
        version.updateChangeComment(comment)
        val saved = versions.save(version)
        return TemplateVersionResponse.from(saved)
    }

    fun updatePublishedContent(
        versionId: Long,
        command: PublishedContentPatchCommand,
    ): TemplateVersionDetailedResponse {
        val version = loadRequired(versionId)
        version.requirePublishedContentEditable()
        val template =
            templates.findByIdOrNull(version.templateId)
                ?: throw NotFoundException("Template id=${version.templateId} not found")
        if (template.isSystem) {
            throw ConflictException(
                "Системный шаблон '${template.title}' нельзя редактировать. Создайте копию через «Скопировать как мой».",
            )
        }

        command.sheets.forEach { patch ->
            val sheet =
                version.findSheet(patch.sheetId)
                    ?: throw NotFoundException("Sheet id=${patch.sheetId} not found in version id=$versionId")
            patch.title?.let { sheet.rename(it) }
        }

        command.columns.forEach { patch ->
            val column = resolveColumn(version, patch.sheetId, patch.columnId)
            patch.title?.let { column.rename(it) }
            if (patch.width != null || patch.setWidth) column.updateWidth(patch.width)
            if (patch.gradingMethod != null || patch.setGradingMethod) column.changeGradingMethod(patch.gradingMethod)
            if (patch.dataType != null || patch.setDataType) column.changeDataType(patch.dataType)
            if (patch.config != null || patch.setConfig) column.updateConfig(patch.config)
        }

        command.validations.forEach { patch ->
            val column = resolveColumn(version, patch.sheetId, patch.columnId)
            val rule =
                TemplateValidationRule.create(
                    inputType = patch.rule.inputType,
                    editable = patch.rule.editable,
                    required = patch.rule.required,
                    minValue = patch.rule.minValue,
                    maxValue = patch.rule.maxValue,
                    defaultValue = patch.rule.defaultValue,
                    errorMessage = patch.rule.errorMessage,
                    options = patch.rule.options,
                )
            column.replaceValidationRule(rule)
        }

        command.formulas.forEach { patch ->
            val formula =
                version.formulas.find { it.id == patch.formulaId }
                    ?: throw NotFoundException("Formula id=${patch.formulaId} not found in version id=$versionId")
            if (patch.setTitle || patch.title != null) formula.rename(patch.title)
            patch.expression?.let { formula.updateExpression(it) }
            patch.dependencyColumnIds?.let { formula.declareDependencies(it) }
        }

        val report = validator.validate(version)
        if (!report.valid) {
            throw TemplateInvalidException("Published template content patch is invalid", report.violations)
        }

        val saved = versions.save(version)
        synchronizeStatementSnapshots(saved)
        return TemplateVersionDetailedResponse.from(saved)
    }

    @Transactional(readOnly = true)
    fun findById(versionId: Long): StatementTemplateVersion = loadRequired(versionId)

    @Transactional(readOnly = true)
    fun loadPublishedOrThrow(versionId: Long): StatementTemplateVersion {
        val version = loadRequired(versionId)
        if (version.status != TemplateVersionStatus.PUBLISHED) {
            throw TemplateNotPublishedException("Template version id=$versionId is not published (status=${version.status})")
        }
        return version
    }

    fun addSheet(
        versionId: Long,
        command: AddSheetCommand,
    ): SheetResponse {
        val version = loadRequired(versionId)
        val sheet =
            TemplateSheet.create(
                title = command.title,
                orderNum = command.orderNum,
                settingsJson = command.settingsJson,
            )
        version.addSheet(sheet)
        val saved = versions.save(version)
        val savedSheet = saved.sheets.maxByOrNull { it.id ?: 0L } ?: sheet
        return SheetResponse.from(savedSheet)
    }

    fun updateSheet(
        versionId: Long,
        sheetId: Long,
        command: UpdateSheetCommand,
    ): SheetResponse {
        val version = loadRequired(versionId)
        version.requireDraft()
        val sheet =
            version.findSheet(sheetId)
                ?: throw NotFoundException("Sheet id=$sheetId not found in version id=$versionId")
        command.title?.let { sheet.rename(it) }
        command.orderNum?.let { sheet.reorder(it) }
        val saved = versions.save(version)
        val savedSheet = saved.findSheet(sheetId) ?: sheet
        return SheetResponse.from(savedSheet)
    }

    fun removeSheet(
        versionId: Long,
        sheetId: Long,
    ) {
        val version = loadRequired(versionId)
        val sheet =
            version.findSheet(sheetId)
                ?: throw NotFoundException("Sheet id=$sheetId not found in version id=$versionId")
        version.removeSheet(sheet)
        versions.save(version)
    }

    fun addColumn(
        versionId: Long,
        sheetId: Long,
        command: AddColumnCommand,
    ): ColumnResponse {
        val version = loadRequired(versionId)
        val sheet =
            version.findSheet(sheetId)
                ?: throw NotFoundException("Sheet id=$sheetId not found in version id=$versionId")
        val column =
            TemplateColumn.create(
                columnKey = command.columnKey,
                columnKind = command.columnKind,
                title = command.title,
                orderNum = command.orderNum,
                width = command.width,
                editable = command.editable,
                dataType = command.dataType,
                gradingMethod = command.gradingMethod,
                sourceRef = command.sourceRef,
                config = command.config,
            )
        sheet.addColumn(column)
        val saved = versions.save(version)
        val savedSheet = saved.findSheet(sheetId)
        val savedColumn = savedSheet?.columns?.maxByOrNull { it.id ?: 0L } ?: column
        return ColumnResponse.from(savedColumn)
    }

    fun updateColumn(
        versionId: Long,
        sheetId: Long,
        columnId: Long,
        command: UpdateColumnCommand,
    ): ColumnResponse {
        val version = loadRequired(versionId)
        version.requireDraft()
        val sheet =
            version.findSheet(sheetId)
                ?: throw NotFoundException("Sheet id=$sheetId not found in version id=$versionId")
        val column =
            sheet.findColumn(columnId)
                ?: throw NotFoundException("Column id=$columnId not found in sheet id=$sheetId")
        command.title?.let { column.rename(it) }
        command.orderNum?.let { column.reorder(it) }
        if (command.width != null || command.setWidth) column.updateWidth(command.width)
        command.editable?.let { column.changeEditable(it) }
        if (command.gradingMethod != null || command.setGradingMethod) column.changeGradingMethod(command.gradingMethod)
        if (command.dataType != null || command.setDataType) column.changeDataType(command.dataType)
        if (command.config != null || command.setConfig) column.updateConfig(command.config)
        val saved = versions.save(version)
        val savedColumn = saved.findSheet(sheetId)?.findColumn(columnId) ?: column
        return ColumnResponse.from(savedColumn)
    }

    fun removeColumn(
        versionId: Long,
        sheetId: Long,
        columnId: Long,
    ) {
        val version = loadRequired(versionId)
        val sheet =
            version.findSheet(sheetId)
                ?: throw NotFoundException("Sheet id=$sheetId not found in version id=$versionId")
        val column =
            sheet.findColumn(columnId)
                ?: throw NotFoundException("Column id=$columnId not found in sheet id=$sheetId")
        sheet.removeColumn(column)
        versions.save(version)
    }

    fun setValidationRule(
        versionId: Long,
        sheetId: Long,
        columnId: Long,
        command: SetValidationRuleCommand?,
    ): ValidationRuleResponse? {
        val version = loadRequired(versionId)
        version.requireDraft()
        val column = resolveColumn(version, sheetId, columnId)
        val rule =
            command?.let {
                TemplateValidationRule.create(
                    inputType = it.inputType,
                    editable = it.editable,
                    required = it.required,
                    minValue = it.minValue,
                    maxValue = it.maxValue,
                    defaultValue = it.defaultValue,
                    errorMessage = it.errorMessage,
                    options = it.options,
                )
            }
        column.replaceValidationRule(rule)
        val saved = versions.save(version)
        val savedRule = saved.findSheet(sheetId)?.findColumn(columnId)?.validationRule
        return rule?.let { (savedRule ?: rule).let(ValidationRuleResponse::from) }
    }

    fun addFormattingRule(
        versionId: Long,
        sheetId: Long,
        columnId: Long,
        command: AddFormattingRuleCommand,
    ): FormattingRuleResponse {
        val version = loadRequired(versionId)
        version.requireContentEditable()
        val column = resolveColumn(version, sheetId, columnId)
        val rule =
            TemplateFormattingRule.create(
                scope = command.scope,
                dateFormat = command.dateFormat,
                fontFamily = command.fontFamily,
                fontSize = command.fontSize,
                textColor = command.textColor,
                backgroundColor = command.backgroundColor,
                bold = command.bold,
                italic = command.italic,
                horizontalAlign = command.horizontalAlign,
                verticalAlign = command.verticalAlign,
                wrapText = command.wrapText,
            )
        column.addFormattingRule(rule)
        val saved = versions.save(version)
        val savedCol = saved.findSheet(sheetId)?.findColumn(columnId)
        val savedRule = savedCol?.formattingRules?.maxByOrNull { it.id ?: 0L } ?: rule
        return FormattingRuleResponse.from(savedRule)
    }

    fun addConditionalFormattingRule(
        versionId: Long,
        sheetId: Long,
        columnId: Long,
        command: AddConditionalFormattingRuleCommand,
    ): ConditionalFormattingRuleResponse {
        val version = loadRequired(versionId)
        version.requireContentEditable()
        val column = resolveColumn(version, sheetId, columnId)
        val rule =
            TemplateConditionalFormattingRule.create(
                applyTo = command.applyTo,
                conditionType = command.conditionType,
                conditionValue = command.conditionValue,
                textColor = command.textColor,
                backgroundColor = command.backgroundColor,
                bold = command.bold,
                italic = command.italic,
                strikethrough = command.strikethrough,
                priority = command.priority,
            )
        column.addConditionalFormattingRule(rule)
        val saved = versions.save(version)
        val savedCol = saved.findSheet(sheetId)?.findColumn(columnId)
        val savedRule = savedCol?.conditionalFormattingRules?.maxByOrNull { it.id ?: 0L } ?: rule
        return ConditionalFormattingRuleResponse.from(savedRule)
    }

    fun removeFormattingRule(
        versionId: Long,
        sheetId: Long,
        columnId: Long,
        ruleId: Long,
    ) {
        val version = loadRequired(versionId)
        version.requireContentEditable()
        val column = resolveColumn(version, sheetId, columnId)
        val rule =
            column.formattingRules.find { it.id == ruleId }
                ?: throw NotFoundException("FormattingRule id=$ruleId not found in column id=$columnId")
        column.removeFormattingRule(rule)
        versions.save(version)
    }

    fun removeConditionalFormattingRule(
        versionId: Long,
        sheetId: Long,
        columnId: Long,
        ruleId: Long,
    ) {
        val version = loadRequired(versionId)
        version.requireContentEditable()
        val column = resolveColumn(version, sheetId, columnId)
        val rule =
            column.conditionalFormattingRules.find { it.id == ruleId }
                ?: throw NotFoundException("ConditionalFormattingRule id=$ruleId not found in column id=$columnId")
        column.removeConditionalFormattingRule(rule)
        versions.save(version)
    }

    fun addColumnGroup(
        versionId: Long,
        sheetId: Long,
        command: AddColumnGroupCommand,
    ): ColumnGroupResponse {
        val version = loadRequired(versionId)
        val sheet =
            version.findSheet(sheetId)
                ?: throw NotFoundException("Sheet id=$sheetId not found in version id=$versionId")
        val group =
            TemplateColumnGroup.create(
                title = command.title,
                orderNum = command.orderNum,
                collapsedByDefault = command.collapsedByDefault,
                primaryColumnId = command.primaryColumnId,
            )
        if (command.parentGroupId != null) {
            val parent =
                sheet.findColumnGroup(command.parentGroupId)
                    ?: throw NotFoundException("Parent group id=${command.parentGroupId} not found")
            group.assignParent(parent)
        }
        sheet.addColumnGroup(group)
        val saved = versions.save(version)
        val savedSheet =
            saved.findSheet(sheetId)
                ?: return ColumnGroupResponse.from(group)
        val savedGroup = savedSheet.columnGroups.maxByOrNull { it.id ?: 0L } ?: group

        command.columnIds.forEachIndexed { index, columnId ->
            val col =
                savedSheet.findColumn(columnId)
                    ?: throw NotFoundException("Column id=$columnId not found when attaching to group")
            savedGroup.addColumn(col, index)
        }
        val finalSaved = versions.save(saved)
        val finalGroup =
            finalSaved
                .findSheet(sheetId)
                ?.columnGroups
                ?.find { it.id == savedGroup.id }
                ?: savedGroup
        return ColumnGroupResponse.from(finalGroup)
    }

    fun updateColumnGroup(
        versionId: Long,
        sheetId: Long,
        groupId: Long,
        command: UpdateColumnGroupCommand,
    ): ColumnGroupResponse {
        val version = loadRequired(versionId)
        version.requireDraft()
        val sheet =
            version.findSheet(sheetId)
                ?: throw NotFoundException("Sheet id=$sheetId not found in version id=$versionId")
        val group =
            sheet.findColumnGroup(groupId)
                ?: throw NotFoundException("Group id=$groupId not found in sheet id=$sheetId")

        command.title?.let { group.rename(it) }
        command.collapsedByDefault?.let { group.updateCollapse(it) }
        command.primaryColumnId.let { group.setPrimaryColumn(it) }

        if (command.columnIds != null) {
            group.groupColumns
                .map { it.columnId }
                .toList()
                .forEach { group.removeColumn(it) }
            command.columnIds.forEachIndexed { index, colId ->
                val col =
                    sheet.findColumn(colId)
                        ?: throw NotFoundException("Column id=$colId not found in sheet id=$sheetId")
                group.addColumn(col, index)
            }
        }

        val saved = versions.save(version)
        val savedGroup = saved.findSheet(sheetId)?.findColumnGroup(groupId) ?: group
        return ColumnGroupResponse.from(savedGroup)
    }

    fun deleteColumnGroup(
        versionId: Long,
        sheetId: Long,
        groupId: Long,
    ) {
        val version = loadRequired(versionId)
        version.requireDraft()
        val sheet =
            version.findSheet(sheetId)
                ?: throw NotFoundException("Sheet id=$sheetId not found in version id=$versionId")
        val group =
            sheet.findColumnGroup(groupId)
                ?: throw NotFoundException("Group id=$groupId not found in sheet id=$sheetId")
        sheet.removeColumnGroup(group)
        versions.save(version)
    }

    fun addFormula(
        versionId: Long,
        command: AddFormulaCommand,
    ): FormulaResponse {
        val version = loadRequired(versionId)
        version.requireDraft()
        val formula =
            TemplateFormula.create(
                targetColumnId = command.targetColumnId,
                title = command.title,
                expression = command.expression,
                scope = command.scope,
                dependencies = command.dependencyColumnIds,
            )
        version.addFormula(formula)
        val saved = versions.save(version)
        val savedFormula = saved.formulas.maxByOrNull { it.id ?: 0L } ?: formula
        return FormulaResponse.from(savedFormula)
    }

    fun removeFormula(
        versionId: Long,
        formulaId: Long,
    ) {
        val version = loadRequired(versionId)
        val formula =
            version.formulas.find { it.id == formulaId }
                ?: throw NotFoundException("Formula id=$formulaId not found in version id=$versionId")
        version.removeFormula(formula)
        versions.save(version)
    }

    private fun remapExpression(
        expression: String,
        columnIdMap: Map<Long, Long>,
    ): String {
        if (!expression.contains('{')) return expression
        return expression.replace(Regex("""\{(\d+)\}""")) { matchResult ->
            val oldId = matchResult.groupValues[1].toLong()
            val newId = columnIdMap[oldId]
            if (newId != null) "{$newId}" else matchResult.value
        }
    }

    private fun loadRequired(versionId: Long): StatementTemplateVersion =
        versions.findByIdOrNull(versionId)
            ?: throw NotFoundException("Template version id=$versionId not found")

    private fun resolveColumn(
        version: StatementTemplateVersion,
        sheetId: Long,
        columnId: Long,
    ): TemplateColumn {
        val sheet =
            version.findSheet(sheetId)
                ?: throw NotFoundException("Sheet id=$sheetId not found in version id=${version.id}")
        return sheet.findColumn(columnId)
            ?: throw NotFoundException("Column id=$columnId not found in sheet id=$sheetId")
    }

    private fun synchronizeStatementSnapshots(version: StatementTemplateVersion) {
        val versionId = version.id ?: return
        val sheetTitles = version.sheets.associate { it.id!! to it.title }
        val columnSnapshots =
            version.sheets
                .flatMap { it.columns }
                .associate { it.id!! to (it.title to it.editable) }
        statements.findByTemplateVersionId(versionId).forEach { instance ->
            if (instance.refreshTemplateContentSnapshots(sheetTitles, columnSnapshots) > 0) {
                statements.save(instance)
            }
        }
    }
}

data class UpdateColumnGroupCommand(
    val title: String?,
    val collapsedByDefault: Boolean?,
    val primaryColumnId: Long?,
    val columnIds: List<Long>?,
)

data class CreateVersionCommand(
    val createdBy: String?,
    val changeComment: String?,
)

data class AddSheetCommand(
    val title: String,
    val orderNum: Int,
    val settingsJson: String? = null,
)

data class UpdateSheetCommand(
    val title: String?,
    val orderNum: Int?,
)

data class AddColumnCommand(
    val columnKey: String,
    val columnKind: ColumnKind,
    val title: String,
    val orderNum: Int,
    val width: Int?,
    val editable: Boolean,
    val dataType: DataType?,
    val gradingMethod: GradingMethod?,
    val sourceRef: String?,
    val config: Map<String, Any?>?,
)

data class UpdateColumnCommand(
    val title: String?,
    val orderNum: Int?,
    val width: Int?,
    val setWidth: Boolean = false,
    val editable: Boolean?,
    val gradingMethod: GradingMethod? = null,
    val setGradingMethod: Boolean = false,
    val dataType: DataType? = null,
    val setDataType: Boolean = false,
    val config: Map<String, Any?>?,
    val setConfig: Boolean = false,
)

data class PublishedContentPatchCommand(
    val sheets: List<PublishedSheetContentPatchCommand> = emptyList(),
    val columns: List<PublishedColumnContentPatchCommand> = emptyList(),
    val validations: List<PublishedValidationContentPatchCommand> = emptyList(),
    val formulas: List<PublishedFormulaContentPatchCommand> = emptyList(),
)

data class PublishedSheetContentPatchCommand(
    val sheetId: Long,
    val title: String?,
)

data class PublishedColumnContentPatchCommand(
    val sheetId: Long,
    val columnId: Long,
    val title: String?,
    val width: Int?,
    val setWidth: Boolean = false,
    val gradingMethod: GradingMethod? = null,
    val setGradingMethod: Boolean = false,
    val dataType: DataType? = null,
    val setDataType: Boolean = false,
    val config: Map<String, Any?>?,
    val setConfig: Boolean = false,
)

data class PublishedValidationContentPatchCommand(
    val sheetId: Long,
    val columnId: Long,
    val rule: SetValidationRuleCommand,
)

data class PublishedFormulaContentPatchCommand(
    val formulaId: Long,
    val title: String?,
    val setTitle: Boolean = false,
    val expression: String?,
    val dependencyColumnIds: List<Long>?,
)

data class AddColumnGroupCommand(
    val title: String,
    val orderNum: Int,
    val collapsedByDefault: Boolean,
    val primaryColumnId: Long?,
    val parentGroupId: Long?,
    val columnIds: List<Long>,
)

data class AddFormulaCommand(
    val targetColumnId: Long,
    val title: String?,
    val expression: String,
    val scope: FormulaScope,
    val dependencyColumnIds: List<Long>,
)

data class SetValidationRuleCommand(
    val inputType: InputType,
    val editable: Boolean,
    val required: Boolean,
    val minValue: Double?,
    val maxValue: Double?,
    val defaultValue: String?,
    val errorMessage: String?,
    val options: List<EnumOption>?,
)

data class AddFormattingRuleCommand(
    val scope: FormatScope,
    val dateFormat: String?,
    val fontFamily: String?,
    val fontSize: Int?,
    val textColor: String?,
    val backgroundColor: String?,
    val bold: Boolean?,
    val italic: Boolean?,
    val horizontalAlign: HorizontalAlignment?,
    val verticalAlign: VerticalAlignment?,
    val wrapText: Boolean?,
)

data class AddConditionalFormattingRuleCommand(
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
