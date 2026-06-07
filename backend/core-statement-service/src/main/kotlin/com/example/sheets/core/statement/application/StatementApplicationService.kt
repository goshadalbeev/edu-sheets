package com.example.sheets.core.statement.application

import com.example.sheets.core.academic.domain.repository.AcademicGroupRepository
import com.example.sheets.core.academic.domain.repository.DisciplineOfferingRepository
import com.example.sheets.core.academic.domain.repository.StudentRepository
import com.example.sheets.core.common.CellValueSource
import com.example.sheets.core.common.GenerationMode
import com.example.sheets.core.common.RowKind
import com.example.sheets.core.common.StatementStatus
import com.example.sheets.core.common.exception.NotFoundException
import com.example.sheets.core.common.exception.OfferingEmptyException
import com.example.sheets.core.export.contract.AttemptAggregation
import com.example.sheets.core.export.contract.RenderPlan
import com.example.sheets.core.grades.DisciplineGrades
import com.example.sheets.core.grades.GradeEntry
import com.example.sheets.core.grades.GradeExportFilter
import com.example.sheets.core.grades.GradeExportResponse
import com.example.sheets.core.grades.StudentGradeCard
import com.example.sheets.core.statement.domain.model.StatementCellAttempt
import com.example.sheets.core.statement.domain.model.StatementInstance
import com.example.sheets.core.statement.domain.repository.StatementCellAttemptRepository
import com.example.sheets.core.statement.domain.repository.StatementInstanceRepository
import com.example.sheets.core.statement.domain.service.AttemptAggregator
import com.example.sheets.core.statement.domain.service.RenderPlanCompiler
import com.example.sheets.core.statement.domain.service.StatementRuntimeBuilder
import com.example.sheets.core.statement.interfaces.rest.dto.StatementCellResponse
import com.example.sheets.core.statement.interfaces.rest.dto.StatementStructureResponse
import com.example.sheets.core.template.application.TemplateVersionApplicationService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional
class StatementApplicationService(
    private val statements: StatementInstanceRepository,
    private val offerings: DisciplineOfferingRepository,
    private val groups: AcademicGroupRepository,
    private val students: StudentRepository,
    private val versionService: TemplateVersionApplicationService,
    private val attemptRepository: StatementCellAttemptRepository,
    private val attemptAggregator: AttemptAggregator = AttemptAggregator(),
) {
    private val runtimeBuilder = StatementRuntimeBuilder()
    private val compiler = RenderPlanCompiler()

    fun generate(command: GenerateStatementCommand): StatementInstance {
        val version = versionService.loadPublishedOrThrow(command.templateVersionId)
        val offering =
            offerings.findByIdOrNull(command.disciplineOfferingId)
                ?: throw NotFoundException("DisciplineOffering id=${command.disciplineOfferingId} not found")

        val groupIds = offering.groupIds()
        if (groupIds.isEmpty()) {
            throw OfferingEmptyException("Offering id=${offering.id} has no groups attached")
        }

        val attachedGroups = groups.findAllByIds(groupIds)
        val studentIdToGroupId =
            attachedGroups
                .flatMap { g ->
                    g.activeStudentIds().map { sid -> sid to g.id }
                }.toMap()

        val studentIds = studentIdToGroupId.keys.toList()
        if (studentIds.isEmpty()) {
            throw OfferingEmptyException("Offering id=${offering.id} has groups but no active students")
        }

        val loadedStudents = students.findAllByIds(studentIds).filter { it.active }

        val instance =
            runtimeBuilder.build(
                StatementRuntimeBuilder.BuildInput(
                    templateVersion = version,
                    offering = offering,
                    students = loadedStudents,
                    studentGroupIds = studentIdToGroupId,
                    mode = command.mode,
                    title = command.title,
                    createdBy = command.createdBy,
                ),
            )
        val saved = statements.save(instance)
        saved.markCompiled()
        return statements.save(saved)
    }

    @Transactional(readOnly = true)
    fun findById(id: Long): StatementInstance = loadRequired(id)

    @Transactional(readOnly = true)
    fun findStructureById(id: Long): StatementStructureResponse = StatementStructureResponse.from(loadRequired(id))

    @Transactional(readOnly = true)
    fun findCellsById(id: Long): List<StatementCellResponse> {
        val instance = loadRequired(id)
        return instance.sheets.flatMap { sheet ->
            sheet.rows.flatMap { row ->
                row.cells.map(StatementCellResponse::from)
            }
        }
    }

    @Transactional(readOnly = true)
    fun findAll(): List<StatementInstance> = statements.findAll()

    @Transactional(readOnly = true)
    fun compileRenderPlan(id: Long): RenderPlan {
        val instance = loadRequired(id)
        val version = versionService.findById(instance.templateVersionId)
        val title =
            instance.title?.takeIf { it.isNotBlank() }
                ?: offerings
                    .findByIdOrNull(instance.disciplineOfferingId)
                    ?.let { "${it.title} ${it.academicYear}" }
                ?: "Statement ${instance.id}"
        val groupIds =
            instance.sheets
                .flatMap { it.rows }
                .mapNotNull { it.groupId }
                .toSet()
        val groupTitles: Map<Long, String> =
            if (groupIds.isEmpty()) {
                emptyMap()
            } else {
                groups.findAllByIds(groupIds).associate { g -> g.id!! to g.title }
            }
        return compiler.compile(
            RenderPlanCompiler.CompileInput(
                statement = instance,
                templateVersion = version,
                documentTitle = title,
                author = instance.createdBy,
                groupTitles = groupTitles,
            ),
        )
    }

    fun archive(id: Long): StatementInstance {
        val instance = loadRequired(id)
        instance.archive()
        return statements.save(instance)
    }

    fun syncTemplateContentSnapshots(templateVersionId: Long): Int {
        val version = versionService.findById(templateVersionId)
        val sheetTitles = version.sheets.associate { it.id!! to it.title }
        val columnSnapshots =
            version.sheets
                .flatMap { it.columns }
                .associate { it.id!! to (it.title to it.editable) }

        var updatedBindingsAndSheets = 0
        statements.findByTemplateVersionId(templateVersionId).forEach { instance ->
            val changed = instance.refreshTemplateContentSnapshots(sheetTitles, columnSnapshots)
            if (changed > 0) {
                updatedBindingsAndSheets += changed
                statements.save(instance)
            }
        }
        return updatedBindingsAndSheets
    }

    fun applyReverseSync(
        id: Long,
        updates: List<com.example.sheets.core.export.contract.CellUpdateDto>,
    ): Int {
        val instance = loadRequired(id)
        var applied = 0

        updates.forEach { update ->
            val sheet =
                instance.sheets.firstNotNullOfOrNull { s ->
                    s.columnBindings.find { it.id == update.columnBindingId }?.let { s }
                } ?: return@forEach
            val binding = sheet.findBinding(update.columnBindingId) ?: return@forEach
            val row = sheet.rows.find { it.id == update.rowId } ?: return@forEach
            val cell = row.findCell(binding.id!!) ?: return@forEach

            if (update.isComputed) {
                cell.setComputedFromProvider(update.valueText)
                applied++
                return@forEach
            }

            if (update.attemptIndex != null) {
                val cellId = cell.id ?: return@forEach
                val existing = attemptRepository.findByCellIdAndAttemptIndex(cellId, update.attemptIndex)
                if (existing != null) {
                    existing.updateValues(
                        valueText = update.valueText,
                        valueNumber = update.valueNumber,
                        valueBoolean = update.valueBoolean,
                        valueDate = update.valueDate,
                        valueSource =
                            if (update.isEmpty) {
                                CellValueSource.EMPTY
                            } else {
                                CellValueSource.SYNCED_FROM_PROVIDER
                            },
                    )
                    attemptRepository.save(existing)
                } else {
                    val newAttempt =
                        StatementCellAttempt.create(
                            cell = cell,
                            attemptIndex = update.attemptIndex,
                            valueText = update.valueText,
                            valueNumber = update.valueNumber,
                            valueBoolean = update.valueBoolean,
                            valueDate = update.valueDate,
                            valueSource =
                                if (update.isEmpty) {
                                    CellValueSource.EMPTY
                                } else {
                                    CellValueSource.SYNCED_FROM_PROVIDER
                                },
                        )
                    attemptRepository.save(newAttempt)
                }
                val attempts = attemptRepository.findByCellId(cellId)
                val aggregated =
                    attemptAggregator.aggregate(
                        AttemptAggregation.LAST_FILLED,
                        attempts,
                    )
                attemptAggregator.applyTo(cell, aggregated)
                applied++
            } else {
                when {
                    update.isEmpty -> {
                        cell.setText(null, CellValueSource.EMPTY)
                    }

                    update.valueBoolean != null -> {
                        cell.setBoolean(update.valueBoolean, CellValueSource.SYNCED_FROM_PROVIDER)
                    }

                    update.valueNumber != null -> {
                        cell.setNumber(update.valueNumber, CellValueSource.SYNCED_FROM_PROVIDER)
                    }

                    update.valueText != null -> {
                        cell.setText(update.valueText, CellValueSource.SYNCED_FROM_PROVIDER)
                    }

                    else -> {
                        return@forEach
                    }
                }
                applied++
            }
        }

        instance.markSynced()
        statements.save(instance)
        return applied
    }

    @Transactional(readOnly = true)
    fun exportGrades(filter: GradeExportFilter): GradeExportResponse {
        val allStatements = statements.findAll()

        val filteredStatements =
            allStatements.filter { s ->
                (filter.statementIds.isEmpty() || s.id in filter.statementIds) &&
                    (!filter.onlySynced || s.status == StatementStatus.SYNCED) &&
                    (filter.offeringIds.isEmpty() || s.disciplineOfferingId in filter.offeringIds)
            }

        val distinctOfferingIds = filteredStatements.map { it.disciplineOfferingId }.toSet()
        val offeringMap =
            distinctOfferingIds
                .mapNotNull { id -> offerings.findByIdOrNull(id)?.let { id to it } }
                .toMap()

        val studentMap = linkedMapOf<Long, Pair<String, MutableList<DisciplineGrades>>>()

        filteredStatements.forEach { statement ->
            val offering = offeringMap[statement.disciplineOfferingId]

            if (filter.academicYear != null && offering?.academicYear != filter.academicYear) return@forEach
            if (filter.semester != null && offering?.semester != filter.semester) return@forEach

            val studentGradesInStatement = linkedMapOf<Long, Pair<String, MutableList<GradeEntry>>>()

            statement.sheets.forEach sheets@{ sheet ->

                val relevantBindings =
                    sheet.columnBindings.filter { b ->
                        filter.columnKinds.isEmpty() || b.columnKind in filter.columnKinds
                    }
                if (relevantBindings.isEmpty()) return@sheets

                sheet.rows
                    .filter { it.rowKind == RowKind.STUDENT }
                    .forEach rows@{ row ->
                        val studentId = row.studentId ?: return@rows
                        if (filter.studentIds.isNotEmpty() && studentId !in filter.studentIds) return@rows

                        val gradeEntries =
                            relevantBindings.mapNotNull { binding ->
                                val cell = row.findCell(binding.id!!) ?: return@mapNotNull null
                                val cellIsEmpty =
                                    cell.valueSource == CellValueSource.EMPTY &&
                                        cell.valueNumber == null &&
                                        cell.valueText == null &&
                                        cell.valueBoolean == null &&
                                        cell.valueDate == null &&
                                        cell.computedDisplay == null
                                if (cellIsEmpty && !filter.includeEmpty) return@mapNotNull null
                                GradeEntry(
                                    sheetTitle = sheet.title,
                                    columnTitle = binding.titleSnapshot,
                                    columnKind = binding.columnKind,
                                    value = cell.valueNumber,
                                    valueText = cell.valueText,
                                    valueBoolean = cell.valueBoolean,
                                    valueDate = cell.valueDate,
                                    computedDisplay = cell.computedDisplay,
                                    valueSource = cell.valueSource,
                                )
                            }

                        if (gradeEntries.isNotEmpty() || filter.includeEmpty) {
                            studentGradesInStatement
                                .getOrPut(studentId) { row.displayLabel to mutableListOf() }
                                .second
                                .addAll(gradeEntries)
                        }
                    }
            }

            studentGradesInStatement.forEach { (studentId, pair) ->
                val (displayLabel, gradeEntries) = pair
                val disc =
                    DisciplineGrades(
                        offeringId = statement.disciplineOfferingId,
                        disciplineTitle = offering?.title,
                        academicYear = offering?.academicYear,
                        semester = offering?.semester,
                        examType = offering?.examType,
                        statementId = statement.id!!,
                        grades = gradeEntries,
                    )
                studentMap
                    .getOrPut(studentId) { displayLabel to mutableListOf() }
                    .second
                    .add(disc)
            }
        }

        val studentCards =
            studentMap.map { (studentId, pair) ->
                StudentGradeCard(
                    studentId = studentId,
                    displayName = pair.first,
                    disciplines = pair.second,
                )
            }
        return GradeExportResponse(count = studentCards.size, students = studentCards)
    }

    private fun loadRequired(id: Long): StatementInstance =
        statements.findByIdOrNull(id)
            ?: throw NotFoundException("StatementInstance id=$id not found")
}

data class GenerateStatementCommand(
    val templateVersionId: Long,
    val disciplineOfferingId: Long,
    val mode: GenerationMode = GenerationMode.EXPORT,
    val title: String?,
    val createdBy: String?,
)
