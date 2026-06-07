package com.example.sheets.export.domain.mapper

import com.example.sheets.export.contract.*
import com.example.sheets.export.domain.i18n.EnumLabels
import com.example.sheets.export.domain.mapper.IndicatorFormulaBuilder.CrossSheetRef
import com.google.api.services.sheets.v4.model.*
import org.springframework.stereotype.Component

@Component
class GoogleRenderMapper {
    data class SheetRenderInstructions(
        val title: String,
        val frozenRows: Int,
        val headerRows: List<RowData>,
        val metaRows: List<RowData>,
        val dataRows: List<RowData>,
        val columnWidths: Map<Int, Int>,
        val validations: List<Request>,
        val formatting: List<Request>,
        val conditionalFormatting: List<Request>,
        val formulas: List<Request>,
        val protections: List<Request>,
        val rowGroups: List<RowGroupSpec>,
        val columnGroups: List<RowGroupSpec>,
        val layout: RowLayout,
        val groupMerges: List<Request>,
        val bindingToColumnIndex: Map<Long, Int>,
        val totalPhysicalColumns: Int,
    )

    data class SpreadsheetCreation(
        val title: String,
        val sheetInstructions: List<SheetRenderInstructions>,
        val authorEmail: String?,
    )

    private sealed class ColSlot {
        data class Real(
            val col: RenderColumn,
        ) : ColSlot()

        data object Separator : ColSlot()

        data class Anchor(
            val group: RenderColumnGroup,
        ) : ColSlot()
    }

    private data class ColumnLayoutResult(
        val bindingToColIdx: Map<Long, Int>,
        val groupAnchorColIdx: Map<Long, Int> = emptyMap(),
        val groupSeparatorColIdx: Map<Long, Int> = emptyMap(),
    )

    private data class ResolvedTemplateColumnGroup(
        val group: RenderColumnGroup,
        val members: List<RenderColumn>,
        val firstColumnOrder: Int,
        val lastColumnOrder: Int,
    )

    private data class TemplateGroupBounds(
        val group: RenderColumnGroup,
        val anchorIndex: Int,
        val startIndex: Int,
        val endIndex: Int,
    )

    private data class StudentGroupBlock(
        val groupId: Long?,
        val groupTitle: String,
        val students: List<RenderRow>,
    )

    private data class StudentRowPositions(
        val studentAbsoluteIndices: List<Int>,
        val groupHeaderRows: List<Pair<Int, String>>,
        val separatorRows: List<Int>,
    )

    private fun computeColumnLayout(sheet: RenderSheet): ColumnLayoutResult {
        val sortedCols = sheet.columns.sortedBy { it.orderNum }
        val btci = mutableMapOf<Long, Int>()
        val gaci = mutableMapOf<Long, Int>()
        val gsci = mutableMapOf<Long, Int>()
        var cursor = 0
        val resolvedGroups = resolvedTemplateColumnGroups(sheet, sortedCols)
        val colIsLeaderOf: Map<Long, ResolvedTemplateColumnGroup> =
            buildMap {
                for (resolved in resolvedGroups) {
                    resolved.members
                        .firstOrNull()
                        ?.let { leader -> put(leader.bindingId, resolved) }
                }
            }

        for (col in sortedCols) {
            colIsLeaderOf[col.bindingId]?.let { resolved ->
                gsci[resolved.group.groupId] = cursor++
                val group = resolved.group
                gaci[group.groupId] = cursor++
            }
            btci[col.bindingId] = cursor++
        }
        return ColumnLayoutResult(btci, gaci, gsci)
    }

    private fun buildAnchorBeforeMap(sheet: RenderSheet): Map<Long, RenderColumnGroup> {
        val sortedCols = sheet.columns.sortedBy { it.orderNum }
        return buildMap {
            for (resolved in resolvedTemplateColumnGroups(sheet, sortedCols)) {
                resolved.members
                    .firstOrNull()
                    ?.let { leader -> put(leader.bindingId, resolved.group) }
            }
        }
    }

    private fun buildSeparatorBeforeBindings(
        sheet: RenderSheet,
        colLayout: ColumnLayoutResult,
    ): Set<Long> {
        if (colLayout.groupSeparatorColIdx.isEmpty()) return emptySet()
        return resolvedTemplateColumnGroups(sheet)
            .filter { it.group.groupId in colLayout.groupSeparatorColIdx }
            .mapNotNull { it.members.firstOrNull()?.bindingId }
            .toSet()
    }

    private fun buildStudentGroupBlocks(sheet: RenderSheet): List<StudentGroupBlock> {
        val studentRows =
            sheet.rows
                .filter { it.rowKind == RowKind.STUDENT }
                .sortedBy { it.rowOrder }
        if (studentRows.all { it.groupId == null }) {
            return listOf(StudentGroupBlock(null, "", studentRows))
        }
        val seenGroups = linkedSetOf<Long?>()
        val byGroup = mutableMapOf<Long?, MutableList<RenderRow>>()
        for (row in studentRows) {
            seenGroups.add(row.groupId)
            byGroup.getOrPut(row.groupId) { mutableListOf() }.add(row)
        }
        return seenGroups.map { gid ->
            val rows = byGroup[gid]!!
            val title =
                rows.first().groupTitle
                    ?: gid?.toString()?.let { "Группа $it" }
                    ?: "Без группы"
            StudentGroupBlock(gid, title, rows)
        }
    }

    private fun computeStudentRowPositions(
        blocks: List<StudentGroupBlock>,
        firstStudentRow: Int,
        rowsPerStudent: Int,
        needsSeparators: Boolean,
        showFirstGroupHeader: Boolean = false,
    ): StudentRowPositions {
        val studentIndices = mutableListOf<Int>()
        val headerRows = mutableListOf<Pair<Int, String>>()
        val sepRows = mutableListOf<Int>()
        var cursor = firstStudentRow

        blocks.forEachIndexed { blockIdx, block ->
            if (blockIdx > 0) {
                if (needsSeparators) sepRows.add(cursor++)
                headerRows.add(cursor++ to block.groupTitle)
            } else if (showFirstGroupHeader) {
                headerRows.add(cursor++ to block.groupTitle)
            }
            for (ignored in block.students) {
                studentIndices.add(cursor)
                cursor += rowsPerStudent
            }
        }
        return StudentRowPositions(studentIndices, headerRows, sepRows)
    }

    private fun nonSystemGroupColumns(
        group: RenderColumnGroup,
        sortedColumns: List<RenderColumn>,
    ): List<RenderColumn> =
        sortedColumns.filter { col ->
            col.bindingId in group.columnBindingIds && col.columnKind != ColumnKind.SYSTEM
        }

    private fun resolvedTemplateColumnGroups(
        sheet: RenderSheet,
        sortedColumns: List<RenderColumn> = sheet.columns.sortedBy { it.orderNum },
    ): List<ResolvedTemplateColumnGroup> {
        if (sheet.groups.isEmpty()) return emptyList()

        val parentGroupIds = sheet.groups.mapNotNull { it.parentGroupId }.toSet()
        val candidates =
            sheet.groups
                .asSequence()
                .filter { group -> group.groupId !in parentGroupIds }
                .mapNotNull { group ->
                    val members = nonSystemGroupColumns(group, sortedColumns)
                    if (members.isEmpty()) return@mapNotNull null
                    ResolvedTemplateColumnGroup(
                        group = group,
                        members = members,
                        firstColumnOrder = members.first().orderNum,
                        lastColumnOrder = members.last().orderNum,
                    )
                }.toList()

        if (candidates.isEmpty()) return emptyList()

        val selected = mutableListOf<ResolvedTemplateColumnGroup>()
        candidates
            .sortedWith(
                compareBy<ResolvedTemplateColumnGroup> {
                    it.lastColumnOrder - it.firstColumnOrder
                }.thenBy { it.group.orderNum }.thenBy { it.firstColumnOrder },
            ).forEach { candidate ->
                val overlapsSelected =
                    selected.any { existing ->
                        candidate.firstColumnOrder <= existing.lastColumnOrder &&
                            candidate.lastColumnOrder >= existing.firstColumnOrder
                    }
                if (!overlapsSelected) selected.add(candidate)
            }

        return selected.sortedWith(
            compareBy<ResolvedTemplateColumnGroup> { it.firstColumnOrder }
                .thenBy { it.group.orderNum },
        )
    }

    fun mapToSpreadsheetCreation(renderPlan: RenderPlan): SpreadsheetCreation {
        data class Prelude(
            val bindingToColumnIndex: Map<Long, Int>,
            val layout: RowLayout,
        )

        val preludes: Map<String, Prelude> =
            renderPlan.sheets.associate { sheet ->
                val btci = computeColumnLayout(sheet).bindingToColIdx
                val layout = computeLayout(sheet, renderPlan.options)
                sheet.title to Prelude(btci, layout)
            }

        val allSheetRefs: Map<Long, CrossSheetRef> =
            renderPlan.sheets
                .flatMap { sheet ->
                    val pre = preludes[sheet.title]!!
                    sheet.columns.mapNotNull { col ->
                        val idx = pre.bindingToColumnIndex[col.bindingId] ?: return@mapNotNull null
                        val ref =
                            CrossSheetRef(
                                sheetTitle = sheet.title,
                                colIndex = idx,
                                layout = pre.layout,
                                columnKind = col.columnKind,
                                gradingMethod = col.gradingMethod,
                                config = col.config,
                            )
                        col.templateColumnId to ref
                    }
                }.toMap()

        val sheetInstructions =
            renderPlan.sheets.map { sheet ->
                mapSheet(sheet, renderPlan.options, allSheetRefs)
            }

        return SpreadsheetCreation(
            title = renderPlan.documentTitle,
            sheetInstructions = sheetInstructions,
            authorEmail = renderPlan.authorEmail,
        )
    }

    private fun computeLayout(
        sheet: RenderSheet,
        options: RenderOptions,
    ): RowLayout {
        val metaRowCount = ColumnConfigMetaRowBuilder(sheet, options).build().rows.size
        val studentCount = sheet.rows.count { it.rowKind == RowKind.STUDENT }
        val attemptRowsPerStudent =
            if (options.attemptLogEnabled) {
                val maxAttempts =
                    sheet.columns
                        .filter { it.attemptLog?.enabled == true }
                        .mapNotNull { it.attemptLog?.maxAttempts }
                        .maxOrNull() ?: 0
                minOf(maxAttempts, options.attemptLogHardCap)
            } else {
                0
            }
        val baseLayout =
            RowLayout(
                titleRows = 1,
                groupRows = if (resolvedTemplateColumnGroups(sheet).isNotEmpty()) 1 else 0,
                paramValuesRows = 1,
                metaRows = metaRowCount,
                attemptRowsPerStudent = attemptRowsPerStudent,
                studentCount = studentCount,
            )
        val blocks = buildStudentGroupBlocks(sheet)
        val hasNamedGroups = blocks.any { it.groupId != null }
        val multipleGroups = blocks.size > 1
        if (!hasNamedGroups) return baseLayout
        val positions =
            computeStudentRowPositions(
                blocks = blocks,
                firstStudentRow = baseLayout.firstStudentRow,
                rowsPerStudent = baseLayout.rowsPerStudent,
                needsSeparators = multipleGroups,
                showFirstGroupHeader = !multipleGroups,
            )
        return baseLayout.copy(studentAbsoluteIndicesMap = positions.studentAbsoluteIndices)
    }

    fun mapSheet(
        sheet: RenderSheet,
        options: RenderOptions = RenderOptions(),
        allSheetRefs: Map<Long, CrossSheetRef> = emptyMap(),
    ): SheetRenderInstructions {
        val colLayout = computeColumnLayout(sheet)
        val bindingToColumnIndex = colLayout.bindingToColIdx
        val totalPhysicalColumns =
            sheet.columns.size +
                colLayout.groupAnchorColIdx.size +
                colLayout.groupSeparatorColIdx.size

        val metaBuilder = ColumnConfigMetaRowBuilder(sheet, options)
        val metaBlock = metaBuilder.build()
        val metaRowCount = metaBlock.rows.size
        val studentRows = sheet.rows.filter { it.rowKind == RowKind.STUDENT }
        val studentCount = studentRows.size

        val attemptRowsPerStudent =
            if (options.attemptLogEnabled) {
                val maxAttempts =
                    sheet.columns
                        .filter { it.attemptLog?.enabled == true }
                        .mapNotNull { it.attemptLog?.maxAttempts }
                        .maxOrNull() ?: 0
                minOf(maxAttempts, options.attemptLogHardCap)
            } else {
                0
            }

        val templateGroups = resolvedTemplateColumnGroups(sheet)

        val baseLayout =
            RowLayout(
                titleRows = 1,
                groupRows = if (templateGroups.isNotEmpty()) 1 else 0,
                paramValuesRows = 1,
                metaRows = metaRowCount,
                attemptRowsPerStudent = attemptRowsPerStudent,
                studentCount = studentCount,
            )

        val groupBlocks = buildStudentGroupBlocks(sheet)
        val hasNamedGroups = groupBlocks.any { it.groupId != null }
        val multipleGroups = groupBlocks.size > 1
        val showFirstGroupHeader = hasNamedGroups
        val studentRowPositions: StudentRowPositions? =
            if (hasNamedGroups) {
                computeStudentRowPositions(
                    blocks = groupBlocks,
                    firstStudentRow = baseLayout.firstStudentRow,
                    rowsPerStudent = baseLayout.rowsPerStudent,
                    needsSeparators = multipleGroups,
                    showFirstGroupHeader = showFirstGroupHeader,
                )
            } else {
                null
            }
        val layout =
            if (studentRowPositions != null) {
                baseLayout.copy(studentAbsoluteIndicesMap = studentRowPositions.studentAbsoluteIndices)
            } else {
                baseLayout
            }

        val columnWidths =
            buildMap {
                sheet.columns.filter { it.width != null }.forEach { col ->
                    bindingToColumnIndex[col.bindingId]?.let { idx -> put(idx, col.width ?: 100) }
                }
                colLayout.groupAnchorColIdx.values.forEach { idx -> put(idx, 20) }
                colLayout.groupSeparatorColIdx.values.forEach { idx -> put(idx, 20) }
            }

        val headerRows = buildHeaderRows(sheet, colLayout)
        val dataRows = buildDataRows(sheet, bindingToColumnIndex, layout, colLayout)
        val validations = buildValidations(sheet, bindingToColumnIndex, layout, colLayout)
        val formatting = buildFormatting(sheet, bindingToColumnIndex, layout) + buildGlobalBorders(layout, totalPhysicalColumns)
        val conditionalFormatting = buildConditionalFormatting(sheet, bindingToColumnIndex, layout)
        val attemptFormulas = AttemptFormulaBuilder.buildAttemptAggFormulas(sheet, bindingToColumnIndex, layout)
        val indicatorFormulas =
            IndicatorFormulaBuilder.buildIndicatorFormulas(sheet, bindingToColumnIndex, layout, allSheetRefs)
        val formulas = buildFormulas(sheet, bindingToColumnIndex, layout) + attemptFormulas + indicatorFormulas
        val protections = buildProtections(sheet, bindingToColumnIndex, layout, totalPhysicalColumns, colLayout, studentRowPositions)
        val groupMerges = buildGroupMerges(sheet, bindingToColumnIndex, colLayout)

        val templateBounds: List<TemplateGroupBounds> =
            templateGroups
                .mapNotNull { resolved ->
                    val group = resolved.group
                    val anchorIdx = colLayout.groupAnchorColIdx[group.groupId] ?: return@mapNotNull null
                    val memberBindingIds = resolved.members.map { it.bindingId }
                    val lastRealIdx =
                        memberBindingIds
                            .mapNotNull { bindingToColumnIndex[it] }
                            .maxOrNull() ?: return@mapNotNull null
                    TemplateGroupBounds(
                        group = group,
                        anchorIndex = anchorIdx,
                        startIndex = anchorIdx + 1,
                        endIndex = lastRealIdx + 1,
                    )
                }.sortedBy { it.startIndex }
        val templateColGroups: List<RowGroupSpec> =
            templateBounds.map { bounds ->
                RowGroupSpec(
                    startIndex = bounds.startIndex,
                    endIndex = bounds.endIndex,
                    collapsed = false,
                )
            }
        val columnGroups = templateColGroups.sortedBy { it.startIndex }

        val rowGroups = mutableListOf<RowGroupSpec>()
        if (metaRowCount > 0) {
            rowGroups.add(
                RowGroupSpec(
                    startIndex = layout.firstStudentRow - metaRowCount,
                    endIndex = layout.firstStudentRow,
                    collapsed = true,
                ),
            )
        }
        if (multipleGroups) {
            var studentGlobalIdx = 0
            groupBlocks.forEach { block ->
                if (block.students.isNotEmpty()) {
                    val firstAbsIdx = layout.studentAbsoluteIndex(studentGlobalIdx)
                    val lastAbsIdx =
                        layout.studentAbsoluteIndex(
                            studentGlobalIdx + block.students.size - 1,
                        ) + layout.rowsPerStudent
                    rowGroups.add(
                        RowGroupSpec(
                            startIndex = firstAbsIdx,
                            endIndex = lastAbsIdx,
                            collapsed = false,
                        ),
                    )
                }
                studentGlobalIdx += block.students.size
            }
        }
        if (layout.attemptRowsPerStudent > 0) {
            studentRows.sortedBy { it.rowOrder }.forEachIndexed { i, _ ->
                val svodny = layout.studentAbsoluteIndex(i)
                rowGroups.add(RowGroupSpec(svodny + 1, svodny + layout.rowsPerStudent, collapsed = true))
            }
        }

        return SheetRenderInstructions(
            title = sheet.title,
            frozenRows = layout.frozenRows,
            headerRows = headerRows,
            metaRows = metaBlock.rows,
            dataRows = dataRows,
            columnWidths = columnWidths,
            validations = validations,
            formatting = formatting,
            conditionalFormatting = conditionalFormatting,
            formulas = formulas,
            protections = protections,
            rowGroups = rowGroups,
            columnGroups = columnGroups,
            layout = layout,
            groupMerges = groupMerges,
            bindingToColumnIndex = bindingToColumnIndex,
            totalPhysicalColumns = totalPhysicalColumns,
        )
    }

    private fun buildHeaderRows(
        sheet: RenderSheet,
        colLayout: ColumnLayoutResult,
    ): List<RowData> {
        val sortedColumns = sheet.columns.sortedBy { it.orderNum }
        val anchorBeforeMap = buildAnchorBeforeMap(sheet)
        val separatorBeforeBindings = buildSeparatorBeforeBindings(sheet, colLayout)
        val slots: List<ColSlot> =
            buildList {
                for (col in sortedColumns) {
                    if (col.bindingId in separatorBeforeBindings) add(ColSlot.Separator)
                    anchorBeforeMap[col.bindingId]?.let { add(ColSlot.Anchor(it)) }
                    add(ColSlot.Real(col))
                }
            }
        val groupRow =
            if (resolvedTemplateColumnGroups(sheet, sortedColumns).isNotEmpty()) {
                RowData().setValues(
                    slots.map { slot ->
                        when (slot) {
                            ColSlot.Separator -> {
                                CellData()
                                    .setUserEnteredValue(ExtendedValue().setStringValue(""))
                                    .setUserEnteredFormat(buildGroupSeparatorFormat())
                            }

                            is ColSlot.Anchor -> {
                                CellData()
                                    .setUserEnteredValue(ExtendedValue().setStringValue(slot.group.title))
                                    .setUserEnteredFormat(buildGroupHeaderFormat())
                            }

                            is ColSlot.Real -> {
                                CellData()
                                    .setUserEnteredValue(ExtendedValue().setStringValue(""))
                                    .setUserEnteredFormat(buildGroupHeaderFormat())
                            }
                        }
                    },
                )
            } else {
                null
            }

        val titleRow =
            RowData().setValues(
                slots.map { slot ->
                    when (slot) {
                        ColSlot.Separator -> {
                            CellData()
                                .setUserEnteredFormat(buildGroupSeparatorFormat())
                        }

                        is ColSlot.Anchor -> {
                            CellData()
                                .setUserEnteredFormat(buildGroupAnchorHeaderFormat())
                        }

                        is ColSlot.Real -> {
                            val col = slot.col
                            val titleText = col.title
                            CellData()
                                .setUserEnteredValue(ExtendedValue().setStringValue(titleText))
                                .setUserEnteredFormat(buildHeaderFormat())
                                .apply { buildColumnNote(col)?.let { setNote(it) } }
                        }
                    }
                },
            )

        val paramValuesRow =
            RowData().setValues(
                slots.map { slot ->
                    when (slot) {
                        ColSlot.Separator -> {
                            CellData()
                                .setUserEnteredFormat(buildGroupSeparatorFormat())
                        }

                        is ColSlot.Anchor -> {
                            CellData()
                                .setUserEnteredFormat(buildParamValuesMainColFormat())
                        }

                        is ColSlot.Real -> {
                            CellData()
                                .setUserEnteredFormat(buildParamValuesMainColFormat())
                        }
                    }
                },
            )

        return listOfNotNull(groupRow, titleRow, paramValuesRow)
    }

    private fun buildDataRows(
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
        layout: RowLayout,
        colLayout: ColumnLayoutResult,
    ): List<RowData> {
        val sortedCols = sheet.columns.sortedBy { it.orderNum }
        val anchorBeforeMap = buildAnchorBeforeMap(sheet)
        val separatorBeforeBindings = buildSeparatorBeforeBindings(sheet, colLayout)

        data class DataSlot(
            val realCol: RenderColumn?,
            val isAnchor: Boolean = false,
            val isSeparator: Boolean = false,
        )
        val slots: List<DataSlot> =
            buildList {
                for (col in sortedCols) {
                    if (col.bindingId in separatorBeforeBindings) {
                        add(DataSlot(realCol = null, isSeparator = true))
                    }
                    if (anchorBeforeMap.containsKey(col.bindingId)) {
                        add(DataSlot(realCol = null, isAnchor = true))
                    }
                    add(DataSlot(realCol = col))
                }
            }

        val blocks = buildStudentGroupBlocks(sheet)
        val hasNamedGroups = blocks.any { it.groupId != null }
        val multipleGroups = blocks.size > 1
        val showFirstGroupHeader = hasNamedGroups
        val needsSeparators = multipleGroups

        val slotTemplate =
            sortedCols
                .firstOrNull { it.attemptLog?.enabled == true }
                ?.attemptLog
                ?.slotLabelTemplate ?: "Итерация {n}"

        val groupHeaderBg = Color().setRed(0.82f).setGreen(0.93f).setBlue(0.82f)

        fun buildGroupHeaderRow(title: String): RowData =
            RowData().setValues(
                slots.map { slot ->
                    when {
                        slot.isSeparator -> {
                            CellData().setUserEnteredFormat(buildGroupSeparatorFormat())
                        }

                        slot.isAnchor -> {
                            CellData().setUserEnteredFormat(CellFormat().setBackgroundColor(groupHeaderBg).setBorders(buildBlackBorder()))
                        }

                        else -> {
                            val col = slot.realCol!!
                            if (col.columnKind == ColumnKind.SYSTEM) {
                                CellData()
                                    .setUserEnteredValue(ExtendedValue().setStringValue(title))
                                    .setUserEnteredFormat(
                                        CellFormat()
                                            .setBackgroundColor(groupHeaderBg)
                                            .setTextFormat(TextFormat().setBold(true).setFontSize(10))
                                            .setVerticalAlignment("MIDDLE")
                                            .setHorizontalAlignment("LEFT")
                                            .setBorders(buildBlackBorder()),
                                    )
                            } else {
                                CellData().setUserEnteredFormat(
                                    CellFormat().setBackgroundColor(groupHeaderBg).setBorders(buildBlackBorder()),
                                )
                            }
                        }
                    }
                },
            )

        val studentGroupSepFmt =
            CellFormat()
                .setBackgroundColor(Color().setRed(0.91f).setGreen(0.91f).setBlue(0.91f))
                .setBorders(buildBorder())

        fun buildStudentGroupSeparatorRow(): RowData =
            RowData().setValues(slots.map { CellData().setUserEnteredFormat(studentGroupSepFmt) })

        return buildList {
            blocks.forEachIndexed { blockIdx, block ->
                val isFirstBlock = blockIdx == 0
                if (!isFirstBlock) {
                    if (needsSeparators) add(buildStudentGroupSeparatorRow())
                    add(buildGroupHeaderRow(block.groupTitle))
                } else if (showFirstGroupHeader) {
                    add(buildGroupHeaderRow(block.groupTitle))
                }

                block.students.forEach { row ->
                    val rowCells = sheet.cells.filter { it.rowId == row.rowId }
                    add(
                        RowData().setValues(
                            slots.map { slot ->
                                when {
                                    slot.isSeparator -> {
                                        buildGroupSeparatorDataCell()
                                    }

                                    slot.isAnchor -> {
                                        buildGroupAnchorDataCell()
                                    }

                                    else -> {
                                        val col = slot.realCol!!
                                        val cell = rowCells.find { it.columnBindingId == col.bindingId }
                                        if (col.columnKind == ColumnKind.SYSTEM) {
                                            buildSystemCellData(row, col, cell)
                                        } else {
                                            mapCellToCellData(cell, col)
                                        }
                                    }
                                }
                            },
                        ),
                    )

                    if (layout.attemptRowsPerStudent > 0) {
                        for (n in 1..layout.attemptRowsPerStudent) {
                            val label = slotTemplate.replace("{n}", n.toString())
                            add(
                                RowData().setValues(
                                    slots.map { slot ->
                                        when {
                                            slot.isSeparator -> {
                                                buildGroupSeparatorDataCell()
                                            }

                                            slot.isAnchor -> {
                                                buildGroupAnchorDataCell()
                                            }

                                            else -> {
                                                val col = slot.realCol!!
                                                val colIdx = bindingToColumnIndex[col.bindingId] ?: Int.MAX_VALUE
                                                when {
                                                    colIdx == 0 -> {
                                                        buildAttemptLabelCell(label)
                                                    }

                                                    col.attemptLog?.enabled == true &&
                                                        n <= (col.attemptLog?.maxAttempts ?: 0) -> {
                                                        val existingCell =
                                                            row.attempts
                                                                .find { it.attemptIndex == n }
                                                                ?.cells
                                                                ?.find { it.columnBindingId == col.bindingId }
                                                        if (existingCell != null) {
                                                            buildPrefilledAttemptCell(existingCell, col)
                                                        } else {
                                                            buildAttemptSlotCell()
                                                        }
                                                    }

                                                    col.attemptLog?.enabled == true -> {
                                                        buildAttemptLockedCell()
                                                    }

                                                    else -> {
                                                        buildAttemptLockedCell()
                                                    }
                                                }
                                            }
                                        }
                                    },
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun buildSystemCellData(
        row: RenderRow,
        col: RenderColumn,
        cell: RenderCell?,
    ): CellData {
        val text = if (!cell?.valueText.isNullOrBlank()) cell!!.valueText!! else row.displayLabel
        return CellData()
            .setUserEnteredValue(ExtendedValue().setStringValue(text))
            .setUserEnteredFormat(
                CellFormat()
                    .setHorizontalAlignment("LEFT")
                    .setVerticalAlignment("MIDDLE")
                    .setTextFormat(TextFormat().setBold(false))
                    .setBorders(buildBorder()),
            )
    }

    private fun buildAttemptLabelCell(label: String): CellData =
        CellData()
            .setUserEnteredValue(ExtendedValue().setStringValue(label))
            .setUserEnteredFormat(
                CellFormat()
                    .setBackgroundColor(Color().setRed(0.96f).setGreen(0.97f).setBlue(0.99f))
                    .setTextFormat(TextFormat().setItalic(true).setFontSize(9))
                    .setBorders(buildBorder()),
            )

    private fun buildAttemptSlotCell(): CellData =
        CellData()
            .setUserEnteredValue(ExtendedValue().setStringValue(""))
            .setUserEnteredFormat(
                CellFormat()
                    .setBackgroundColor(Color().setRed(0.98f).setGreen(0.99f).setBlue(1.0f))
                    .setHorizontalAlignment("CENTER")
                    .setBorders(buildBorder()),
            )

    private fun buildAttemptLockedCell(): CellData =
        CellData()
            .setUserEnteredValue(ExtendedValue().setStringValue("—"))
            .setUserEnteredFormat(
                CellFormat()
                    .setBackgroundColor(Color().setRed(0.94f).setGreen(0.94f).setBlue(0.94f))
                    .setTextFormat(
                        TextFormat().setForegroundColor(Color().setRed(0.7f).setGreen(0.7f).setBlue(0.7f)),
                    ).setBorders(buildBorder()),
            )

    private fun buildPrefilledAttemptCell(
        cell: RenderAttemptCell,
        column: RenderColumn,
    ): CellData {
        val format =
            CellFormat()
                .setBackgroundColor(Color().setRed(0.98f).setGreen(0.99f).setBlue(1.0f))
                .setHorizontalAlignment("CENTER")
                .setBorders(buildBorder())
        when (column.gradingMethod) {
            GradingMethod.PERCENTAGE -> {
                format.setNumberFormat(NumberFormat().setType("PERCENT").setPattern("0.0%"))
            }

            GradingMethod.HUNDRED_POINT, GradingMethod.POINTS, GradingMethod.FIVE_POINT -> {
                format.setNumberFormat(NumberFormat().setType("NUMBER").setPattern("0.##"))
            }

            else -> {}
        }
        val value =
            when {
                cell.valueText != null -> ExtendedValue().setStringValue(cell.valueText)
                cell.valueNumber != null -> ExtendedValue().setNumberValue(cell.valueNumber)
                cell.valueBoolean != null -> ExtendedValue().setBoolValue(cell.valueBoolean)
                cell.valueDate != null -> ExtendedValue().setNumberValue(dateToSerial(cell.valueDate))
                else -> ExtendedValue().setStringValue("")
            }
        return CellData().setUserEnteredValue(value).setUserEnteredFormat(format)
    }

    private fun buildGroupAnchorDataCell(): CellData =
        CellData()
            .setUserEnteredFormat(
                CellFormat()
                    .setBackgroundColor(Color().setRed(0.78f).setGreen(0.86f).setBlue(0.94f))
                    .setBorders(buildBorder()),
            )

    private fun buildGroupSeparatorDataCell(): CellData =
        CellData()
            .setUserEnteredFormat(buildGroupSeparatorFormat())

    private fun mapCellToCellData(
        cell: RenderCell?,
        column: RenderColumn,
    ): CellData {
        val format = buildCellFormat(column)
        val value =
            when {
                cell?.valueText != null -> ExtendedValue().setStringValue(cell.valueText)
                cell?.valueNumber != null -> ExtendedValue().setNumberValue(cell.valueNumber)
                cell?.valueBoolean != null -> ExtendedValue().setBoolValue(cell.valueBoolean)
                cell?.valueDate != null -> ExtendedValue().setNumberValue(dateToSerial(cell.valueDate))
                else -> ExtendedValue().setStringValue("")
            }
        val cellData = CellData().setUserEnteredValue(value).setUserEnteredFormat(format)
        if (cell?.valueDate != null) {
            cellData.effectiveValue = ExtendedValue().setNumberValue(dateToSerial(cell.valueDate))
        }
        return cellData
    }

    private fun dateToSerial(date: java.time.LocalDate): Double {
        val epoch = java.time.LocalDate.of(1899, 12, 30)
        return (date.toEpochDay() - epoch.toEpochDay()).toDouble()
    }

    private fun buildColumnNote(col: RenderColumn): String? {
        val parts = mutableListOf<String>()
        col.config["controlType"]
            ?.toString()
            ?.let { EnumLabels.resolve("controlType", it) }
            ?.let { parts.add("Тип: $it") }
        col.config["lessonType"]
            ?.toString()
            ?.let { EnumLabels.resolve("lessonType", it) }
            ?.let { parts.add("Тип занятия: $it") }
        col.config["format"]
            ?.toString()
            ?.let { EnumLabels.resolve("lessonFormat", it) }
            ?.let { parts.add("Формат: $it") }
        col.config["topic"]
            ?.toString()
            ?.takeIf { it.isNotBlank() }
            ?.let { parts.add("Тема: $it") }
        col.config["date"]
            ?.toString()
            ?.takeIf { it.isNotBlank() }
            ?.let { parts.add("Дата: $it") }
        (col.gradingMethod?.name ?: col.config["gradingMethod"]?.toString())
            ?.takeIf { it.isNotBlank() }
            ?.let { EnumLabels.resolve("gradingMethod", it) }
            ?.let { parts.add("Шкала: $it") }
        col.config["maxScore"]?.let { v -> formatNumber(v)?.let { parts.add("Макс. балл: $it") } }
        col.config["minScore"]?.let { v -> formatNumber(v)?.let { parts.add("Мин. балл: $it") } }
        col.config["weight"]?.let { v ->
            val n = toDoubleOrNull(v) ?: return@let
            if (n != 0.0) formatNumber(v)?.let { parts.add("Вес: $it%") }
        }
        col.config["deadline"]
            ?.toString()
            ?.takeIf { it.isNotBlank() }
            ?.let { parts.add("Срок: $it") }
        if (col.config["required"] == true) parts.add("Обязательный")
        col.config["indicatorType"]
            ?.toString()
            ?.let { EnumLabels.resolve("indicatorType", it) }
            ?.let { parts.add("Показатель: $it") }
        col.config["aggregationType"]
            ?.toString()
            ?.let { EnumLabels.resolve("aggregationType", it) }
            ?.let { parts.add("Агрегация: $it") }
        col.config["admissionRule"]
            ?.toString()
            ?.let { EnumLabels.resolve("admissionRule", it) }
            ?.let { parts.add("Правило допуска: $it") }
        col.config["threshold"]?.let { v -> formatNumber(v)?.let { parts.add("Порог: $it") } }
        return parts.joinToString("\n").takeIf { it.isNotBlank() }
    }

    fun buildGroupMerges(
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
    ): List<Request> = buildGroupMergesInternal(sheet, bindingToColumnIndex, null)

    private fun buildGroupMerges(
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
        colLayout: ColumnLayoutResult,
    ): List<Request> = buildGroupMergesInternal(sheet, bindingToColumnIndex, colLayout)

    private fun buildGroupMergesInternal(
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
        colLayout: ColumnLayoutResult?,
    ): List<Request> {
        val sortedCols = sheet.columns.sortedBy { it.orderNum }
        val groups =
            colLayout
                ?.let { resolvedTemplateColumnGroups(sheet, sortedCols) }
                ?: sheet.groups.mapNotNull { group ->
                    val members = nonSystemGroupColumns(group, sortedCols)
                    if (members.isEmpty()) return@mapNotNull null
                    ResolvedTemplateColumnGroup(
                        group = group,
                        members = members,
                        firstColumnOrder = members.first().orderNum,
                        lastColumnOrder = members.last().orderNum,
                    )
                }
        if (groups.isEmpty()) return emptyList()
        return groups.mapNotNull { resolved ->
            val group = resolved.group
            val memberBindingIds = resolved.members.map { it.bindingId }
            val cols = memberBindingIds.mapNotNull { bindingToColumnIndex[it] }.sorted()
            val anchorIdx = colLayout?.groupAnchorColIdx?.get(group.groupId)
            if (anchorIdx == null && cols.size < 2) return@mapNotNull null
            val mergeStart = anchorIdx ?: cols.first()
            val extendedEnd = (cols.lastOrNull() ?: return@mapNotNull null) + 1
            Request().setMergeCells(
                MergeCellsRequest()
                    .setRange(
                        GridRange()
                            .setStartRowIndex(0)
                            .setEndRowIndex(1)
                            .setStartColumnIndex(mergeStart)
                            .setEndColumnIndex(extendedEnd),
                    ).setMergeType("MERGE_ALL"),
            )
        }
    }

    private fun buildValidations(
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
        layout: RowLayout,
        colLayout: ColumnLayoutResult = ColumnLayoutResult(emptyMap(), emptyMap()),
    ): List<Request> {
        val requests = mutableListOf<Request>()

        val validationsByBinding = sheet.validations.associateBy { it.columnBindingId }
        val effectiveValidations =
            sheet.validations +
                sheet.columns
                    .filter { col -> col.bindingId !in validationsByBinding }
                    .mapNotNull { col -> fallbackValidation(col) }

        val studentRanges = studentRowRanges(layout)
        effectiveValidations.forEach { validation ->
            val colIndex = bindingToColumnIndex[validation.columnBindingId] ?: return@forEach
            if (sheet.rows.none { it.rowKind == RowKind.STUDENT }) return@forEach
            val rule = mapValidation(validation) ?: return@forEach
            for ((rowStart, rowEnd) in studentRanges) {
                requests.add(
                    Request().setSetDataValidation(
                        SetDataValidationRequest()
                            .setRange(
                                GridRange()
                                    .setStartRowIndex(rowStart)
                                    .setEndRowIndex(rowEnd)
                                    .setStartColumnIndex(colIndex)
                                    .setEndColumnIndex(colIndex + 1),
                            ).setRule(rule),
                    ),
                )
            }
        }

        return requests
    }

    private fun fallbackValidation(col: RenderColumn): RenderValidation? {
        if (!col.editable) return null
        return when (col.columnKind) {
            ColumnKind.CONTROL -> controlFallbackValidation(col)
            ColumnKind.LESSON -> lessonFallbackValidation(col)
            else -> null
        }
    }

    private fun controlFallbackValidation(col: RenderColumn): RenderValidation? {
        val required = col.config["required"] == true
        return when (col.gradingMethod) {
            GradingMethod.PASS_FAIL -> {
                RenderValidation(
                    columnBindingId = col.bindingId,
                    inputType = InputType.DROPDOWN,
                    editable = true,
                    required = required,
                    minValue = null,
                    maxValue = null,
                    defaultValue = null,
                    errorMessage = null,
                    options =
                        listOf(
                            EnumOption("Зачтено", "Зачтено", color = "#E6F4EA", textColor = "#137333"),
                            EnumOption("Не зачтено", "Не зачтено", color = "#FCE8E6", textColor = "#B31412"),
                        ),
                )
            }

            GradingMethod.FIVE_POINT -> {
                RenderValidation(
                    columnBindingId = col.bindingId,
                    inputType = InputType.NUMBER,
                    editable = true,
                    required = required,
                    minValue = 2.0,
                    maxValue = 5.0,
                    defaultValue = null,
                    errorMessage = null,
                )
            }

            GradingMethod.POINTS, GradingMethod.HUNDRED_POINT, GradingMethod.PERCENTAGE -> {
                RenderValidation(
                    columnBindingId = col.bindingId,
                    inputType = InputType.NUMBER,
                    editable = true,
                    required = required,
                    minValue = col.config["minScore"]?.let { toDoubleOrNull(it) } ?: 0.0,
                    maxValue =
                        col.config["maxScore"]?.let { toDoubleOrNull(it) }
                            ?: if (col.gradingMethod == GradingMethod.HUNDRED_POINT) 100.0 else null,
                    defaultValue = null,
                    errorMessage = null,
                )
            }

            GradingMethod.LETTER -> {
                RenderValidation(
                    columnBindingId = col.bindingId,
                    inputType = InputType.DROPDOWN,
                    editable = true,
                    required = required,
                    minValue = null,
                    maxValue = null,
                    defaultValue = null,
                    errorMessage = null,
                    options =
                        listOf("A", "B", "C", "D", "E", "F").map { grade ->
                            EnumOption(grade, grade)
                        },
                )
            }

            null -> {
                null
            }
        }
    }

    private fun lessonFallbackValidation(col: RenderColumn): RenderValidation =
        RenderValidation(
            columnBindingId = col.bindingId,
            inputType = InputType.DROPDOWN,
            editable = true,
            required = false,
            minValue = null,
            maxValue = null,
            defaultValue = null,
            errorMessage = null,
            options =
                listOf(
                    EnumOption("PRESENT", "Присутствовал", color = "#E6F4EA", textColor = "#137333"),
                    EnumOption("ABSENT", "Отсутствовал", color = "#FCE8E6", textColor = "#B31412"),
                    EnumOption("EXCUSED", "По уваж. причине", color = "#FEF7E0", textColor = "#B06000"),
                    EnumOption("LATE", "Опоздал", color = "#E8F0FE", textColor = "#1967D2"),
                ),
        )

    private fun Double.toConditionString(): String =
        if (this == kotlin.math.floor(this) && !this.isInfinite()) toLong().toString() else toString().replace('.', ',')

    private fun mapValidation(validation: RenderValidation): DataValidationRule? {
        val condition =
            when (validation.inputType) {
                InputType.NUMBER -> {
                    numericValidationCondition(validation)
                }

                InputType.TEXT -> {
                    if (validation.required) {
                        BooleanCondition().setType("NOT_BLANK")
                    } else {
                        null
                    }
                }

                InputType.DROPDOWN, InputType.MULTI_SELECT -> {
                    if (validation.options.isEmpty()) return null
                    BooleanCondition()
                        .setType("ONE_OF_LIST")
                        .setValues(
                            validation.options.map { opt ->
                                ConditionValue().setUserEnteredValue(opt.label.ifBlank { opt.value })
                            },
                        )
                }

                InputType.CHECKBOX -> {
                    BooleanCondition().setType("BOOLEAN")
                }

                InputType.DATE_PICKER -> {
                    BooleanCondition().setType("DATE_IS_VALID")
                }
            }
        return condition?.let {
            DataValidationRule()
                .setCondition(it)
                .setShowCustomUi(
                    validation.inputType in setOf(InputType.DROPDOWN, InputType.MULTI_SELECT, InputType.CHECKBOX, InputType.DATE_PICKER),
                ).setStrict(validation.inputType != InputType.CHECKBOX)
                .setInputMessage(validation.errorMessage ?: defaultValidationMessage(validation))
        }
    }

    private fun numericValidationCondition(validation: RenderValidation): BooleanCondition? {
        val min = validation.minValue?.toConditionString()
        val max = validation.maxValue?.toConditionString()
        return when {
            min != null && max != null -> {
                BooleanCondition()
                    .setType("NUMBER_BETWEEN")
                    .setValues(
                        listOf(
                            ConditionValue().setUserEnteredValue(min),
                            ConditionValue().setUserEnteredValue(max),
                        ),
                    )
            }

            min != null -> {
                BooleanCondition()
                    .setType("NUMBER_GREATER_THAN_EQ")
                    .setValues(listOf(ConditionValue().setUserEnteredValue(min)))
            }

            max != null -> {
                BooleanCondition()
                    .setType("NUMBER_LESS_THAN_EQ")
                    .setValues(listOf(ConditionValue().setUserEnteredValue(max)))
            }

            validation.required -> {
                BooleanCondition().setType("NOT_BLANK")
            }

            else -> {
                null
            }
        }
    }

    private fun defaultValidationMessage(validation: RenderValidation): String? {
        val requiredPart = if (validation.required) " Обязательное поле." else ""
        return when (validation.inputType) {
            InputType.DROPDOWN, InputType.MULTI_SELECT -> {
                "Выберите значение из списка.$requiredPart"
            }

            InputType.CHECKBOX -> {
                "Отметьте флажок.$requiredPart"
            }

            InputType.DATE_PICKER -> {
                "Выберите дату.$requiredPart"
            }

            InputType.NUMBER -> {
                val min = validation.minValue?.toConditionString()
                val max = validation.maxValue?.toConditionString()
                when {
                    min != null && max != null -> "Введите число от $min до $max.$requiredPart"
                    min != null -> "Введите число не меньше $min.$requiredPart"
                    max != null -> "Введите число не больше $max.$requiredPart"
                    else -> "Введите число.$requiredPart"
                }
            }

            InputType.TEXT -> {
                if (validation.required) "Введите значение. Обязательное поле." else null
            }
        }
    }

    private fun buildFormatting(
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
        layout: RowLayout,
    ): List<Request> {
        val firstStudentRow = layout.firstStudentRow
        val studentRanges = studentRowRanges(layout)
        return sheet.formatting.flatMap { fmt ->
            val colIndex = bindingToColumnIndex[fmt.columnBindingId] ?: return@flatMap emptyList()
            if (sheet.rows.none { it.rowKind == RowKind.STUDENT }) return@flatMap emptyList()
            val cellData = CellData().setUserEnteredFormat(mapFormat(fmt))
            when (fmt.scope) {
                FormatScope.HEADER -> {
                    listOf(
                        Request().setRepeatCell(
                            RepeatCellRequest()
                                .setRange(
                                    GridRange()
                                        .setStartRowIndex(0)
                                        .setEndRowIndex(firstStudentRow)
                                        .setStartColumnIndex(colIndex)
                                        .setEndColumnIndex(colIndex + 1),
                                ).setCell(cellData)
                                .setFields("userEnteredFormat"),
                        ),
                    )
                }

                FormatScope.ALL -> {
                    listOf(
                        Request().setRepeatCell(
                            RepeatCellRequest()
                                .setRange(
                                    GridRange()
                                        .setStartRowIndex(0)
                                        .setEndRowIndex(layout.lastContentRow)
                                        .setStartColumnIndex(colIndex)
                                        .setEndColumnIndex(colIndex + 1),
                                ).setCell(cellData)
                                .setFields("userEnteredFormat"),
                        ),
                    )
                }

                FormatScope.DATA -> {
                    studentRanges.map { (rowStart, rowEnd) ->
                        Request().setRepeatCell(
                            RepeatCellRequest()
                                .setRange(
                                    GridRange()
                                        .setStartRowIndex(rowStart)
                                        .setEndRowIndex(rowEnd)
                                        .setStartColumnIndex(colIndex)
                                        .setEndColumnIndex(colIndex + 1),
                                ).setCell(cellData)
                                .setFields("userEnteredFormat"),
                        )
                    }
                }
            }
        }
    }

    private fun buildGlobalBorders(
        layout: RowLayout,
        totalPhysicalColumns: Int,
    ): List<Request> {
        if (totalPhysicalColumns <= 0 || layout.lastContentRow <= 0) return emptyList()
        return listOf(
            Request().setRepeatCell(
                RepeatCellRequest()
                    .setRange(
                        GridRange()
                            .setStartRowIndex(0)
                            .setEndRowIndex(layout.lastContentRow)
                            .setStartColumnIndex(0)
                            .setEndColumnIndex(totalPhysicalColumns),
                    ).setCell(CellData().setUserEnteredFormat(CellFormat().setBorders(buildBorder())))
                    .setFields("userEnteredFormat.borders"),
            ),
        )
    }

    private fun mapFormat(fmt: RenderFormatting): CellFormat {
        val textFormat = TextFormat()
        var hasTextFormat = false
        fmt.textColor?.let {
            textFormat.setForegroundColor(parseColor(it))
            hasTextFormat = true
        }
        fmt.bold?.let {
            textFormat.setBold(it)
            hasTextFormat = true
        }
        fmt.italic?.let {
            textFormat.setItalic(it)
            hasTextFormat = true
        }
        fmt.fontFamily?.let {
            textFormat.setFontFamily(it)
            hasTextFormat = true
        }
        fmt.fontSize?.let {
            textFormat.setFontSize(it.toInt())
            hasTextFormat = true
        }
        val formatBuilder = CellFormat()
        if (hasTextFormat) formatBuilder.setTextFormat(textFormat)
        fmt.backgroundColor?.let { formatBuilder.setBackgroundColor(parseColor(it)) }
        fmt.horizontalAlign?.let { formatBuilder.setHorizontalAlignment(it.name) }
        fmt.verticalAlign?.let { formatBuilder.setVerticalAlignment(it.name) }
        fmt.wrapText?.let { formatBuilder.setWrapStrategy(if (it) "WRAP" else "OVERFLOW_CELL") }
        fmt.dateFormat?.let { formatBuilder.setNumberFormat(NumberFormat().setType("DATE").setPattern(it)) }
        return formatBuilder
    }

    private fun buildConditionalFormatting(
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
        layout: RowLayout,
    ): List<Request> {
        val firstStudentRow = layout.firstStudentRow
        val dataRows = sheet.rows.filter { it.rowKind == RowKind.STUDENT }
        val requests = mutableListOf<Request>()

        val conditionalByBinding = sheet.conditionalFormatting.groupBy { it.columnBindingId }
        val effectiveConditionalFormatting =
            sheet.conditionalFormatting +
                sheet.columns
                    .filter { col -> col.bindingId !in conditionalByBinding }
                    .flatMap { col -> fallbackConditionalFormatting(col, sheet, bindingToColumnIndex) }

        val studentRanges = studentRowRanges(layout)
        val studentGridRanges: (Int) -> List<GridRange> = { colIndex ->
            studentRanges.map { (rowStart, rowEnd) ->
                GridRange()
                    .setStartRowIndex(rowStart)
                    .setEndRowIndex(rowEnd)
                    .setStartColumnIndex(colIndex)
                    .setEndColumnIndex(colIndex + 1)
            }
        }

        effectiveConditionalFormatting.mapNotNullTo(requests) { cf ->
            val colIndex = bindingToColumnIndex[cf.columnBindingId] ?: return@mapNotNullTo null
            if (dataRows.isEmpty()) return@mapNotNullTo null
            val rule =
                mapConditionalFormat(cf, colIndex, firstStudentRow, layout.lastContentRow)
                    .setRanges(studentGridRanges(colIndex))
            Request().setAddConditionalFormatRule(
                AddConditionalFormatRuleRequest()
                    .setRule(rule)
                    .setIndex(cf.priority),
            )
        }

        if (dataRows.isNotEmpty()) {
            sheet.validations.filter { it.inputType == InputType.DROPDOWN }.forEach { validation ->
                val colIndex = bindingToColumnIndex[validation.columnBindingId] ?: return@forEach
                var priority = 100
                validation.options.filter { it.color != null }.forEach { option ->
                    val cellFormat = CellFormat().setBackgroundColor(parseColor(option.color!!))
                    option.textColor?.let { cellFormat.setTextFormat(TextFormat().setForegroundColor(parseColor(it))) }
                    val cellDisplayValue = option.label.ifBlank { option.value }
                    val condition =
                        BooleanCondition()
                            .setType("TEXT_EQ")
                            .setValues(listOf(ConditionValue().setUserEnteredValue(cellDisplayValue)))
                    requests.add(
                        Request().setAddConditionalFormatRule(
                            AddConditionalFormatRuleRequest()
                                .setRule(
                                    ConditionalFormatRule()
                                        .setRanges(studentGridRanges(colIndex))
                                        .setBooleanRule(BooleanRule().setCondition(condition).setFormat(cellFormat)),
                                ).setIndex(priority++),
                        ),
                    )
                }
            }
        }
        return requests
    }

    private fun fallbackConditionalFormatting(
        col: RenderColumn,
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
    ): List<RenderConditionalFormatting> =
        when (col.columnKind) {
            ColumnKind.INDICATOR -> {
                indicatorFallbackConditionalFormatting(col, sheet, bindingToColumnIndex)
            }

            ColumnKind.CONTROL -> {
                if (col.gradingMethod ==
                    GradingMethod.PASS_FAIL
                ) {
                    passFailConditionalFormatting(col.bindingId)
                } else {
                    emptyList()
                }
            }

            ColumnKind.LESSON -> {
                lessonStatusConditionalFormatting(col.bindingId)
            }

            else -> {
                emptyList()
            }
        }

    private fun indicatorFallbackConditionalFormatting(
        col: RenderColumn,
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
    ): List<RenderConditionalFormatting> {
        val indicatorType = col.config["indicatorType"]?.toString()
        val aggregation = col.config["aggregationType"]?.toString()
        if (indicatorType == "ADMISSION" || col.gradingMethod == GradingMethod.PASS_FAIL) {
            return admissionConditionalFormatting(col.bindingId)
        }
        if (indicatorType == "ATTENDANCE_RATE" || aggregation == "PERCENTAGE" || col.gradingMethod == GradingMethod.PERCENTAGE) {
            return gradientConditionalFormatting(col.bindingId, maxValue = 1.0)
        }
        if (indicatorType == "TOTAL_SCORE" || aggregation == "SUM") {
            return gradientConditionalFormatting(col.bindingId, maxValue = sourceMaxScore(col, sheet, bindingToColumnIndex) ?: 100.0)
        }
        return emptyList()
    }

    private fun sourceMaxScore(
        col: RenderColumn,
        sheet: RenderSheet,
        @Suppress("UNUSED_PARAMETER") bindingToColumnIndex: Map<Long, Int>,
    ): Double? {
        val rawIds = col.config["sourceColumnIds"] ?: return null
        val ids =
            when (rawIds) {
                is List<*> -> {
                    rawIds.mapNotNull { value ->
                        when (value) {
                            is Number -> value.toLong()
                            is String -> value.toLongOrNull()
                            else -> null
                        }
                    }
                }

                is String -> {
                    rawIds.split(",", ";").mapNotNull { it.trim().toLongOrNull() }
                }

                else -> {
                    emptyList()
                }
            }
        if (ids.isEmpty()) return null
        val byBinding = sheet.columns.associateBy { it.bindingId }
        val byTemplate = sheet.columns.associateBy { it.templateColumnId }
        val sum =
            ids.sumOf { id ->
                val source = byTemplate[id] ?: byBinding[id] ?: return null
                source.config["maxScore"]?.let { toDoubleOrNull(it) }
                    ?: if (source.gradingMethod == GradingMethod.HUNDRED_POINT) 100.0 else return null
            }
        return sum.takeIf { it > 0.0 }
    }

    private fun gradientConditionalFormatting(
        bindingId: Long,
        maxValue: Double,
    ): List<RenderConditionalFormatting> {
        fun scaled(percent: Double): String = formatNumber(maxValue * percent / 100.0) ?: (maxValue * percent / 100.0).toString()
        return listOf(
            RenderConditionalFormatting(
                columnBindingId = bindingId,
                applyTo = ApplyScope.CELL,
                conditionType = ConditionType.BETWEEN,
                conditionValue = "0,${scaled(49.0)}",
                textColor = "#c22929",
                backgroundColor = "#fdeaea",
                bold = false,
                italic = false,
                strikethrough = false,
                priority = 1,
            ),
            RenderConditionalFormatting(
                columnBindingId = bindingId,
                applyTo = ApplyScope.CELL,
                conditionType = ConditionType.BETWEEN,
                conditionValue = "${scaled(50.0)},${scaled(74.0)}",
                textColor = "#8a6d00",
                backgroundColor = "#fff9db",
                bold = false,
                italic = false,
                strikethrough = false,
                priority = 2,
            ),
            RenderConditionalFormatting(
                columnBindingId = bindingId,
                applyTo = ApplyScope.CELL,
                conditionType = ConditionType.BETWEEN,
                conditionValue = "${scaled(75.0)},${formatNumber(maxValue) ?: maxValue.toString()}",
                textColor = "#1e6e1e",
                backgroundColor = "#e6f7e6",
                bold = false,
                italic = false,
                strikethrough = false,
                priority = 3,
            ),
        )
    }

    private fun admissionConditionalFormatting(bindingId: Long): List<RenderConditionalFormatting> =
        listOf(
            RenderConditionalFormatting(
                bindingId,
                ApplyScope.CELL,
                ConditionType.EQUAL,
                "Допущен",
                "#155724",
                "#d4edda",
                false,
                false,
                false,
                1,
            ),
            RenderConditionalFormatting(
                bindingId,
                ApplyScope.CELL,
                ConditionType.EQUAL,
                "Не допущен",
                "#c22929",
                "#fdeaea",
                false,
                false,
                false,
                2,
            ),
        )

    private fun passFailConditionalFormatting(bindingId: Long): List<RenderConditionalFormatting> =
        listOf(
            RenderConditionalFormatting(
                bindingId,
                ApplyScope.CELL,
                ConditionType.EQUAL,
                "Зачтено",
                "#137333",
                "#E6F4EA",
                false,
                false,
                false,
                1,
            ),
            RenderConditionalFormatting(
                bindingId,
                ApplyScope.CELL,
                ConditionType.EQUAL,
                "Не зачтено",
                "#B31412",
                "#FCE8E6",
                false,
                false,
                false,
                2,
            ),
        )

    private fun lessonStatusConditionalFormatting(bindingId: Long): List<RenderConditionalFormatting> =
        listOf(
            RenderConditionalFormatting(
                bindingId,
                ApplyScope.CELL,
                ConditionType.EQUAL,
                "Присутствовал",
                "#137333",
                "#E6F4EA",
                false,
                false,
                false,
                1,
            ),
            RenderConditionalFormatting(
                bindingId,
                ApplyScope.CELL,
                ConditionType.EQUAL,
                "Отсутствовал",
                "#B31412",
                "#FCE8E6",
                false,
                false,
                false,
                2,
            ),
            RenderConditionalFormatting(
                bindingId,
                ApplyScope.CELL,
                ConditionType.EQUAL,
                "По уваж. причине",
                "#B06000",
                "#FEF7E0",
                false,
                false,
                false,
                3,
            ),
            RenderConditionalFormatting(
                bindingId,
                ApplyScope.CELL,
                ConditionType.EQUAL,
                "Опоздал",
                "#1967D2",
                "#E8F0FE",
                false,
                false,
                false,
                4,
            ),
        )

    private fun mapConditionalFormat(
        cf: RenderConditionalFormatting,
        columnIndex: Int,
        startRow: Int,
        endRow: Int,
    ): ConditionalFormatRule {
        val range =
            GridRange()
                .setStartRowIndex(startRow)
                .setEndRowIndex(endRow)
                .setStartColumnIndex(columnIndex)
                .setEndColumnIndex(columnIndex + 1)
        val textFormat = TextFormat()
        var hasTextFormat = false
        cf.textColor?.let {
            textFormat.setForegroundColor(parseColor(it))
            hasTextFormat = true
        }
        cf.bold?.let {
            textFormat.setBold(it)
            hasTextFormat = true
        }
        cf.italic?.let {
            textFormat.setItalic(it)
            hasTextFormat = true
        }
        cf.strikethrough?.let {
            textFormat.setStrikethrough(it)
            hasTextFormat = true
        }
        val cellFormat = CellFormat()
        if (hasTextFormat) cellFormat.setTextFormat(textFormat)
        cf.backgroundColor?.let { cellFormat.setBackgroundColor(parseColor(it)) }
        val numericValue = cf.conditionValue?.toDoubleOrNull() != null
        val apiType =
            when (cf.conditionType) {
                ConditionType.LESS_THAN -> "NUMBER_LESS"
                ConditionType.LESS_OR_EQUAL -> "NUMBER_LESS_THAN_EQ"
                ConditionType.GREATER_THAN -> "NUMBER_GREATER"
                ConditionType.GREATER_OR_EQUAL -> "NUMBER_GREATER_THAN_EQ"
                ConditionType.EQUAL -> if (numericValue) "NUMBER_EQ" else "TEXT_EQ"
                ConditionType.NOT_EQUAL -> if (numericValue) "NUMBER_NOT_EQ" else "TEXT_NOT_EQ"
                ConditionType.BETWEEN -> "NUMBER_BETWEEN"
                ConditionType.IS_EMPTY -> "BLANK"
                ConditionType.IS_NOT_EMPTY -> "NOT_BLANK"
                ConditionType.TEXT_CONTAINS -> "TEXT_CONTAINS"
                ConditionType.CUSTOM_FORMULA -> "CUSTOM_FORMULA"
            }
        val condition = BooleanCondition().setType(apiType)
        cf.conditionValue?.let { value ->
            if (cf.conditionType == ConditionType.BETWEEN) {
                val parts = value.split(",", limit = 2)
                condition.setValues(
                    listOf(
                        ConditionValue().setUserEnteredValue(formatConditionValueForApi(parts.getOrElse(0) { value }.trim())),
                        ConditionValue().setUserEnteredValue(formatConditionValueForApi(parts.getOrElse(1) { value }.trim())),
                    ),
                )
            } else {
                condition.setValues(listOf(ConditionValue().setUserEnteredValue(formatConditionValueForApi(value))))
            }
        }
        return ConditionalFormatRule()
            .setRanges(listOf(range))
            .setBooleanRule(BooleanRule().setCondition(condition).setFormat(cellFormat))
    }

    private fun formatConditionValueForApi(value: String): String =
        value.toDoubleOrNull()?.let { number ->
            if (number == kotlin.math.floor(number) && !number.isInfinite()) {
                number.toLong().toString()
            } else {
                number.toString().replace('.', ',')
            }
        } ?: value

    private fun buildFormulas(
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
        layout: RowLayout,
    ): List<Request> {
        if (sheet.formulas.isEmpty()) return emptyList()

        val studentRows =
            sheet.rows
                .filter { it.rowKind == RowKind.STUDENT }
                .sortedBy { it.rowOrder }
        if (studentRows.isEmpty()) return emptyList()

        val keyToColIndex: Map<String, Int> =
            sheet.columns
                .mapNotNull { col ->
                    bindingToColumnIndex[col.bindingId]?.let { idx -> col.bindingKey to idx }
                }.toMap()

        val idToColIndex: Map<Long, Int> =
            sheet.columns
                .mapNotNull { col ->
                    bindingToColumnIndex[col.bindingId]?.let { idx -> col.templateColumnId to idx }
                }.toMap()

        return sheet.formulas.flatMap { formula ->
            val colIndex =
                bindingToColumnIndex[formula.targetColumnBindingId]
                    ?: return@flatMap emptyList()

            if (layout.attemptRowsPerStudent == 0 && layout.studentAbsoluteIndicesMap.isEmpty()) {
                val rows =
                    studentRows.indices.map { i ->
                        val rowIdx = layout.studentAbsoluteIndex(i)
                        val formulaStr = FormulaTranslator.translate(formula.expression, keyToColIndex, rowIdx, idToColIndex)
                        RowData().setValues(
                            listOf(
                                CellData()
                                    .setUserEnteredValue(ExtendedValue().setFormulaValue(formulaStr))
                                    .setUserEnteredFormat(
                                        CellFormat()
                                            .setNumberFormat(NumberFormat().setType("NUMBER").setPattern("#.00"))
                                            .setBorders(buildBorder()),
                                    ),
                            ),
                        )
                    }
                listOf(
                    Request().setUpdateCells(
                        UpdateCellsRequest()
                            .setStart(
                                GridCoordinate()
                                    .setRowIndex(layout.firstStudentRow)
                                    .setColumnIndex(colIndex),
                            ).setRows(rows)
                            .setFields("userEnteredValue,userEnteredFormat"),
                    ),
                )
            } else {
                studentRows.indices.map { i ->
                    val rowIdx = layout.studentAbsoluteIndex(i)
                    val formulaStr = FormulaTranslator.translate(formula.expression, keyToColIndex, rowIdx, idToColIndex)
                    Request().setUpdateCells(
                        UpdateCellsRequest()
                            .setStart(
                                GridCoordinate()
                                    .setRowIndex(rowIdx)
                                    .setColumnIndex(colIndex),
                            ).setRows(
                                listOf(
                                    RowData().setValues(
                                        listOf(
                                            CellData()
                                                .setUserEnteredValue(ExtendedValue().setFormulaValue(formulaStr))
                                                .setUserEnteredFormat(
                                                    CellFormat()
                                                        .setNumberFormat(NumberFormat().setType("NUMBER").setPattern("#.00"))
                                                        .setBorders(buildBorder()),
                                                ),
                                        ),
                                    ),
                                ),
                            ).setFields("userEnteredValue,userEnteredFormat"),
                    )
                }
            }
        }
    }

    private fun localizeFormulaSeparators(expression: String): String {
        val sb = StringBuilder(expression.length)
        var inString = false
        var i = 0
        while (i < expression.length) {
            val ch = expression[i]
            if (ch == '"') {
                sb.append(ch)
                if (inString && i + 1 < expression.length && expression[i + 1] == '"') {
                    sb.append(expression[i + 1])
                    i++
                } else {
                    inString = !inString
                }
            } else if (ch == ',' && !inString) {
                sb.append(';')
            } else {
                sb.append(ch)
            }
            i++
        }
        return sb.toString()
    }

    private fun remapFormulaColumns(
        expression: String,
        origBtci: Map<Long, Int>,
        adjustedBtci: Map<Long, Int>,
    ): String {
        val remap = mutableMapOf<String, String>()
        for ((bindingId, origIdx) in origBtci) {
            val adjIdx = adjustedBtci[bindingId] ?: continue
            if (adjIdx != origIdx) {
                remap[colLetter(origIdx)] = colLetter(adjIdx)
            }
        }
        if (remap.isEmpty()) return expression

        var result = expression
        for ((oldLetter, newLetter) in remap.entries.sortedByDescending { it.key.length }) {
            result =
                result.replace(
                    Regex("(?<![A-Za-z])${Regex.escape(oldLetter)}(?=\\$?\\d)"),
                    newLetter,
                )
        }
        return result
    }

    private fun colLetter(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val r = (n - 1) % 26
            sb.insert(0, ('A'.code + r).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun buildProtections(
        sheet: RenderSheet,
        bindingToColumnIndex: Map<Long, Int>,
        layout: RowLayout,
        totalColumns: Int = sheet.columns.size,
        colLayout: ColumnLayoutResult = ColumnLayoutResult(emptyMap(), emptyMap()),
        studentRowPositions: StudentRowPositions? = null,
    ): List<Request> {
        val requests = mutableListOf<Request>()
        val firstStudentRow = layout.firstStudentRow

        requests.add(
            buildProtectedRangeRequest(
                startRow = 0,
                endRow = layout.titleRows + layout.groupRows,
                description = "Шапка — не редактировать",
            ),
        )

        requests.add(
            buildProtectedRangeRequest(
                startRow = layout.paramValuesRowIndex,
                endRow = layout.paramValuesRowIndex + 1,
                description = "Строка параметров — только для чтения",
            ),
        )
        if (layout.metaRows > 0) {
            requests.add(
                buildProtectedRangeRequest(
                    startRow = layout.titleRows + layout.groupRows + layout.paramValuesRows,
                    endRow = firstStudentRow,
                    description = "Параметры колонок — только для чтения",
                ),
            )
        }

        studentRowPositions?.groupHeaderRows?.forEach { (rowIdx, _) ->
            requests.add(
                buildProtectedRangeRequest(
                    startRow = rowIdx,
                    endRow = rowIdx + 1,
                    description = "Заголовок учебной группы — только для чтения",
                ),
            )
        }
        studentRowPositions?.separatorRows?.forEach { rowIdx ->
            requests.add(
                buildProtectedRangeRequest(
                    startRow = rowIdx,
                    endRow = rowIdx + 1,
                    description = "Разделитель групп — только для чтения",
                ),
            )
        }

        val lastDataRow = layout.lastContentRow
        if (lastDataRow > firstStudentRow) {
            sheet.columns.sortedBy { it.orderNum }.forEach { col ->
                val colIdx = bindingToColumnIndex[col.bindingId] ?: return@forEach
                if (!col.editable) {
                    requests.add(
                        buildProtectedRangeRequest(
                            startRow = firstStudentRow,
                            endRow = lastDataRow,
                            startCol = colIdx,
                            endCol = colIdx + 1,
                            description = "Колонка «${col.title}» — только для чтения",
                        ),
                    )
                }
            }

            if (layout.attemptRowsPerStudent > 0) {
                sheet.columns
                    .filter { it.editable && (it.attemptLog?.enabled == true) }
                    .forEach { col ->
                        val colIdx = bindingToColumnIndex[col.bindingId] ?: return@forEach
                        val maxAllowed = col.attemptLog?.maxAttempts ?: 0
                        if (maxAllowed < layout.attemptRowsPerStudent) {
                            for (studentIdx in 0 until layout.studentCount) {
                                val studentBase = layout.studentAbsoluteIndex(studentIdx)
                                for (overflowN in (maxAllowed + 1)..layout.attemptRowsPerStudent) {
                                    val absRow = studentBase + overflowN
                                    requests.add(
                                        buildProtectedRangeRequest(
                                            startRow = absRow,
                                            endRow = absRow + 1,
                                            startCol = colIdx,
                                            endCol = colIdx + 1,
                                            description = "Попытка $overflowN — вне лимита для «${col.title}»",
                                        ),
                                    )
                                }
                            }
                        }
                    }
            }

            requests.add(
                buildProtectedRangeRequest(
                    startRow = lastDataRow,
                    description = "Строки ниже данных — не добавлять строки",
                ),
            )
        }
        if (totalColumns > 0) {
            requests.add(
                buildProtectedRangeRequest(
                    startCol = totalColumns,
                    description = "Колонки правее данных — не добавлять колонки",
                ),
            )
        }
        return requests
    }

    private fun buildProtectedRangeRequest(
        startRow: Int? = null,
        endRow: Int? = null,
        startCol: Int? = null,
        endCol: Int? = null,
        description: String,
    ): Request {
        val range = GridRange()
        startRow?.let { range.setStartRowIndex(it) }
        endRow?.let { range.setEndRowIndex(it) }
        startCol?.let { range.setStartColumnIndex(it) }
        endCol?.let { range.setEndColumnIndex(it) }
        return Request().setAddProtectedRange(
            AddProtectedRangeRequest()
                .setProtectedRange(
                    ProtectedRange()
                        .setRange(range)
                        .setDescription(description)
                        .setWarningOnly(false)
                        .setEditors(Editors().setUsers(emptyList())),
                ),
        )
    }

    private fun buildHeaderFormat(): CellFormat =
        CellFormat()
            .setBackgroundColor(Color().setRed(0.85f).setGreen(0.9f).setBlue(0.95f))
            .setTextFormat(TextFormat().setBold(true))
            .setHorizontalAlignment("CENTER")
            .setBorders(buildBlackBorder())

    private fun buildGroupHeaderFormat(): CellFormat =
        CellFormat()
            .setBackgroundColor(Color().setRed(0.78f).setGreen(0.86f).setBlue(0.94f))
            .setTextFormat(TextFormat().setBold(true).setFontSize(10))
            .setHorizontalAlignment("CENTER")
            .setVerticalAlignment("MIDDLE")
            .setBorders(buildBlackBorder())

    private fun buildGroupAnchorHeaderFormat(): CellFormat =
        CellFormat()
            .setBackgroundColor(Color().setRed(0.78f).setGreen(0.86f).setBlue(0.94f))
            .setBorders(buildBlackBorder())

    private fun buildGroupSeparatorFormat(): CellFormat =
        CellFormat()
            .setBackgroundColor(Color().setRed(0.98f).setGreen(0.98f).setBlue(0.98f))
            .setBorders(buildBorder())

    private fun buildParamValuesMainColFormat(): CellFormat =
        CellFormat()
            .setBackgroundColor(Color().setRed(0.95f).setGreen(0.96f).setBlue(0.97f))
            .setBorders(buildBlackBorder())

    private fun buildCellFormat(column: RenderColumn): CellFormat {
        val format = CellFormat().setHorizontalAlignment("CENTER").setBorders(buildBorder())
        when (column.gradingMethod) {
            GradingMethod.PERCENTAGE -> {
                format.setNumberFormat(NumberFormat().setType("PERCENT").setPattern("0.0%"))
            }

            GradingMethod.HUNDRED_POINT, GradingMethod.POINTS, GradingMethod.FIVE_POINT -> {
                format.setNumberFormat(NumberFormat().setType("NUMBER").setPattern("0.##"))
            }

            else -> {}
        }
        if (column.dataType == DataType.DATE || column.dataType == DataType.DATETIME) {
            format.setNumberFormat(NumberFormat().setType("DATE").setPattern("dd.MM.yyyy"))
        }
        return format
    }

    private fun buildBorder(): Borders {
        val border =
            Border()
                .setStyle("SOLID")
                .setWidth(1)
                .setColor(Color().setRed(0.85f).setGreen(0.85f).setBlue(0.85f))
        return Borders()
            .setTop(border)
            .setBottom(border)
            .setLeft(border)
            .setRight(border)
    }

    private fun buildBlackBorder(): Borders {
        val border =
            Border()
                .setStyle("SOLID")
                .setWidth(2)
                .setColor(Color().setRed(0f).setGreen(0f).setBlue(0f))
        return Borders()
            .setTop(border)
            .setBottom(border)
            .setLeft(border)
            .setRight(border)
    }

    private fun studentRowRanges(layout: RowLayout): List<Pair<Int, Int>> {
        if (layout.studentCount == 0) return emptyList()
        if (layout.studentAbsoluteIndicesMap.isEmpty()) {
            return listOf(layout.firstStudentRow to layout.lastContentRow)
        }
        val result = mutableListOf<Pair<Int, Int>>()
        var blockStart = layout.studentAbsoluteIndicesMap[0]
        var blockEnd = blockStart + layout.rowsPerStudent
        for (i in 1 until layout.studentAbsoluteIndicesMap.size) {
            val nextStart = layout.studentAbsoluteIndicesMap[i]
            if (nextStart == blockEnd) {
                blockEnd = nextStart + layout.rowsPerStudent
            } else {
                result.add(blockStart to blockEnd)
                blockStart = nextStart
                blockEnd = nextStart + layout.rowsPerStudent
            }
        }
        result.add(blockStart to blockEnd)
        return result
    }

    private fun formatNumber(v: Any): String? {
        val d = toDoubleOrNull(v) ?: return null
        return if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()
    }

    private fun toDoubleOrNull(v: Any): Double? =
        when (v) {
            is Number -> v.toDouble()
            is String -> v.toDoubleOrNull()
            else -> null
        }

    fun parseColor(hex: String): Color {
        val clean = hex.removePrefix("#")
        val r = clean.substring(0, 2).toInt(16) / 255f
        val g = clean.substring(2, 4).toInt(16) / 255f
        val b = clean.substring(4, 6).toInt(16) / 255f
        return Color().setRed(r).setGreen(g).setBlue(b)
    }
}
