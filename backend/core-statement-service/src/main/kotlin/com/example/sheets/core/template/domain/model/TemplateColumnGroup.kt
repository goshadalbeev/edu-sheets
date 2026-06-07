package com.example.sheets.core.template.domain.model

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

@Entity
@Table(name = "template_column_groups")
class TemplateColumnGroup protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_sheet_id", nullable = false)
    var sheet: TemplateSheet? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_group_id")
    var parent: TemplateColumnGroup? = null
        protected set

    @Column(name = "title", nullable = false)
    var title: String = ""
        protected set

    @Column(name = "order_num", nullable = false)
    var orderNum: Int = 0
        protected set

    @Column(name = "collapsed_by_default", nullable = false)
    var collapsedByDefault: Boolean = false
        protected set

    @Column(name = "primary_column_id")
    var primaryColumnId: Long? = null
        protected set

    @OneToMany(
        mappedBy = "group",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    @OrderBy("orderNum ASC")
    private val _groupColumns: MutableList<TemplateGroupColumn> = mutableListOf()

    val groupColumns: List<TemplateGroupColumn>
        get() = _groupColumns.toList()

    internal fun attachTo(sheet: TemplateSheet) {
        this.sheet = sheet
    }

    fun assignParent(parent: TemplateColumnGroup?) {
        this.parent = parent
    }

    fun rename(newTitle: String) {
        require(newTitle.isNotBlank()) { "Group title must not be blank" }
        this.title = newTitle.trim()
    }

    fun reorder(orderNum: Int) {
        this.orderNum = orderNum
    }

    fun updateCollapse(collapsed: Boolean) {
        this.collapsedByDefault = collapsed
    }

    fun setPrimaryColumn(columnId: Long?) {
        this.primaryColumnId = columnId
    }

    fun addColumn(
        column: TemplateColumn,
        orderNum: Int,
    ) {
        val already = _groupColumns.any { it.columnId == column.id }
        if (already) return
        val link = TemplateGroupColumn.create(this, column, orderNum)
        _groupColumns.add(link)
    }

    fun removeColumn(columnId: Long) {
        _groupColumns.removeIf { it.columnId == columnId }
    }

    companion object {
        fun create(
            title: String,
            orderNum: Int,
            collapsedByDefault: Boolean,
            primaryColumnId: Long?,
        ): TemplateColumnGroup {
            require(title.isNotBlank()) { "Group title must not be blank" }
            return TemplateColumnGroup().apply {
                this.title = title.trim()
                this.orderNum = orderNum
                this.collapsedByDefault = collapsedByDefault
                this.primaryColumnId = primaryColumnId
            }
        }
    }
}
