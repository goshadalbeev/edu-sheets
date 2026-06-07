package com.example.sheets.core.statement.domain.model

import com.example.sheets.core.common.GenerationMode
import com.example.sheets.core.common.StatementStatus
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "statement_instances")
class StatementInstance protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @Column(name = "template_version_id", nullable = false)
    var templateVersionId: Long = 0
        protected set

    @Column(name = "discipline_offering_id", nullable = false)
    var disciplineOfferingId: Long = 0
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: StatementStatus = StatementStatus.DRAFT
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "generation_mode", nullable = false)
    var generationMode: GenerationMode = GenerationMode.EXPORT
        protected set

    @Column(name = "title")
    var title: String? = null
        protected set

    @Column(name = "created_by")
    var createdBy: String? = null
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
        protected set

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
        protected set

    @OneToMany(
        mappedBy = "statement",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    @OrderBy("orderNum ASC")
    private val _sheets: MutableList<StatementSheetInstance> = mutableListOf()

    val sheets: List<StatementSheetInstance>
        get() = _sheets.toList()

    fun addSheet(sheet: StatementSheetInstance) {
        sheet.attachTo(this)
        _sheets.add(sheet)
        touch()
    }

    fun findSheet(sheetId: Long): StatementSheetInstance? = _sheets.find { it.id == sheetId }

    fun findSheetByExternalKey(key: String): StatementSheetInstance? = _sheets.find { it.externalSheetKey == key }

    fun rename(title: String?) {
        this.title = title?.trim()?.takeIf { it.isNotBlank() }
        touch()
    }

    fun markCompiled() {
        transitionTo(StatementStatus.COMPILED)
    }

    fun markExported() {
        transitionTo(StatementStatus.EXPORTED)
    }

    fun markSynced() {
        transitionTo(StatementStatus.SYNCED)
    }

    fun markFailed() {
        transitionTo(StatementStatus.FAILED)
    }

    fun archive() {
        this.status = StatementStatus.ARCHIVED
        touch()
    }

    fun refreshTemplateContentSnapshots(
        sheetTitlesByTemplateSheetId: Map<Long, String>,
        columnSnapshotsByTemplateColumnId: Map<Long, Pair<String, Boolean>>,
    ): Int {
        var changed = 0
        sheets.forEach { sheet ->
            sheetTitlesByTemplateSheetId[sheet.templateSheetId]?.let { title ->
                if (sheet.refreshSnapshot(title)) changed++
            }
            sheet.columnBindings.forEach { binding ->
                columnSnapshotsByTemplateColumnId[binding.templateColumnId]?.let { (title, editable) ->
                    if (binding.refreshSnapshot(title, editable)) changed++
                }
            }
        }
        if (changed > 0) touch()
        return changed
    }

    private fun transitionTo(new: StatementStatus) {
        this.status = new
        touch()
    }

    private fun touch() {
        this.updatedAt = Instant.now()
    }

    companion object {
        fun create(
            templateVersionId: Long,
            disciplineOfferingId: Long,
            mode: GenerationMode,
            title: String?,
            createdBy: String?,
        ): StatementInstance {
            require(templateVersionId > 0) { "templateVersionId must be set" }
            require(disciplineOfferingId > 0) { "disciplineOfferingId must be set" }
            return StatementInstance().apply {
                this.templateVersionId = templateVersionId
                this.disciplineOfferingId = disciplineOfferingId
                this.generationMode = mode
                this.title = title?.trim()?.takeIf { it.isNotBlank() }
                this.createdBy = createdBy?.trim()?.takeIf { it.isNotBlank() }
                this.status = StatementStatus.DRAFT
                val now = Instant.now()
                this.createdAt = now
                this.updatedAt = now
            }
        }
    }
}
