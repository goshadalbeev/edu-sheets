package com.example.sheets.core.template.domain.model

import com.example.sheets.core.common.TemplateVersionStatus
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
import org.hibernate.annotations.Fetch
import org.hibernate.annotations.FetchMode
import java.time.Instant

@Entity
@Table(name = "statement_template_versions")
class StatementTemplateVersion protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @Column(name = "template_id", nullable = false)
    var templateId: Long = 0
        protected set

    @Column(name = "version_number", nullable = false)
    var versionNumber: Int = 0
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: TemplateVersionStatus = TemplateVersionStatus.DRAFT
        protected set

    @Column(name = "change_comment")
    var changeComment: String? = null
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
        protected set

    @Column(name = "created_by")
    var createdBy: String? = null
        protected set

    @Column(name = "parent_version_id")
    var parentVersionId: Long? = null
        protected set

    @Column(name = "metamodel_snapshot_json", columnDefinition = "text")
    var metamodelSnapshotJson: String? = null
        protected set

    @OneToMany(
        mappedBy = "templateVersion",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    @OrderBy("orderNum ASC")
    @Fetch(FetchMode.SUBSELECT)
    private val _sheets: MutableList<TemplateSheet> = mutableListOf()

    @OneToMany(
        mappedBy = "templateVersion",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    @Fetch(FetchMode.SUBSELECT)
    private val _formulas: MutableList<TemplateFormula> = mutableListOf()

    val sheets: List<TemplateSheet>
        get() = _sheets.toList()

    val formulas: List<TemplateFormula>
        get() = _formulas.toList()

    fun updateChangeComment(comment: String?) {
        requireDraft()
        this.changeComment = comment?.trim()?.takeIf { it.isNotBlank() }
    }

    fun storeMetamodelSnapshot(json: String?) {
        requireDraft()
        this.metamodelSnapshotJson = json
    }

    fun addSheet(sheet: TemplateSheet) {
        requireDraft()
        sheet.attachTo(this)
        _sheets.add(sheet)
    }

    fun removeSheet(sheet: TemplateSheet) {
        requireDraft()
        _sheets.remove(sheet)
    }

    fun findSheet(sheetId: Long): TemplateSheet? = _sheets.find { it.id == sheetId }

    fun addFormula(formula: TemplateFormula) {
        requireDraft()
        formula.attachTo(this)
        _formulas.add(formula)
    }

    fun removeFormula(formula: TemplateFormula) {
        requireDraft()
        _formulas.remove(formula)
    }

    fun publish() {
        check(status == TemplateVersionStatus.DRAFT) { "Only DRAFT version can be published" }
        this.status = TemplateVersionStatus.PUBLISHED
    }

    fun archive() {
        this.status = TemplateVersionStatus.ARCHIVED
    }

    fun requireDraft() {
        check(status == TemplateVersionStatus.DRAFT) {
            "Template version is not editable in status=$status"
        }
    }

    fun requirePublishedContentEditable() {
        check(status == TemplateVersionStatus.PUBLISHED) {
            "Only PUBLISHED version supports content-only updates (status=$status)"
        }
    }

    fun requireContentEditable() {
        check(status == TemplateVersionStatus.DRAFT || status == TemplateVersionStatus.PUBLISHED) {
            "Template version formatting is not editable in status=$status"
        }
    }

    companion object {
        fun createDraft(
            templateId: Long,
            versionNumber: Int,
            createdBy: String?,
            changeComment: String?,
            parentVersionId: Long? = null,
        ): StatementTemplateVersion {
            require(versionNumber > 0) { "Version number must be positive" }
            return StatementTemplateVersion().apply {
                this.templateId = templateId
                this.versionNumber = versionNumber
                this.status = TemplateVersionStatus.DRAFT
                this.changeComment = changeComment?.trim()?.takeIf { it.isNotBlank() }
                this.createdAt = Instant.now()
                this.createdBy = createdBy?.trim()?.takeIf { it.isNotBlank() }
                this.parentVersionId = parentVersionId
            }
        }
    }
}
