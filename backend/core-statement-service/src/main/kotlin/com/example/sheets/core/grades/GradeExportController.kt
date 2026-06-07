package com.example.sheets.core.grades

import com.example.sheets.core.common.ColumnKind
import com.example.sheets.core.common.Semester
import com.example.sheets.core.statement.application.StatementApplicationService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/grades")
class GradeExportController(
    private val service: StatementApplicationService,
) {
    @GetMapping("/export")
    fun export(
        @RequestParam(required = false) studentIds: List<Long>?,
        @RequestParam(required = false) offeringIds: List<Long>?,
        @RequestParam(required = false) statementIds: List<Long>?,
        @RequestParam(required = false) academicYear: String?,
        @RequestParam(required = false) semester: Semester?,
        @RequestParam(defaultValue = "false") onlySynced: Boolean,
        @RequestParam(required = false) columnKinds: List<ColumnKind>?,
        @RequestParam(defaultValue = "false") includeEmpty: Boolean,
    ): GradeExportResponse {
        val filter =
            GradeExportFilter(
                studentIds = studentIds?.toSet() ?: emptySet(),
                offeringIds = offeringIds?.toSet() ?: emptySet(),
                statementIds = statementIds?.toSet() ?: emptySet(),
                academicYear = academicYear,
                semester = semester,
                onlySynced = onlySynced,
                columnKinds =
                    columnKinds?.toSet()
                        ?: setOf(ColumnKind.CONTROL, ColumnKind.INDICATOR),
                includeEmpty = includeEmpty,
            )
        return service.exportGrades(filter)
    }
}
