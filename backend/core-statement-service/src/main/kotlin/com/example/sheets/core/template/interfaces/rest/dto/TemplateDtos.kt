package com.example.sheets.core.template.interfaces.rest.dto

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
import com.example.sheets.core.common.TemplateStatus
import com.example.sheets.core.common.TemplateVersionStatus
import com.example.sheets.core.common.VerticalAlignment
import com.example.sheets.core.export.contract.EnumOption
import com.example.sheets.core.template.domain.model.StatementTemplate
import com.example.sheets.core.template.domain.model.StatementTemplateVersion
import com.example.sheets.core.template.domain.model.TemplateColumn
import com.example.sheets.core.template.domain.model.TemplateColumnGroup
import com.example.sheets.core.template.domain.model.TemplateConditionalFormattingRule
import com.example.sheets.core.template.domain.model.TemplateFormattingRule
import com.example.sheets.core.template.domain.model.TemplateFormula
import com.example.sheets.core.template.domain.model.TemplateGroupColumn
import com.example.sheets.core.template.domain.model.TemplateSheet
import com.example.sheets.core.template.domain.model.TemplateValidationRule
import jakarta.validation.constraints.NotBlank
import java.time.Instant

data class CreateTemplateRequest(
    @field:NotBlank val code: String,
    @field:NotBlank val title: String,
    val description: String?,
    val authorName: String?,
)

data class UpdateTemplateRequest(
    val title: String?,
    val description: String?,
    val setDescription: Boolean = false,
    val authorName: String?,
    val setAuthor: Boolean = false,
)

data class CreateVersionRequest(
    val createdBy: String?,
    val changeComment: String?,
)

data class AddSheetRequest(
    @field:NotBlank val title: String,
    val orderNum: Int,
    val settingsJson: String? = null,
)

data class UpdateSheetRequest(
    val title: String?,
    val orderNum: Int?,
)

data class AddColumnRequest(
    @field:NotBlank val columnKey: String,
    val columnKind: ColumnKind,
    @field:NotBlank val title: String,
    val orderNum: Int,
    val width: Int?,
    val editable: Boolean = false,
    val dataType: DataType?,
    val gradingMethod: GradingMethod?,
    val sourceRef: String?,
    val config: Map<String, Any?>? = null,
)

data class UpdateColumnRequest(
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

data class AddColumnGroupRequest(
    @field:NotBlank val title: String,
    val orderNum: Int,
    val collapsedByDefault: Boolean = false,
    val primaryColumnId: Long?,
    val parentGroupId: Long?,
    val columnIds: List<Long> = emptyList(),
)

data class UpdateColumnGroupRequest(
    val title: String?,
    val collapsedByDefault: Boolean?,
    val primaryColumnId: Long?,
    val columnIds: List<Long>?,
)

data class AddFormulaRequest(
    val targetColumnId: Long,
    val title: String?,
    @field:NotBlank val expression: String,
    val scope: FormulaScope = FormulaScope.COLUMN,
    val dependencyColumnIds: List<Long> = emptyList(),
)

data class SetValidationRuleRequest(
    val inputType: InputType,
    val editable: Boolean = true,
    val required: Boolean = false,
    val minValue: Double?,
    val maxValue: Double?,
    val defaultValue: String?,
    val errorMessage: String?,
    val options: List<EnumOption>? = null,
)

data class PublishedContentPatchRequest(
    val sheets: List<PublishedSheetContentPatchRequest> = emptyList(),
    val columns: List<PublishedColumnContentPatchRequest> = emptyList(),
    val validations: List<PublishedValidationContentPatchRequest> = emptyList(),
    val formulas: List<PublishedFormulaContentPatchRequest> = emptyList(),
)

data class PublishedSheetContentPatchRequest(
    val sheetId: Long,
    val title: String? = null,
)

data class PublishedColumnContentPatchRequest(
    val sheetId: Long,
    val columnId: Long,
    val title: String? = null,
    val width: Int? = null,
    val setWidth: Boolean = false,
    val gradingMethod: GradingMethod? = null,
    val setGradingMethod: Boolean = false,
    val dataType: DataType? = null,
    val setDataType: Boolean = false,
    val config: Map<String, Any?>? = null,
    val setConfig: Boolean = false,
)

data class PublishedValidationContentPatchRequest(
    val sheetId: Long,
    val columnId: Long,
    val rule: SetValidationRuleRequest,
)

data class PublishedFormulaContentPatchRequest(
    val formulaId: Long,
    val title: String? = null,
    val setTitle: Boolean = false,
    val expression: String? = null,
    val dependencyColumnIds: List<Long>? = null,
)

data class AddFormattingRuleRequest(
    val scope: FormatScope = FormatScope.ALL,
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

data class AddConditionalFormattingRuleRequest(
    val applyTo: ApplyScope = ApplyScope.CELL,
    val conditionType: ConditionType,
    val conditionValue: String?,
    val textColor: String?,
    val backgroundColor: String?,
    val bold: Boolean?,
    val italic: Boolean?,
    val strikethrough: Boolean?,
    val priority: Int = 0,
)

data class TemplateResponse(
    val id: Long,
    val code: String,
    val title: String,
    val description: String?,
    val authorName: String?,
    val status: TemplateStatus,
    val currentVersionId: Long?,
    val isSystem: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(template: StatementTemplate) =
            TemplateResponse(
                id = template.id!!,
                code = template.code,
                title = template.title,
                description = template.description,
                authorName = template.authorName,
                status = template.status,
                currentVersionId = template.currentVersionId,
                isSystem = template.isSystem,
                createdAt = template.createdAt,
                updatedAt = template.updatedAt,
            )
    }
}

data class CloneTemplateRequest(
    val newCode: String?,
    val newTitle: String?,
    val authorName: String?,
)

data class ValidationReportResponse(
    val valid: Boolean,
    val violations: List<String>,
)

data class TemplateVersionResponse(
    val id: Long,
    val templateId: Long,
    val versionNumber: Int,
    val status: TemplateVersionStatus,
    val changeComment: String?,
    val createdAt: Instant,
    val createdBy: String?,
    val parentVersionId: Long?,
    val finalControlType: ControlType?,
) {
    companion object {
        private val FINAL_TYPES = setOf("EXAM", "PASS", "SCORE")

        fun from(version: StatementTemplateVersion): TemplateVersionResponse {
            val finalControlType =
                version.sheets
                    .flatMap { it.columns }
                    .firstOrNull { col ->
                        col.columnKind == ColumnKind.CONTROL &&
                            (col.config?.get("controlType") as? String) in FINAL_TYPES
                    }?.config
                    ?.get("controlType")
                    ?.let { raw -> runCatching { ControlType.valueOf(raw as String) }.getOrNull() }

            return TemplateVersionResponse(
                id = version.id!!,
                templateId = version.templateId,
                versionNumber = version.versionNumber,
                status = version.status,
                changeComment = version.changeComment,
                createdAt = version.createdAt,
                createdBy = version.createdBy,
                parentVersionId = version.parentVersionId,
                finalControlType = finalControlType,
            )
        }
    }
}

data class TemplateVersionDetailedResponse(
    val version: TemplateVersionResponse,
    val sheets: List<SheetResponse>,
    val formulas: List<FormulaResponse>,
) {
    companion object {
        fun from(version: StatementTemplateVersion) =
            TemplateVersionDetailedResponse(
                version = TemplateVersionResponse.from(version),
                sheets = version.sheets.map(SheetResponse::from),
                formulas = version.formulas.map(FormulaResponse::from),
            )
    }
}

data class SheetResponse(
    val id: Long,
    val title: String,
    val orderNum: Int,
    val columns: List<ColumnResponse>,
    val columnGroups: List<ColumnGroupResponse>,
) {
    companion object {
        fun from(sheet: TemplateSheet) =
            SheetResponse(
                id = sheet.id!!,
                title = sheet.title,
                orderNum = sheet.orderNum,
                columns = sheet.columns.map(ColumnResponse::from),
                columnGroups = sheet.columnGroups.map(ColumnGroupResponse::from),
            )
    }
}

data class ColumnResponse(
    val id: Long,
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
    val validationRule: ValidationRuleResponse?,
    val formattingRules: List<FormattingRuleResponse>,
    val conditionalFormattingRules: List<ConditionalFormattingRuleResponse>,
) {
    companion object {
        fun from(column: TemplateColumn) =
            ColumnResponse(
                id = column.id!!,
                columnKey = column.columnKey,
                columnKind = column.columnKind,
                title = column.title,
                orderNum = column.orderNum,
                width = column.width,
                editable = column.editable,
                dataType = column.dataType,
                gradingMethod = column.gradingMethod,
                sourceRef = column.sourceRef,
                config = column.config,
                validationRule = column.validationRule?.let(ValidationRuleResponse::from),
                formattingRules = column.formattingRules.map(FormattingRuleResponse::from),
                conditionalFormattingRules =
                    column.conditionalFormattingRules
                        .map(ConditionalFormattingRuleResponse::from),
            )
    }
}

data class ColumnGroupResponse(
    val id: Long,
    val title: String,
    val orderNum: Int,
    val collapsedByDefault: Boolean,
    val primaryColumnId: Long?,
    val parentGroupId: Long?,
    val columns: List<ColumnGroupMemberResponse>,
) {
    companion object {
        fun from(group: TemplateColumnGroup) =
            ColumnGroupResponse(
                id = group.id!!,
                title = group.title,
                orderNum = group.orderNum,
                collapsedByDefault = group.collapsedByDefault,
                primaryColumnId = group.primaryColumnId,
                parentGroupId = group.parent?.id,
                columns = group.groupColumns.map(ColumnGroupMemberResponse::from),
            )
    }
}

data class ColumnGroupMemberResponse(
    val columnId: Long,
    val orderNum: Int,
) {
    companion object {
        fun from(link: TemplateGroupColumn) =
            ColumnGroupMemberResponse(
                columnId = link.columnId,
                orderNum = link.orderNum,
            )
    }
}

data class FormulaResponse(
    val id: Long,
    val targetColumnId: Long,
    val title: String?,
    val expression: String,
    val scope: FormulaScope,
    val dependencyColumnIds: List<Long>,
) {
    companion object {
        fun from(formula: TemplateFormula) =
            FormulaResponse(
                id = formula.id!!,
                targetColumnId = formula.targetColumnId,
                title = formula.title,
                expression = formula.expression,
                scope = formula.scope,
                dependencyColumnIds = formula.dependencies.map { it.dependsOnColumnId },
            )
    }
}

data class ValidationRuleResponse(
    val id: Long,
    val inputType: InputType,
    val editable: Boolean,
    val required: Boolean,
    val minValue: Double?,
    val maxValue: Double?,
    val defaultValue: String?,
    val errorMessage: String?,
    val options: List<EnumOption>?,
) {
    companion object {
        fun from(rule: TemplateValidationRule) =
            ValidationRuleResponse(
                id = rule.id!!,
                inputType = rule.inputType,
                editable = rule.editable,
                required = rule.required,
                minValue = rule.minValue,
                maxValue = rule.maxValue,
                defaultValue = rule.defaultValue,
                errorMessage = rule.errorMessage,
                options = rule.options,
            )
    }
}

data class FormattingRuleResponse(
    val id: Long,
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
) {
    companion object {
        fun from(rule: TemplateFormattingRule) =
            FormattingRuleResponse(
                id = rule.id!!,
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
            )
    }
}

data class ConditionalFormattingRuleResponse(
    val id: Long,
    val applyTo: ApplyScope,
    val conditionType: ConditionType,
    val conditionValue: String?,
    val textColor: String?,
    val backgroundColor: String?,
    val bold: Boolean?,
    val italic: Boolean?,
    val strikethrough: Boolean?,
    val priority: Int,
) {
    companion object {
        fun from(rule: TemplateConditionalFormattingRule) =
            ConditionalFormattingRuleResponse(
                id = rule.id!!,
                applyTo = rule.applyTo,
                conditionType = rule.conditionType,
                conditionValue = rule.conditionValue,
                textColor = rule.textColor,
                backgroundColor = rule.backgroundColor,
                bold = rule.bold,
                italic = rule.italic,
                strikethrough = rule.strikethrough,
                priority = rule.priority,
            )
    }
}
