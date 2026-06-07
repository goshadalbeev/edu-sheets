package com.example.sheets.core.grades

import com.example.sheets.core.common.CellValueSource
import com.example.sheets.core.common.ColumnKind
import com.example.sheets.core.common.ExamType
import com.example.sheets.core.common.Semester
import java.time.LocalDate

data class GradeExportFilter(
    val studentIds: Set<Long> = emptySet(),
    val offeringIds: Set<Long> = emptySet(),
    val statementIds: Set<Long> = emptySet(),
    val academicYear: String? = null,
    val semester: Semester? = null,
    val onlySynced: Boolean = false,
    val columnKinds: Set<ColumnKind> = setOf(ColumnKind.CONTROL, ColumnKind.INDICATOR),
    val includeEmpty: Boolean = false,
)

data class GradeExportResponse(
    val count: Int,
    val students: List<StudentGradeCard>,
)

data class StudentGradeCard(
    val studentId: Long,
    val displayName: String,
    val disciplines: List<DisciplineGrades>,
)

data class DisciplineGrades(
    val offeringId: Long,
    val disciplineTitle: String?,
    val academicYear: String?,
    val semester: Semester?,
    val examType: ExamType?,
    val statementId: Long,
    val grades: List<GradeEntry>,
)

data class GradeEntry(
    val sheetTitle: String,
    val columnTitle: String,
    val columnKind: ColumnKind,
    val value: Double?,
    val valueText: String?,
    val valueBoolean: Boolean?,
    val valueDate: LocalDate?,
    val computedDisplay: String?,
    val valueSource: CellValueSource,
)
