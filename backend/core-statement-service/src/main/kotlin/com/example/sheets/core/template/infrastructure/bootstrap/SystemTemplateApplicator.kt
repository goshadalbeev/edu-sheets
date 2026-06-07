package com.example.sheets.core.template.infrastructure.bootstrap

import com.example.sheets.core.common.AggregationType
import com.example.sheets.core.common.ColumnKind
import com.example.sheets.core.common.IndicatorType
import com.example.sheets.core.common.exception.TemplateInvalidException
import com.example.sheets.core.template.domain.model.StatementTemplate
import com.example.sheets.core.template.domain.model.StatementTemplateVersion
import com.example.sheets.core.template.domain.model.TemplateColumn
import com.example.sheets.core.template.domain.model.TemplateColumnGroup
import com.example.sheets.core.template.domain.model.TemplateConditionalFormattingRule
import com.example.sheets.core.template.domain.model.TemplateFormattingRule
import com.example.sheets.core.template.domain.model.TemplateSheet
import com.example.sheets.core.template.domain.model.TemplateValidationRule
import com.example.sheets.core.template.domain.repository.StatementTemplateRepository
import com.example.sheets.core.template.domain.repository.StatementTemplateVersionRepository
import com.example.sheets.core.template.domain.service.TemplateValidator
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class SystemTemplateApplicator(
    private val templates: StatementTemplateRepository,
    private val versions: StatementTemplateVersionRepository,
) {
    private val log = LoggerFactory.getLogger(SystemTemplateApplicator::class.java)
    private val validator = TemplateValidator()

    @Transactional
    fun apply(spec: SystemTemplateSpec): ApplyResult {
        val existing = templates.findByCode(spec.code)
        if (existing != null) {
            log.debug("System template '{}' already exists (id={}), skipping", spec.code, existing.id)
            return ApplyResult.AlreadyExists(existing.id!!)
        }

        log.info("Seeding system template '{}' — '{}'", spec.code, spec.title)

        val template =
            StatementTemplate
                .create(
                    code = spec.code,
                    title = spec.title,
                    description = spec.description.takeIf { it.isNotBlank() },
                    authorName = spec.author,
                ).apply { markSystem() }
        val savedTemplate = templates.save(template)

        val draft =
            StatementTemplateVersion.createDraft(
                templateId = savedTemplate.id!!,
                versionNumber = 1,
                createdBy = spec.author,
                changeComment = "Редакция системного шаблона",
            )
        spec.sheets.forEach { sheetSpec ->
            val sheet =
                TemplateSheet.create(
                    title = sheetSpec.title,
                    orderNum = sheetSpec.orderNum,
                )
            draft.addSheet(sheet)
            sheetSpec.columns.forEachIndexed { idx, colSpec ->
                val col =
                    TemplateColumn.create(
                        columnKey = colSpec.key,
                        columnKind = colSpec.kind,
                        title = colSpec.title,
                        orderNum = idx,
                        width = colSpec.width,
                        editable = colSpec.editable,
                        dataType = colSpec.dataType,
                        gradingMethod = colSpec.gradingMethod,
                        sourceRef = colSpec.sourceRef,
                        config = colSpec.config?.toMutableMap(),
                    )
                sheet.addColumn(col)
            }
        }
        val savedAfterPass1 = versions.save(draft)

        val lookup = buildColumnLookup(savedAfterPass1)

        val groupLinkers = mutableListOf<(StatementTemplateVersion) -> Unit>()

        spec.sheets.forEach { sheetSpec ->
            val sheet =
                savedAfterPass1.sheets.find { it.title == sheetSpec.title }
                    ?: error("Sheet '${sheetSpec.title}' not found after pass 1 — applicator invariant violated")

            sheetSpec.columns.forEach { colSpec ->
                val col =
                    sheet.findColumnByKey(colSpec.key)
                        ?: error("Column '${colSpec.key}' not found in sheet '${sheetSpec.title}' after pass 1")

                if (colSpec.kind == ColumnKind.INDICATOR) {
                    val enriched = enrichIndicatorConfig(colSpec, sheetSpec, col.config.orEmpty(), lookup)
                    col.updateConfig(enriched)
                }

                colSpec.validationRule?.let { vrSpec ->
                    col.replaceValidationRule(
                        TemplateValidationRule.create(
                            inputType = vrSpec.inputType,
                            editable = vrSpec.editable,
                            required = vrSpec.required,
                            minValue = vrSpec.minValue,
                            maxValue = vrSpec.maxValue,
                            defaultValue = vrSpec.defaultValue,
                            errorMessage = vrSpec.errorMessage,
                            options = vrSpec.options,
                        ),
                    )
                }

                colSpec.formattingRules.forEach { frSpec ->
                    col.addFormattingRule(
                        TemplateFormattingRule.create(
                            scope = frSpec.scope,
                            dateFormat = frSpec.dateFormat,
                            fontFamily = frSpec.fontFamily,
                            fontSize = frSpec.fontSize,
                            textColor = frSpec.textColor,
                            backgroundColor = frSpec.backgroundColor,
                            bold = frSpec.bold,
                            italic = frSpec.italic,
                            horizontalAlign = frSpec.horizontalAlign,
                            verticalAlign = frSpec.verticalAlign,
                            wrapText = frSpec.wrapText,
                        ),
                    )
                }

                colSpec.conditionalFormattingRules.forEach { cfSpec ->
                    col.addConditionalFormattingRule(
                        TemplateConditionalFormattingRule.create(
                            applyTo = cfSpec.applyTo,
                            conditionType = cfSpec.conditionType,
                            conditionValue = cfSpec.conditionValue,
                            textColor = cfSpec.textColor,
                            backgroundColor = cfSpec.backgroundColor,
                            bold = cfSpec.bold,
                            italic = cfSpec.italic,
                            strikethrough = cfSpec.strikethrough,
                            priority = cfSpec.priority,
                        ),
                    )
                }
            }

            sheetSpec.groups.forEach { groupSpec ->
                val primaryColId =
                    groupSpec.primaryColumnKey?.let { key ->
                        sheet.findColumnByKey(key)?.id
                    }
                val group =
                    TemplateColumnGroup.create(
                        title = groupSpec.title,
                        orderNum = groupSpec.orderNum,
                        collapsedByDefault = groupSpec.collapsedByDefault,
                        primaryColumnId = primaryColId,
                    )
                sheet.addColumnGroup(group)
                val capturedSheetTitle = sheetSpec.title
                val capturedColumnKeys = groupSpec.columnKeys
                val capturedGroupTitle = groupSpec.title
                groupLinkers += { savedVersion ->
                    val savedSheet =
                        savedVersion.sheets.find { it.title == capturedSheetTitle }
                            ?: error("Sheet '$capturedSheetTitle' not found in pass 2b — applicator invariant violated")
                    val persistedGroup =
                        savedSheet.columnGroups.find { it.title == capturedGroupTitle }
                            ?: error("Group '$capturedGroupTitle' not found in sheet '$capturedSheetTitle' after saveAndFlush")
                    capturedColumnKeys.forEachIndexed { idx, key ->
                        val col =
                            savedSheet.findColumnByKey(key)
                                ?: error("Group '$capturedGroupTitle' references unknown column key='$key' on sheet='$capturedSheetTitle'")
                        persistedGroup.addColumn(col, idx)
                    }
                }
            }
        }

        val savedAfterPass2 = versions.saveAndFlush(savedAfterPass1)
        groupLinkers.forEach { linker -> linker(savedAfterPass2) }
        val savedAfterPass2b = versions.save(savedAfterPass2)

        val report = validator.validate(savedAfterPass2b)
        if (!report.valid) {
            log.error(
                "System template '{}' failed validation after seeding: {}",
                spec.code,
                report.violations,
            )
            throw TemplateInvalidException(
                "System template '${spec.code}' failed validation: ${report.violations.joinToString("; ")}",
                report.violations,
            )
        }
        savedAfterPass2b.publish()
        val published = versions.save(savedAfterPass2b)
        savedTemplate.markPublished(published.id!!)
        templates.save(savedTemplate)

        log.info(
            "System template '{}' seeded successfully (templateId={}, versionId={})",
            spec.code,
            savedTemplate.id,
            published.id,
        )

        return ApplyResult.Created(savedTemplate.id!!, published.id!!)
    }

    @Transactional
    fun reapplySystemTemplateSpec(spec: SystemTemplateSpec): ReapplyResult {
        val template =
            templates.findByCode(spec.code)
                ?: return ReapplyResult.TemplateNotFound.also {
                    log.warn("reapplySystemTemplateSpec: template '{}' not found — skipping", spec.code)
                }

        val versionId =
            template.currentVersionId
                ?: return ReapplyResult.NoPublishedVersion.also {
                    log.warn("reapplySystemTemplateSpec: template '{}' has no published version — skipping", spec.code)
                }

        val version =
            versions.findByIdOrNull(versionId)
                ?: return ReapplyResult.NoPublishedVersion.also {
                    log.warn("reapplySystemTemplateSpec: published version id={} not found — skipping", versionId)
                }

        val lookup = buildColumnLookup(version)

        val groupLinkers = mutableListOf<(StatementTemplateVersion) -> Unit>()
        var totalGroupsBefore = 0
        var totalGroupsAfter = 0
        var totalValidations = 0
        var totalConditional = 0

        spec.sheets.forEach { sheetSpec ->
            val sheet = version.sheets.find { it.title == sheetSpec.title }
            if (sheet == null) {
                log.warn("reapplySystemTemplateSpec: sheet '{}' not found in template '{}'", sheetSpec.title, spec.code)
                return@forEach
            }

            sheetSpec.columns.forEach { colSpec ->
                val col = sheet.findColumnByKey(colSpec.key)
                if (col == null) {
                    log.warn(
                        "reapplySystemTemplateSpec: column '{}' not found on sheet '{}' in template '{}'",
                        colSpec.key,
                        sheetSpec.title,
                        spec.code,
                    )
                    return@forEach
                }

                val enrichedConfig =
                    if (colSpec.kind == ColumnKind.INDICATOR) {
                        enrichIndicatorConfig(colSpec, sheetSpec, colSpec.config.orEmpty(), lookup)
                    } else {
                        colSpec.config
                    }
                col.updateConfig(enrichedConfig)

                col.replaceValidationRule(
                    colSpec.validationRule?.let { vrSpec ->
                        TemplateValidationRule.create(
                            inputType = vrSpec.inputType,
                            editable = vrSpec.editable,
                            required = vrSpec.required,
                            minValue = vrSpec.minValue,
                            maxValue = vrSpec.maxValue,
                            defaultValue = vrSpec.defaultValue,
                            errorMessage = vrSpec.errorMessage,
                            options = vrSpec.options,
                        )
                    },
                )
                if (colSpec.validationRule != null) totalValidations += 1

                col.forceResetFormattingRules()
                colSpec.formattingRules.forEach { frSpec ->
                    col.addFormattingRule(
                        TemplateFormattingRule.create(
                            scope = frSpec.scope,
                            dateFormat = frSpec.dateFormat,
                            fontFamily = frSpec.fontFamily,
                            fontSize = frSpec.fontSize,
                            textColor = frSpec.textColor,
                            backgroundColor = frSpec.backgroundColor,
                            bold = frSpec.bold,
                            italic = frSpec.italic,
                            horizontalAlign = frSpec.horizontalAlign,
                            verticalAlign = frSpec.verticalAlign,
                            wrapText = frSpec.wrapText,
                        ),
                    )
                }

                col.forceResetConditionalFormattingRules()
                colSpec.conditionalFormattingRules.forEach { cfSpec ->
                    col.addConditionalFormattingRule(
                        TemplateConditionalFormattingRule.create(
                            applyTo = cfSpec.applyTo,
                            conditionType = cfSpec.conditionType,
                            conditionValue = cfSpec.conditionValue,
                            textColor = cfSpec.textColor,
                            backgroundColor = cfSpec.backgroundColor,
                            bold = cfSpec.bold,
                            italic = cfSpec.italic,
                            strikethrough = cfSpec.strikethrough,
                            priority = cfSpec.priority,
                        ),
                    )
                    totalConditional += 1
                }
            }

            totalGroupsBefore += sheet.columnGroups.size

            sheet.forceResetColumnGroups()

            sheetSpec.groups.forEach { groupSpec ->
                val primaryColId =
                    groupSpec.primaryColumnKey?.let { key ->
                        sheet.findColumnByKey(key)?.id
                    }
                val group =
                    TemplateColumnGroup.create(
                        title = groupSpec.title,
                        orderNum = groupSpec.orderNum,
                        collapsedByDefault = groupSpec.collapsedByDefault,
                        primaryColumnId = primaryColId,
                    )
                sheet.forceAddColumnGroup(group)
                totalGroupsAfter += 1

                val capturedSheetTitle = sheetSpec.title
                val capturedColumnKeys = groupSpec.columnKeys
                val capturedGroupTitle = groupSpec.title
                groupLinkers += linker@{ savedVersion ->
                    val savedSheet =
                        savedVersion.sheets.find { it.title == capturedSheetTitle }
                            ?: return@linker
                    val persistedGroup =
                        savedSheet.columnGroups.find { it.title == capturedGroupTitle }
                            ?: return@linker
                    capturedColumnKeys.forEachIndexed { idx, key ->
                        val col =
                            savedSheet.findColumnByKey(key) ?: run {
                                log.warn(
                                    "reapplySystemTemplateSpec: group '{}' references unknown key='{}' on sheet='{}'",
                                    capturedGroupTitle,
                                    key,
                                    capturedSheetTitle,
                                )
                                return@forEachIndexed
                            }
                        persistedGroup.addColumn(col, idx)
                    }
                }
            }
        }

        val flushed = versions.saveAndFlush(version)
        groupLinkers.forEach { it(flushed) }
        versions.save(flushed)

        log.info(
            "reapplySystemTemplateSpec '{}': replaced {} groups → {} groups, validations={}, conditionalRules={}",
            spec.code,
            totalGroupsBefore,
            totalGroupsAfter,
            totalValidations,
            totalConditional,
        )
        return ReapplyResult.Updated(template.id!!, versionId, totalGroupsAfter, totalValidations, totalConditional)
    }

    sealed class ReapplyResult {
        object TemplateNotFound : ReapplyResult()

        object NoPublishedVersion : ReapplyResult()

        data class Updated(
            val templateId: Long,
            val versionId: Long,
            val groupCount: Int,
            val validationCount: Int,
            val conditionalFormattingCount: Int,
        ) : ReapplyResult()
    }

    private fun buildColumnLookup(version: StatementTemplateVersion): ColumnLookup {
        val map = mutableMapOf<Pair<String, String>, Long>()
        version.sheets.forEach { sheet ->
            sheet.columns.forEach { col ->
                map[sheet.title to col.columnKey] = col.id!!
            }
        }
        return ColumnLookup(map)
    }

    private fun enrichIndicatorConfig(
        colSpec: ColumnSpec,
        sheetSpec: SheetSpec,
        existing: Map<String, Any?>,
        lookup: ColumnLookup,
    ): Map<String, Any?> {
        val result = existing.toMutableMap()

        if (colSpec.sources.isNotEmpty()) {
            val ids = colSpec.sources.map { ref -> lookup.resolve(ref, sheetSpec.title, colSpec.title) }
            result["sourceColumnIds"] = ids
            if (existing["indicatorType"] == IndicatorType.CUSTOM.name) {
                result["dependencyColumnIds"] = ids
            }
        }

        colSpec.sourceIndicator?.let { ref ->
            result["sourceIndicatorId"] = lookup.resolve(ref, sheetSpec.title, colSpec.title)
            if (!result.containsKey("sourceColumnIds")) {
                result["sourceColumnIds"] = listOf(lookup.resolve(ref, sheetSpec.title, colSpec.title))
            }
        }

        val aggregationType = existing["aggregationType"] as? String
        val expr = existing["expression"] as? String
        if (aggregationType == AggregationType.CUSTOM.name && !expr.isNullOrBlank()) {
            val keyToId: Map<String, Long> = lookup.getSheetEntries(sheetSpec.title)
            var rewritten: String = expr
            val referencedIds = mutableListOf<Long>()
            keyToId.entries
                .sortedByDescending { (k, _) -> k.length }
                .forEach { (key, id) ->
                    val pattern = Regex("\\b${Regex.escape(key)}\\b")
                    if (pattern.containsMatchIn(rewritten)) {
                        rewritten = rewritten.replace(pattern, "{$id}")
                        referencedIds.add(id)
                    }
                }
            if (rewritten != expr) {
                result["expression"] = rewritten
            }
            if (referencedIds.isNotEmpty() && !result.containsKey("dependencyColumnIds")) {
                result["dependencyColumnIds"] = referencedIds
            }
        }

        return result
    }

    sealed class ApplyResult {
        abstract val templateId: Long

        data class Created(
            override val templateId: Long,
            val versionId: Long,
        ) : ApplyResult()

        data class AlreadyExists(
            override val templateId: Long,
        ) : ApplyResult()
    }
}

private class ColumnLookup(
    private val map: Map<Pair<String, String>, Long>,
) {
    fun resolve(
        ref: SourceRef,
        currentSheetTitle: String,
        contextTitle: String,
    ): Long {
        val (sheetTitle, key) =
            when (ref) {
                is SourceRef.Local -> currentSheetTitle to ref.key
                is SourceRef.CrossSheet -> ref.sheetTitle to ref.key
            }
        return map[sheetTitle to key]
            ?: error(
                "Column '$contextTitle' references unknown source key='$key' on sheet='$sheetTitle'. " +
                    "Доступные ключи: ${map.keys.joinToString { "${it.first}::${it.second}" }}",
            )
    }

    fun getSheetEntries(sheetTitle: String): Map<String, Long> =
        map.entries
            .filter { (k, _) -> k.first == sheetTitle }
            .associate { (k, v) -> k.second to v }
}
