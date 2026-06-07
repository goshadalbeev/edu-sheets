package com.example.sheets.core.statement.domain.service

import com.example.sheets.core.academic.domain.model.DisciplineOffering
import com.example.sheets.core.academic.domain.model.Student
import com.example.sheets.core.common.GenerationMode
import com.example.sheets.core.statement.domain.model.StatementCell
import com.example.sheets.core.statement.domain.model.StatementColumnBinding
import com.example.sheets.core.statement.domain.model.StatementInstance
import com.example.sheets.core.statement.domain.model.StatementRow
import com.example.sheets.core.statement.domain.model.StatementSheetInstance
import com.example.sheets.core.template.domain.model.StatementTemplateVersion
import com.example.sheets.core.template.domain.model.TemplateSheet

class StatementRuntimeBuilder {
    data class BuildInput(
        val templateVersion: StatementTemplateVersion,
        val offering: DisciplineOffering,
        val students: List<Student>,
        val studentGroupIds: Map<Long, Long?> = emptyMap(),
        val mode: GenerationMode,
        val title: String?,
        val createdBy: String?,
    )

    fun build(input: BuildInput): StatementInstance {
        val instance =
            StatementInstance.create(
                templateVersionId = requireNotNull(input.templateVersion.id) { "Template version must be persisted" },
                disciplineOfferingId = requireNotNull(input.offering.id) { "Offering must be persisted" },
                mode = input.mode,
                title = input.title,
                createdBy = input.createdBy,
            )

        input.templateVersion.sheets.forEach { sheet ->
            val sheetInstance = buildSheet(sheet, input.students, input.studentGroupIds)
            instance.addSheet(sheetInstance)
        }

        return instance
    }

    private fun buildSheet(
        templateSheet: TemplateSheet,
        students: List<Student>,
        studentGroupIds: Map<Long, Long?>,
    ): StatementSheetInstance {
        val sheet =
            StatementSheetInstance.create(
                templateSheetId = requireNotNull(templateSheet.id) { "Template sheet must be persisted" },
                title = templateSheet.title,
                orderNum = templateSheet.orderNum,
            )

        val sortedColumns = templateSheet.columns.sortedBy { it.orderNum }
        sortedColumns.forEachIndexed { index, col ->
            val colId = requireNotNull(col.id) { "Template column must be persisted" }
            val binding =
                StatementColumnBinding.create(
                    templateColumnId = colId,
                    bindingKey = buildBindingKey(templateSheet, col.columnKey, colId),
                    columnOrder = index,
                    columnKind = col.columnKind,
                    titleSnapshot = col.title,
                    editable = col.editable,
                )
            sheet.addColumnBinding(binding)
        }

        val sortedStudents = students.sortedBy { it.fullName.lowercase() }
        sortedStudents.forEachIndexed { index, student ->
            val studentId = requireNotNull(student.id) { "Student must be persisted" }
            val row =
                StatementRow.createStudent(
                    studentId = studentId,
                    groupId = studentGroupIds[studentId],
                    rowOrder = index,
                    displayLabel = student.fullName,
                )
            sheet.columnBindings.forEach { binding ->
                row.addCell(StatementCell.empty(binding))
            }
            sheet.addRow(row)
        }
        return sheet
    }

    private fun buildBindingKey(
        sheet: TemplateSheet,
        columnKey: String,
        columnId: Long,
    ): String = "sheet${sheet.id}:col$columnId:$columnKey"
}
