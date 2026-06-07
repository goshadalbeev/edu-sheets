package com.example.sheets.core.template.domain.model

import com.example.sheets.core.common.TemplateVersionStatus
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import org.hibernate.annotations.Fetch
import org.hibernate.annotations.FetchMode

@Entity
@Table(name = "template_sheets")
class TemplateSheet protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_version_id", nullable = false)
    var templateVersion: StatementTemplateVersion? = null
        protected set

    @Column(name = "title", nullable = false)
    var title: String = ""
        protected set

    @Column(name = "order_num", nullable = false)
    var orderNum: Int = 0
        protected set

    @Column(name = "settings_json", columnDefinition = "text")
    var settingsJson: String? = null
        protected set

    @OneToMany(
        mappedBy = "sheet",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    @OrderBy("orderNum ASC")
    @Fetch(FetchMode.SUBSELECT)
    private val _columns: MutableList<TemplateColumn> = mutableListOf()

    @OneToMany(
        mappedBy = "sheet",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    @OrderBy("orderNum ASC")
    @Fetch(FetchMode.SUBSELECT)
    private val _columnGroups: MutableList<TemplateColumnGroup> = mutableListOf()

    val columns: List<TemplateColumn>
        get() = _columns.toList()

    val columnGroups: List<TemplateColumnGroup>
        get() = _columnGroups.toList()

    internal fun attachTo(version: StatementTemplateVersion) {
        this.templateVersion = version
    }

    fun rename(newTitle: String) {
        require(newTitle.isNotBlank()) { "Sheet title must not be blank" }
        requireDraftOrPublishedContentVersion()
        this.title = newTitle.trim()
    }

    fun reorder(newOrder: Int) {
        requireDraftVersion()
        this.orderNum = newOrder
    }

    fun addColumn(column: TemplateColumn) {
        requireDraftVersion()
        if (_columns.any { it.columnKey == column.columnKey }) {
            val maxNumeric = _columns.mapNotNull { it.columnKey.toIntOrNull() }.maxOrNull() ?: 0
            column.reassignKey((maxNumeric + 1).toString())
        }
        column.attachTo(this)
        _columns.add(column)
    }

    fun removeColumn(column: TemplateColumn) {
        requireDraftVersion()
        _columns.remove(column)
    }

    fun findColumn(columnId: Long): TemplateColumn? = _columns.find { it.id == columnId }

    fun findColumnByKey(columnKey: String): TemplateColumn? = _columns.find { it.columnKey == columnKey }

    fun addColumnGroup(group: TemplateColumnGroup) {
        requireDraftVersion()
        group.attachTo(this)
        _columnGroups.add(group)
    }

    fun removeColumnGroup(group: TemplateColumnGroup) {
        requireDraftVersion()
        _columnGroups.remove(group)
    }

    fun forceResetColumnGroups() {
        _columnGroups.clear()
    }

    fun forceAddColumnGroup(group: TemplateColumnGroup) {
        group.attachTo(this)
        _columnGroups.add(group)
    }

    fun findColumnGroup(groupId: Long): TemplateColumnGroup? = _columnGroups.find { it.id == groupId }

    private fun requireDraftVersion() {
        val version = requireNotNull(templateVersion) { "Sheet is detached from version" }
        version.requireDraft()
    }

    private fun requireDraftOrPublishedContentVersion() {
        val version = requireNotNull(templateVersion) { "Sheet is detached from version" }
        check(version.status == TemplateVersionStatus.DRAFT || version.status == TemplateVersionStatus.PUBLISHED) {
            "Sheet title is not editable in status=${version.status}"
        }
    }

    companion object {
        fun create(
            title: String,
            orderNum: Int,
            settingsJson: String? = null,
        ): TemplateSheet {
            require(title.isNotBlank()) { "Sheet title must not be blank" }
            return TemplateSheet().apply {
                this.title = title.trim()
                this.orderNum = orderNum
                this.settingsJson = settingsJson
            }
        }
    }
}
