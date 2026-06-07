package com.example.sheets.core.template.domain.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.io.Serializable

data class TemplateGroupColumnPk(
    val groupId: Long = 0,
    val columnId: Long = 0,
) : Serializable

@Entity
@Table(name = "template_group_columns")
@IdClass(TemplateGroupColumnPk::class)
class TemplateGroupColumn protected constructor() {
    @Id
    @Column(name = "group_id", nullable = false)
    var groupId: Long = 0
        protected set

    @Id
    @Column(name = "column_id", nullable = false)
    var columnId: Long = 0
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false, insertable = false, updatable = false)
    var group: TemplateColumnGroup? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "column_id", nullable = false, insertable = false, updatable = false)
    var column: TemplateColumn? = null
        protected set

    @Column(name = "order_num", nullable = false)
    var orderNum: Int = 0
        protected set

    fun reorder(orderNum: Int) {
        this.orderNum = orderNum
    }

    companion object {
        internal fun create(
            group: TemplateColumnGroup,
            column: TemplateColumn,
            orderNum: Int,
        ): TemplateGroupColumn {
            val groupId = requireNotNull(group.id) { "Group must be persisted before linking" }
            val columnId = requireNotNull(column.id) { "Column must be persisted before linking" }
            return TemplateGroupColumn().apply {
                this.groupId = groupId
                this.columnId = columnId
                this.group = group
                this.column = column
                this.orderNum = orderNum
            }
        }
    }
}
