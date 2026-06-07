package com.example.sheets.core.statement.interfaces.rest.dto

import com.example.sheets.core.common.CellValueSource
import com.example.sheets.core.common.ColumnKind
import com.example.sheets.core.common.GenerationMode
import com.example.sheets.core.common.RowKind
import com.example.sheets.core.common.StatementStatus
import com.example.sheets.core.statement.domain.model.StatementCell
import com.example.sheets.core.statement.domain.model.StatementColumnBinding
import com.example.sheets.core.statement.domain.model.StatementInstance
import com.example.sheets.core.statement.domain.model.StatementRow
import com.example.sheets.core.statement.domain.model.StatementSheetInstance
import jakarta.validation.constraints.NotNull
import java.time.Instant
import java.time.LocalDate

data class GenerateStatementRequest(
    @field:NotNull val templateVersionId: Long,
    @field:NotNull val disciplineOfferingId: Long,
    val mode: GenerationMode = GenerationMode.EXPORT,
    val title: String?,
    val createdBy: String?,
)

data class StatementResponse(
    val id: Long,
    val templateVersionId: Long,
    val disciplineOfferingId: Long,
    val status: StatementStatus,
    val generationMode: GenerationMode,
    val title: String?,
    val createdBy: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(s: StatementInstance) =
            StatementResponse(
                id = s.id!!,
                templateVersionId = s.templateVersionId,
                disciplineOfferingId = s.disciplineOfferingId,
                status = s.status,
                generationMode = s.generationMode,
                title = s.title,
                createdBy = s.createdBy,
                createdAt = s.createdAt,
                updatedAt = s.updatedAt,
            )
    }
}

data class StatementStructureResponse(
    val statement: StatementResponse,
    val sheets: List<StatementSheetStructureResponse>,
) {
    companion object {
        fun from(s: StatementInstance) =
            StatementStructureResponse(
                statement = StatementResponse.from(s),
                sheets = s.sheets.map(StatementSheetStructureResponse::from),
            )
    }
}

data class StatementSheetStructureResponse(
    val id: Long,
    val title: String,
    val orderNum: Int,
    val externalSheetKey: String?,
    val columnBindings: List<StatementColumnBindingResponse>,
    val rows: List<StatementRowResponse>,
) {
    companion object {
        fun from(sheet: StatementSheetInstance) =
            StatementSheetStructureResponse(
                id = sheet.id!!,
                title = sheet.title,
                orderNum = sheet.orderNum,
                externalSheetKey = sheet.externalSheetKey,
                columnBindings = sheet.columnBindings.map(StatementColumnBindingResponse::from),
                rows = sheet.rows.map(StatementRowResponse::from),
            )
    }
}

data class StatementColumnBindingResponse(
    val id: Long,
    val templateColumnId: Long,
    val bindingKey: String,
    val columnOrder: Int,
    val columnKind: ColumnKind,
    val titleSnapshot: String,
    val editable: Boolean,
    val providerMetadata: Map<String, String>?,
) {
    companion object {
        fun from(b: StatementColumnBinding) =
            StatementColumnBindingResponse(
                id = b.id!!,
                templateColumnId = b.templateColumnId,
                bindingKey = b.bindingKey,
                columnOrder = b.columnOrder,
                columnKind = b.columnKind,
                titleSnapshot = b.titleSnapshot,
                editable = b.editable,
                providerMetadata = b.providerMetadata,
            )
    }
}

data class StatementRowResponse(
    val id: Long,
    val rowKind: RowKind,
    val studentId: Long?,
    val groupId: Long?,
    val rowOrder: Int,
    val displayLabel: String,
) {
    companion object {
        fun from(row: StatementRow) =
            StatementRowResponse(
                id = row.id!!,
                rowKind = row.rowKind,
                studentId = row.studentId,
                groupId = row.groupId,
                rowOrder = row.rowOrder,
                displayLabel = row.displayLabel,
            )
    }
}

data class StatementCellResponse(
    val id: Long,
    val rowId: Long,
    val columnBindingId: Long,
    val valueText: String?,
    val valueNumber: Double?,
    val valueBoolean: Boolean?,
    val valueDate: LocalDate?,
    val valueDatetime: Instant?,
    val valueJson: String?,
    val valueSource: CellValueSource,
    val computedDisplay: String?,
) {
    companion object {
        fun from(cell: StatementCell) =
            StatementCellResponse(
                id = cell.id!!,
                rowId = cell.row!!.id!!,
                columnBindingId = cell.columnBinding!!.id!!,
                valueText = cell.valueText,
                valueNumber = cell.valueNumber,
                valueBoolean = cell.valueBoolean,
                valueDate = cell.valueDate,
                valueDatetime = cell.valueDatetime,
                valueJson = cell.valueJson,
                valueSource = cell.valueSource,
                computedDisplay = cell.computedDisplay,
            )
    }
}

data class ReverseSyncRequest(
    val updates: List<ReverseSyncUpdateRequest>,
)

data class ReverseSyncUpdateRequest(
    val columnBindingId: Long,
    val rowId: Long,
    val valueType: String,
    val valueText: String?,
    val valueNumber: Double?,
    val valueBoolean: Boolean?,
)
