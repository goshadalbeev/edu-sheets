package com.example.sheets.core.statement.domain.model

import com.example.sheets.core.common.RowKind
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.Table

@Entity
@Table(name = "statement_rows")
class StatementRow protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "statement_sheet_instance_id", nullable = false)
    var sheet: StatementSheetInstance? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "row_kind", nullable = false)
    var rowKind: RowKind = RowKind.STUDENT
        protected set

    @Column(name = "student_id")
    var studentId: Long? = null
        protected set

    @Column(name = "group_id")
    var groupId: Long? = null
        protected set

    @Column(name = "row_order", nullable = false)
    var rowOrder: Int = 0
        protected set

    @Column(name = "display_label", nullable = false)
    var displayLabel: String = ""
        protected set

    @OneToMany(
        mappedBy = "row",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    private val _cells: MutableList<StatementCell> = mutableListOf()

    val cells: List<StatementCell>
        get() = _cells.toList()

    internal fun attachTo(sheet: StatementSheetInstance) {
        this.sheet = sheet
    }

    fun addCell(cell: StatementCell) {
        cell.attachTo(this)
        _cells.add(cell)
    }

    fun findCell(bindingId: Long): StatementCell? = _cells.find { it.columnBinding?.id == bindingId }

    companion object {
        fun createStudent(
            studentId: Long,
            groupId: Long?,
            rowOrder: Int,
            displayLabel: String,
        ): StatementRow {
            require(displayLabel.isNotBlank()) { "Row label must not be blank" }
            return StatementRow().apply {
                this.rowKind = RowKind.STUDENT
                this.studentId = studentId
                this.groupId = groupId
                this.rowOrder = rowOrder
                this.displayLabel = displayLabel.trim()
            }
        }

        fun createSummary(
            rowOrder: Int,
            displayLabel: String,
        ): StatementRow {
            require(displayLabel.isNotBlank()) { "Row label must not be blank" }
            return StatementRow().apply {
                this.rowKind = RowKind.SUMMARY
                this.rowOrder = rowOrder
                this.displayLabel = displayLabel.trim()
            }
        }
    }
}
