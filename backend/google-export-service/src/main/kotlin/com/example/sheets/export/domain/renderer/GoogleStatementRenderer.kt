package com.example.sheets.export.domain.renderer

import com.example.sheets.export.contract.RenderPlan
import com.example.sheets.export.domain.mapper.GoogleRenderMapper
import com.example.sheets.export.domain.metadata.DeveloperMetadataInjector
import com.example.sheets.export.infrastructure.google.GoogleClients
import com.google.api.services.drive.Drive
import com.google.api.services.drive.model.Permission
import com.google.api.services.sheets.v4.Sheets
import com.google.api.services.sheets.v4.model.AddConditionalFormatRuleRequest
import com.google.api.services.sheets.v4.model.AddDimensionGroupRequest
import com.google.api.services.sheets.v4.model.AddProtectedRangeRequest
import com.google.api.services.sheets.v4.model.AddSheetRequest
import com.google.api.services.sheets.v4.model.BatchUpdateSpreadsheetRequest
import com.google.api.services.sheets.v4.model.DeleteDimensionGroupRequest
import com.google.api.services.sheets.v4.model.DeleteSheetRequest
import com.google.api.services.sheets.v4.model.DimensionGroup
import com.google.api.services.sheets.v4.model.DimensionProperties
import com.google.api.services.sheets.v4.model.DimensionRange
import com.google.api.services.sheets.v4.model.GridCoordinate
import com.google.api.services.sheets.v4.model.GridProperties
import com.google.api.services.sheets.v4.model.MergeCellsRequest
import com.google.api.services.sheets.v4.model.RepeatCellRequest
import com.google.api.services.sheets.v4.model.Request
import com.google.api.services.sheets.v4.model.SetDataValidationRequest
import com.google.api.services.sheets.v4.model.SheetProperties
import com.google.api.services.sheets.v4.model.Spreadsheet
import com.google.api.services.sheets.v4.model.SpreadsheetProperties
import com.google.api.services.sheets.v4.model.UpdateCellsRequest
import com.google.api.services.sheets.v4.model.UpdateDimensionGroupRequest
import com.google.api.services.sheets.v4.model.UpdateDimensionPropertiesRequest
import com.google.api.services.sheets.v4.model.UpdateSheetPropertiesRequest
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
class GoogleStatementRenderer(
    private val mapper: GoogleRenderMapper,
    private val dmInjector: DeveloperMetadataInjector,
) {
    private val logger = LoggerFactory.getLogger(GoogleStatementRenderer::class.java)

    data class RenderResult(
        val spreadsheetId: String,
        val spreadsheetUrl: String,
        val sheetIds: Map<String, Int>,
        val metadata: Map<String, String>,
    )

    fun renderSpreadsheet(
        clients: GoogleClients,
        renderPlan: RenderPlan,
        existingId: String? = null,
    ): RenderResult {
        val sheets = clients.sheets
        val drive = clients.drive

        val creation = mapper.mapToSpreadsheetCreation(renderPlan)

        val spreadsheetId = existingId ?: createSpreadsheet(sheets, creation.title)

        val (sheetIds, spreadsheetUrl) = createOrUpdateSheets(sheets, spreadsheetId, creation.sheetInstructions)

        applyPermissions(drive, spreadsheetId, creation.authorEmail)

        val layoutMap = creation.sheetInstructions.associate { it.title to it.layout }
        val columnIndexMap = creation.sheetInstructions.associate { it.title to it.bindingToColumnIndex }
        val dmInjected =
            try {
                dmInjector.injectAll(
                    sheets,
                    spreadsheetId,
                    renderPlan,
                    sheetIds,
                    layoutMap,
                    columnIndexMap,
                    isReExport = existingId != null,
                )
                true
            } catch (e: Exception) {
                logger.error(
                    "DeveloperMetadata injection FAILED for $spreadsheetId — protection metadata absent; " +
                        "edits will be allowed by Script opt-in fallback: ${e.message}",
                    e,
                )
                false
            }

        val metadata =
            mapOf(
                "renderedAt" to
                    java.time.Instant
                        .now()
                        .toString(),
                "sheetsCount" to creation.sheetInstructions.size.toString(),
                "hasDeveloperMetadata" to dmInjected.toString(),
            )

        return RenderResult(
            spreadsheetId = spreadsheetId,
            spreadsheetUrl = spreadsheetUrl,
            sheetIds = sheetIds,
            metadata = metadata,
        )
    }

    private fun createSpreadsheet(
        sheets: Sheets,
        title: String,
    ): String {
        val spreadsheet =
            Spreadsheet()
                .setProperties(
                    SpreadsheetProperties()
                        .setTitle(title)
                        .setLocale("ru_RU"),
                )

        val created = sheets.spreadsheets().create(spreadsheet).execute()
        logger.info("Created spreadsheet: ${created.spreadsheetId}")
        return created.spreadsheetId
    }

    private fun createOrUpdateSheets(
        sheets: Sheets,
        spreadsheetId: String,
        sheetInstructions: List<GoogleRenderMapper.SheetRenderInstructions>,
    ): Pair<Map<String, Int>, String> {
        val spreadsheet = sheets.spreadsheets().get(spreadsheetId).execute()
        val spreadsheetUrl =
            spreadsheet.spreadsheetUrl
                ?: "https://docs.google.com/spreadsheets/d/$spreadsheetId"

        val existingSheets =
            spreadsheet.sheets
                .associate { it.properties.title to it.properties.sheetId }

        val addRequests = mutableListOf<Request>()
        val deleteRequests = mutableListOf<Request>()

        sheetInstructions.forEachIndexed { index, instructions ->
            if (!existingSheets.containsKey(instructions.title)) {
                addRequests.add(
                    Request().setAddSheet(
                        AddSheetRequest()
                            .setProperties(
                                SheetProperties()
                                    .setTitle(instructions.title)
                                    .setIndex(index),
                            ),
                    ),
                )
            }
        }

        listOf("Sheet1", "Лист1").forEach { defaultTitle ->
            existingSheets[defaultTitle]?.let { sheetId ->
                if (sheetInstructions.any { it.title != defaultTitle }) {
                    deleteRequests.add(
                        Request().setDeleteSheet(
                            DeleteSheetRequest().setSheetId(sheetId),
                        ),
                    )
                }
            }
        }

        val allStructuralRequests = addRequests + deleteRequests

        val sheetIdMap = existingSheets.toMutableMap()
        if (allStructuralRequests.isNotEmpty()) {
            val batchResponse =
                sheets
                    .spreadsheets()
                    .batchUpdate(
                        spreadsheetId,
                        BatchUpdateSpreadsheetRequest().setRequests(allStructuralRequests),
                    ).execute()

            batchResponse.replies?.forEach { reply ->
                reply.addSheet?.properties?.let { props ->
                    sheetIdMap[props.title] = props.sheetId
                }
            }
        }

        val allRequests = mutableListOf<Request>()
        val columnGroupCreateRequests = mutableListOf<Request>()
        val collapseRequests = mutableListOf<Request>()

        sheetInstructions.forEach { instructions ->
            val sheetId = sheetIdMap[instructions.title] ?: return@forEach

            val existingSheetObj =
                spreadsheet.sheets
                    .find { it.properties.title == instructions.title }
            val existingRowGroups = existingSheetObj?.rowGroups ?: emptyList()
            existingRowGroups.forEach { group ->
                val range = group.range
                if (range != null) {
                    allRequests.add(
                        Request().setDeleteDimensionGroup(
                            DeleteDimensionGroupRequest().setRange(
                                DimensionRange()
                                    .setSheetId(sheetId)
                                    .setDimension("ROWS")
                                    .setStartIndex(range.startIndex)
                                    .setEndIndex(range.endIndex),
                            ),
                        ),
                    )
                }
            }
            val existingColGroups = existingSheetObj?.columnGroups ?: emptyList()
            existingColGroups.forEach { group ->
                val range = group.range
                if (range != null) {
                    allRequests.add(
                        Request().setDeleteDimensionGroup(
                            DeleteDimensionGroupRequest().setRange(
                                DimensionRange()
                                    .setSheetId(sheetId)
                                    .setDimension("COLUMNS")
                                    .setStartIndex(range.startIndex)
                                    .setEndIndex(range.endIndex),
                            ),
                        ),
                    )
                }
            }
            val sheetRequests = renderSheet(instructions, sheetId)
            val (collapse, nonCollapse) = sheetRequests.partition { it.updateDimensionGroup != null }
            val (columnGroupCreates, main) =
                nonCollapse.partition {
                    it.addDimensionGroup?.range?.dimension == "COLUMNS"
                }
            allRequests.addAll(main)
            columnGroupCreateRequests.addAll(columnGroupCreates)
            collapseRequests.addAll(collapse)
        }

        if (allRequests.isNotEmpty()) {
            sheets
                .spreadsheets()
                .batchUpdate(
                    spreadsheetId,
                    BatchUpdateSpreadsheetRequest().setRequests(allRequests),
                ).execute()
        }

        columnGroupCreateRequests.forEach { request ->
            sheets
                .spreadsheets()
                .batchUpdate(
                    spreadsheetId,
                    BatchUpdateSpreadsheetRequest().setRequests(listOf(request)),
                ).execute()
        }

        if (collapseRequests.isNotEmpty()) {
            sheets
                .spreadsheets()
                .batchUpdate(
                    spreadsheetId,
                    BatchUpdateSpreadsheetRequest().setRequests(collapseRequests),
                ).execute()
        }

        return Pair(sheetIdMap, spreadsheetUrl)
    }

    private fun renderSheet(
        instructions: GoogleRenderMapper.SheetRenderInstructions,
        sheetId: Int,
    ): List<Request> {
        val requests = mutableListOf<Request>()

        val gridProps = GridProperties().setColumnCount(instructions.totalPhysicalColumns)
        val fieldsList = mutableListOf("gridProperties.columnCount")
        gridProps.setColumnGroupControlAfter(false)
        fieldsList.add("gridProperties.columnGroupControlAfter")
        if (instructions.frozenRows > 0) {
            gridProps.setFrozenRowCount(instructions.frozenRows)
            fieldsList.add("gridProperties.frozenRowCount")
        }
        gridProps.setFrozenColumnCount(1)
        fieldsList.add("gridProperties.frozenColumnCount")
        requests.add(
            Request().setUpdateSheetProperties(
                UpdateSheetPropertiesRequest()
                    .setProperties(
                        SheetProperties()
                            .setSheetId(sheetId)
                            .setGridProperties(gridProps),
                    ).setFields(fieldsList.joinToString(",")),
            ),
        )

        if (instructions.headerRows.isNotEmpty()) {
            requests.add(
                Request().setUpdateCells(
                    UpdateCellsRequest()
                        .setStart(
                            GridCoordinate()
                                .setSheetId(sheetId)
                                .setRowIndex(0)
                                .setColumnIndex(0),
                        ).setRows(instructions.headerRows)
                        .setFields("userEnteredValue,userEnteredFormat,note"),
                ),
            )
        }

        if (instructions.metaRows.isNotEmpty()) {
            val metaStartRow = instructions.headerRows.size
            requests.add(
                Request().setUpdateCells(
                    UpdateCellsRequest()
                        .setStart(
                            GridCoordinate()
                                .setSheetId(sheetId)
                                .setRowIndex(metaStartRow)
                                .setColumnIndex(0),
                        ).setRows(instructions.metaRows)
                        .setFields("userEnteredValue,userEnteredFormat"),
                ),
            )
        }

        if (instructions.dataRows.isNotEmpty()) {
            val dataStartRow = instructions.layout.firstStudentRow
            requests.add(
                Request().setUpdateCells(
                    UpdateCellsRequest()
                        .setStart(
                            GridCoordinate()
                                .setSheetId(sheetId)
                                .setRowIndex(dataStartRow)
                                .setColumnIndex(0),
                        ).setRows(instructions.dataRows)
                        .setFields("userEnteredValue,userEnteredFormat"),
                ),
            )
        }

        instructions.columnWidths.forEach { (colIndex, width) ->
            requests.add(
                Request().setUpdateDimensionProperties(
                    UpdateDimensionPropertiesRequest()
                        .setRange(
                            DimensionRange()
                                .setSheetId(sheetId)
                                .setDimension("COLUMNS")
                                .setStartIndex(colIndex)
                                .setEndIndex(colIndex + 1),
                        ).setProperties(DimensionProperties().setPixelSize(width))
                        .setFields("pixelSize"),
                ),
            )
        }

        requests.addAll(
            instructions.validations.map { req ->
                when {
                    req.setDataValidation != null -> {
                        val range = req.setDataValidation.range
                        Request().setSetDataValidation(
                            SetDataValidationRequest()
                                .setRange(range?.setSheetId(sheetId))
                                .setRule(req.setDataValidation.rule),
                        )
                    }

                    else -> {
                        req
                    }
                }
            },
        )

        requests.addAll(
            instructions.formatting.map { req ->
                when {
                    req.repeatCell != null -> {
                        val range = req.repeatCell.range
                        Request().setRepeatCell(
                            RepeatCellRequest()
                                .setRange(range?.setSheetId(sheetId))
                                .setCell(req.repeatCell.cell)
                                .setFields(req.repeatCell.fields),
                        )
                    }

                    else -> {
                        req
                    }
                }
            },
        )

        requests.addAll(
            instructions.conditionalFormatting.map { req ->
                when {
                    req.addConditionalFormatRule != null -> {
                        val rule = req.addConditionalFormatRule.rule
                        val updatedRanges = rule?.ranges?.map { r -> r.setSheetId(sheetId) }
                        Request().setAddConditionalFormatRule(
                            AddConditionalFormatRuleRequest()
                                .setRule(rule?.setRanges(updatedRanges))
                                .setIndex(req.addConditionalFormatRule.index),
                        )
                    }

                    else -> {
                        req
                    }
                }
            },
        )

        requests.addAll(
            instructions.formulas.map { req ->
                when {
                    req.updateCells != null -> {
                        Request().setUpdateCells(
                            UpdateCellsRequest()
                                .setStart(req.updateCells.start?.setSheetId(sheetId))
                                .setRows(req.updateCells.rows)
                                .setFields(req.updateCells.fields),
                        )
                    }

                    else -> {
                        req
                    }
                }
            },
        )

        requests.addAll(
            instructions.protections.map { req ->
                when {
                    req.addProtectedRange != null -> {
                        val range = req.addProtectedRange.protectedRange?.range
                        Request().setAddProtectedRange(
                            AddProtectedRangeRequest()
                                .setProtectedRange(
                                    req.addProtectedRange.protectedRange
                                        ?.setRange(range?.setSheetId(sheetId))
                                        ?.setDescription(req.addProtectedRange.protectedRange?.description)
                                        ?.setWarningOnly(req.addProtectedRange.protectedRange?.warningOnly)
                                        ?.setEditors(req.addProtectedRange.protectedRange?.editors),
                                ),
                        )
                    }

                    else -> {
                        req
                    }
                }
            },
        )

        instructions.rowGroups.forEach { groupSpec ->
            requests.add(
                Request().setAddDimensionGroup(
                    AddDimensionGroupRequest().setRange(
                        DimensionRange()
                            .setSheetId(sheetId)
                            .setDimension("ROWS")
                            .setStartIndex(groupSpec.startIndex)
                            .setEndIndex(groupSpec.endIndex),
                    ),
                ),
            )
        }
        instructions.rowGroups.filter { it.collapsed }.forEach { groupSpec ->
            val depth =
                1 +
                    instructions.rowGroups.count { other ->
                        other !== groupSpec &&
                            other.startIndex <= groupSpec.startIndex &&
                            other.endIndex >= groupSpec.endIndex
                    }
            requests.add(
                Request().setUpdateDimensionGroup(
                    UpdateDimensionGroupRequest()
                        .setDimensionGroup(
                            DimensionGroup()
                                .setRange(
                                    DimensionRange()
                                        .setSheetId(sheetId)
                                        .setDimension("ROWS")
                                        .setStartIndex(groupSpec.startIndex)
                                        .setEndIndex(groupSpec.endIndex),
                                ).setDepth(depth)
                                .setCollapsed(true),
                        ).setFields("collapsed"),
                ),
            )
        }

        instructions.columnGroups.forEach { groupSpec ->
            requests.add(
                Request().setAddDimensionGroup(
                    AddDimensionGroupRequest().setRange(
                        DimensionRange()
                            .setSheetId(sheetId)
                            .setDimension("COLUMNS")
                            .setStartIndex(groupSpec.startIndex)
                            .setEndIndex(groupSpec.endIndex),
                    ),
                ),
            )
        }
        instructions.columnGroups.filter { it.collapsed }.forEach { groupSpec ->
            val depth =
                1 +
                    instructions.columnGroups.count { other ->
                        other !== groupSpec &&
                            other.startIndex <= groupSpec.startIndex &&
                            other.endIndex >= groupSpec.endIndex
                    }
            requests.add(
                Request().setUpdateDimensionGroup(
                    UpdateDimensionGroupRequest()
                        .setDimensionGroup(
                            DimensionGroup()
                                .setRange(
                                    DimensionRange()
                                        .setSheetId(sheetId)
                                        .setDimension("COLUMNS")
                                        .setStartIndex(groupSpec.startIndex)
                                        .setEndIndex(groupSpec.endIndex),
                                ).setDepth(depth)
                                .setCollapsed(true),
                        ).setFields("collapsed"),
                ),
            )
        }

        requests.addAll(
            instructions.groupMerges.map { req ->
                when {
                    req.mergeCells != null -> {
                        val range = req.mergeCells.range
                        Request().setMergeCells(
                            MergeCellsRequest()
                                .setRange(range?.setSheetId(sheetId))
                                .setMergeType(req.mergeCells.mergeType),
                        )
                    }

                    else -> {
                        req
                    }
                }
            },
        )

        return requests
    }

    fun applyPermissions(
        drive: Drive,
        spreadsheetId: String,
        authorEmail: String?,
    ) {
        try {
            if (authorEmail != null) {
                drive
                    .permissions()
                    .create(
                        spreadsheetId,
                        Permission().setType("user").setRole("writer").setEmailAddress(authorEmail),
                    ).setSendNotificationEmail(false)
                    .execute()
                logger.info("Granted writer to $authorEmail on $spreadsheetId")
            }

            drive
                .permissions()
                .create(
                    spreadsheetId,
                    Permission().setType("anyone").setRole("reader"),
                ).execute()
            logger.info("Granted anyone/reader link sharing on $spreadsheetId")
        } catch (e: Exception) {
            logger.warn("Failed to set permissions on $spreadsheetId: ${e.message}")
        }
    }
}
