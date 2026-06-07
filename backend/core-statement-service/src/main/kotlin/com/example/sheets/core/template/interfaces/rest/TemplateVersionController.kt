package com.example.sheets.core.template.interfaces.rest

import com.example.sheets.core.template.application.AddColumnCommand
import com.example.sheets.core.template.application.AddColumnGroupCommand
import com.example.sheets.core.template.application.AddConditionalFormattingRuleCommand
import com.example.sheets.core.template.application.AddFormattingRuleCommand
import com.example.sheets.core.template.application.AddFormulaCommand
import com.example.sheets.core.template.application.AddSheetCommand
import com.example.sheets.core.template.application.CreateVersionCommand
import com.example.sheets.core.template.application.PublishedColumnContentPatchCommand
import com.example.sheets.core.template.application.PublishedContentPatchCommand
import com.example.sheets.core.template.application.PublishedFormulaContentPatchCommand
import com.example.sheets.core.template.application.PublishedSheetContentPatchCommand
import com.example.sheets.core.template.application.PublishedValidationContentPatchCommand
import com.example.sheets.core.template.application.SetValidationRuleCommand
import com.example.sheets.core.template.application.TemplateVersionApplicationService
import com.example.sheets.core.template.application.UpdateColumnCommand
import com.example.sheets.core.template.application.UpdateColumnGroupCommand
import com.example.sheets.core.template.application.UpdateSheetCommand
import com.example.sheets.core.template.interfaces.rest.dto.AddColumnGroupRequest
import com.example.sheets.core.template.interfaces.rest.dto.AddColumnRequest
import com.example.sheets.core.template.interfaces.rest.dto.AddConditionalFormattingRuleRequest
import com.example.sheets.core.template.interfaces.rest.dto.AddFormattingRuleRequest
import com.example.sheets.core.template.interfaces.rest.dto.AddFormulaRequest
import com.example.sheets.core.template.interfaces.rest.dto.AddSheetRequest
import com.example.sheets.core.template.interfaces.rest.dto.ColumnGroupResponse
import com.example.sheets.core.template.interfaces.rest.dto.ColumnResponse
import com.example.sheets.core.template.interfaces.rest.dto.ConditionalFormattingRuleResponse
import com.example.sheets.core.template.interfaces.rest.dto.CreateVersionRequest
import com.example.sheets.core.template.interfaces.rest.dto.FormattingRuleResponse
import com.example.sheets.core.template.interfaces.rest.dto.FormulaResponse
import com.example.sheets.core.template.interfaces.rest.dto.PublishedContentPatchRequest
import com.example.sheets.core.template.interfaces.rest.dto.SetValidationRuleRequest
import com.example.sheets.core.template.interfaces.rest.dto.SheetResponse
import com.example.sheets.core.template.interfaces.rest.dto.TemplateVersionDetailedResponse
import com.example.sheets.core.template.interfaces.rest.dto.TemplateVersionResponse
import com.example.sheets.core.template.interfaces.rest.dto.UpdateColumnGroupRequest
import com.example.sheets.core.template.interfaces.rest.dto.UpdateColumnRequest
import com.example.sheets.core.template.interfaces.rest.dto.UpdateSheetRequest
import com.example.sheets.core.template.interfaces.rest.dto.ValidationReportResponse
import com.example.sheets.core.template.interfaces.rest.dto.ValidationRuleResponse
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class TemplateVersionController(
    private val versionService: TemplateVersionApplicationService,
) {
    @PostMapping("/templates/{templateId}/versions")
    fun createDraft(
        @PathVariable templateId: Long,
        @RequestBody request: CreateVersionRequest,
    ): ResponseEntity<TemplateVersionResponse> {
        val response =
            versionService.createDraftVersion(
                templateId,
                CreateVersionCommand(request.createdBy, request.changeComment),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    @PostMapping("/templates/{templateId}/versions/from/{sourceVersionId}")
    fun createDraftFrom(
        @PathVariable templateId: Long,
        @PathVariable sourceVersionId: Long,
        @RequestBody request: CreateVersionRequest,
    ): ResponseEntity<TemplateVersionResponse> {
        val response =
            versionService.createDraftFrom(
                templateId = templateId,
                sourceVersionId = sourceVersionId,
                command = CreateVersionCommand(request.createdBy, request.changeComment),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    @GetMapping("/template-versions")
    fun listAll(): List<TemplateVersionResponse> = versionService.listAll()

    @GetMapping("/templates/{templateId}/versions")
    fun list(
        @PathVariable templateId: Long,
    ): List<TemplateVersionResponse> = versionService.listByTemplate(templateId)

    @GetMapping("/template-versions/{id}")
    fun get(
        @PathVariable id: Long,
    ): TemplateVersionDetailedResponse = versionService.findDetailedById(id)

    @PostMapping("/template-versions/{id}/validate")
    fun validate(
        @PathVariable id: Long,
    ): ValidationReportResponse = versionService.validateVersion(id)

    @PostMapping("/template-versions/{id}/publish")
    fun publish(
        @PathVariable id: Long,
    ): TemplateVersionResponse = versionService.publishVersion(id)

    @PatchMapping("/template-versions/{id}/published-content")
    fun updatePublishedContent(
        @PathVariable id: Long,
        @RequestBody request: PublishedContentPatchRequest,
    ): TemplateVersionDetailedResponse =
        versionService.updatePublishedContent(
            id,
            PublishedContentPatchCommand(
                sheets = request.sheets.map { PublishedSheetContentPatchCommand(it.sheetId, it.title) },
                columns =
                    request.columns.map {
                        PublishedColumnContentPatchCommand(
                            sheetId = it.sheetId,
                            columnId = it.columnId,
                            title = it.title,
                            width = it.width,
                            setWidth = it.setWidth,
                            gradingMethod = it.gradingMethod,
                            setGradingMethod = it.setGradingMethod,
                            dataType = it.dataType,
                            setDataType = it.setDataType,
                            config = it.config,
                            setConfig = it.setConfig,
                        )
                    },
                validations =
                    request.validations.map {
                        PublishedValidationContentPatchCommand(
                            sheetId = it.sheetId,
                            columnId = it.columnId,
                            rule =
                                SetValidationRuleCommand(
                                    inputType = it.rule.inputType,
                                    editable = it.rule.editable,
                                    required = it.rule.required,
                                    minValue = it.rule.minValue,
                                    maxValue = it.rule.maxValue,
                                    defaultValue = it.rule.defaultValue,
                                    errorMessage = it.rule.errorMessage,
                                    options = it.rule.options,
                                ),
                        )
                    },
                formulas =
                    request.formulas.map {
                        PublishedFormulaContentPatchCommand(
                            formulaId = it.formulaId,
                            title = it.title,
                            setTitle = it.setTitle,
                            expression = it.expression,
                            dependencyColumnIds = it.dependencyColumnIds,
                        )
                    },
            ),
        )

    @DeleteMapping("/template-versions/{id}")
    fun archive(
        @PathVariable id: Long,
    ): TemplateVersionResponse = versionService.archiveVersion(id)

    @PostMapping("/template-versions/{id}/sheets")
    fun addSheet(
        @PathVariable id: Long,
        @Valid @RequestBody request: AddSheetRequest,
    ): ResponseEntity<SheetResponse> {
        val response =
            versionService.addSheet(
                id,
                AddSheetCommand(
                    title = request.title,
                    orderNum = request.orderNum,
                    settingsJson = request.settingsJson,
                ),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    @PutMapping("/template-versions/{id}/sheets/{sheetId}")
    fun updateSheet(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @RequestBody request: UpdateSheetRequest,
    ): SheetResponse =
        versionService.updateSheet(
            id,
            sheetId,
            UpdateSheetCommand(
                title = request.title,
                orderNum = request.orderNum,
            ),
        )

    @DeleteMapping("/template-versions/{id}/sheets/{sheetId}")
    fun removeSheet(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
    ): ResponseEntity<Void> {
        versionService.removeSheet(id, sheetId)
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/template-versions/{id}/sheets/{sheetId}/columns")
    fun addColumn(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @Valid @RequestBody request: AddColumnRequest,
    ): ResponseEntity<ColumnResponse> {
        val response =
            versionService.addColumn(
                id,
                sheetId,
                AddColumnCommand(
                    columnKey = request.columnKey,
                    columnKind = request.columnKind,
                    title = request.title,
                    orderNum = request.orderNum,
                    width = request.width,
                    editable = request.editable,
                    dataType = request.dataType,
                    gradingMethod = request.gradingMethod,
                    sourceRef = request.sourceRef,
                    config = request.config,
                ),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    @PutMapping("/template-versions/{id}/sheets/{sheetId}/columns/{columnId}")
    fun updateColumn(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @PathVariable columnId: Long,
        @RequestBody request: UpdateColumnRequest,
    ): ColumnResponse =
        versionService.updateColumn(
            id,
            sheetId,
            columnId,
            UpdateColumnCommand(
                title = request.title,
                orderNum = request.orderNum,
                width = request.width,
                setWidth = request.setWidth,
                editable = request.editable,
                gradingMethod = request.gradingMethod,
                setGradingMethod = request.setGradingMethod,
                dataType = request.dataType,
                setDataType = request.setDataType,
                config = request.config,
                setConfig = request.setConfig,
            ),
        )

    @DeleteMapping("/template-versions/{id}/sheets/{sheetId}/columns/{columnId}")
    fun removeColumn(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @PathVariable columnId: Long,
    ): ResponseEntity<Void> {
        versionService.removeColumn(id, sheetId, columnId)
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/template-versions/{id}/sheets/{sheetId}/groups")
    fun addColumnGroup(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @Valid @RequestBody request: AddColumnGroupRequest,
    ): ResponseEntity<ColumnGroupResponse> {
        val response =
            versionService.addColumnGroup(
                id,
                sheetId,
                AddColumnGroupCommand(
                    title = request.title,
                    orderNum = request.orderNum,
                    collapsedByDefault = request.collapsedByDefault,
                    primaryColumnId = request.primaryColumnId,
                    parentGroupId = request.parentGroupId,
                    columnIds = request.columnIds,
                ),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    @PutMapping("/template-versions/{id}/sheets/{sheetId}/groups/{groupId}")
    fun updateColumnGroup(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @PathVariable groupId: Long,
        @RequestBody request: UpdateColumnGroupRequest,
    ): ResponseEntity<ColumnGroupResponse> {
        val response =
            versionService.updateColumnGroup(
                id,
                sheetId,
                groupId,
                UpdateColumnGroupCommand(
                    title = request.title,
                    collapsedByDefault = request.collapsedByDefault,
                    primaryColumnId = request.primaryColumnId,
                    columnIds = request.columnIds,
                ),
            )
        return ResponseEntity.ok(response)
    }

    @DeleteMapping("/template-versions/{id}/sheets/{sheetId}/groups/{groupId}")
    fun deleteColumnGroup(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @PathVariable groupId: Long,
    ): ResponseEntity<Void> {
        versionService.deleteColumnGroup(id, sheetId, groupId)
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/template-versions/{id}/formulas")
    fun addFormula(
        @PathVariable id: Long,
        @Valid @RequestBody request: AddFormulaRequest,
    ): ResponseEntity<FormulaResponse> {
        val response =
            versionService.addFormula(
                id,
                AddFormulaCommand(
                    targetColumnId = request.targetColumnId,
                    title = request.title,
                    expression = request.expression,
                    scope = request.scope,
                    dependencyColumnIds = request.dependencyColumnIds,
                ),
            )
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    @DeleteMapping("/template-versions/{id}/formulas/{formulaId}")
    fun removeFormula(
        @PathVariable id: Long,
        @PathVariable formulaId: Long,
    ): ResponseEntity<Void> {
        versionService.removeFormula(id, formulaId)
        return ResponseEntity.noContent().build()
    }

    @PutMapping("/template-versions/{id}/sheets/{sheetId}/columns/{columnId}/validation")
    fun setValidationRule(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @PathVariable columnId: Long,
        @RequestBody request: SetValidationRuleRequest?,
    ): ValidationRuleResponse? {
        val command =
            request?.let {
                SetValidationRuleCommand(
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
        return versionService.setValidationRule(id, sheetId, columnId, command)
    }

    @PostMapping("/template-versions/{id}/sheets/{sheetId}/columns/{columnId}/formatting")
    fun addFormattingRule(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @PathVariable columnId: Long,
        @RequestBody request: AddFormattingRuleRequest,
    ): FormattingRuleResponse =
        versionService.addFormattingRule(
            id,
            sheetId,
            columnId,
            AddFormattingRuleCommand(
                scope = request.scope,
                dateFormat = request.dateFormat,
                fontFamily = request.fontFamily,
                fontSize = request.fontSize,
                textColor = request.textColor,
                backgroundColor = request.backgroundColor,
                bold = request.bold,
                italic = request.italic,
                horizontalAlign = request.horizontalAlign,
                verticalAlign = request.verticalAlign,
                wrapText = request.wrapText,
            ),
        )

    @PostMapping("/template-versions/{id}/sheets/{sheetId}/columns/{columnId}/conditional-formatting")
    fun addConditionalFormattingRule(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @PathVariable columnId: Long,
        @RequestBody request: AddConditionalFormattingRuleRequest,
    ): ConditionalFormattingRuleResponse =
        versionService.addConditionalFormattingRule(
            id,
            sheetId,
            columnId,
            AddConditionalFormattingRuleCommand(
                applyTo = request.applyTo,
                conditionType = request.conditionType,
                conditionValue = request.conditionValue,
                textColor = request.textColor,
                backgroundColor = request.backgroundColor,
                bold = request.bold,
                italic = request.italic,
                strikethrough = request.strikethrough,
                priority = request.priority,
            ),
        )

    @DeleteMapping("/template-versions/{id}/sheets/{sheetId}/columns/{columnId}/formatting/{ruleId}")
    fun removeFormattingRule(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @PathVariable columnId: Long,
        @PathVariable ruleId: Long,
    ): ResponseEntity<Void> {
        versionService.removeFormattingRule(id, sheetId, columnId, ruleId)
        return ResponseEntity.noContent().build()
    }

    @DeleteMapping("/template-versions/{id}/sheets/{sheetId}/columns/{columnId}/conditional-formatting/{ruleId}")
    fun removeConditionalFormattingRule(
        @PathVariable id: Long,
        @PathVariable sheetId: Long,
        @PathVariable columnId: Long,
        @PathVariable ruleId: Long,
    ): ResponseEntity<Void> {
        versionService.removeConditionalFormattingRule(id, sheetId, columnId, ruleId)
        return ResponseEntity.noContent().build()
    }
}
