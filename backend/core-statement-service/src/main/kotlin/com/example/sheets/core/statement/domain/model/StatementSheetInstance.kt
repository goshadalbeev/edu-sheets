package com.example.sheets.core.statement.domain.model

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
@Table(name = "statement_sheet_instances")
class StatementSheetInstance protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "statement_instance_id", nullable = false)
    var statement: StatementInstance? = null
        protected set

    @Column(name = "template_sheet_id", nullable = false)
    var templateSheetId: Long = 0
        protected set

    @Column(name = "title", nullable = false)
    var title: String = ""
        protected set

    @Column(name = "order_num", nullable = false)
    var orderNum: Int = 0
        protected set

    @Column(name = "external_sheet_key")
    var externalSheetKey: String? = null
        protected set

    @OneToMany(
        mappedBy = "sheet",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    @OrderBy("rowOrder ASC")
    @Fetch(FetchMode.SUBSELECT)
    private val _rows: MutableList<StatementRow> = mutableListOf()

    @OneToMany(
        mappedBy = "sheet",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY,
    )
    @OrderBy("columnOrder ASC")
    @Fetch(FetchMode.SUBSELECT)
    private val _columnBindings: MutableList<StatementColumnBinding> = mutableListOf()

    val rows: List<StatementRow>
        get() = _rows.toList()

    val columnBindings: List<StatementColumnBinding>
        get() = _columnBindings.toList()

    internal fun attachTo(statement: StatementInstance) {
        this.statement = statement
    }

    fun addRow(row: StatementRow) {
        row.attachTo(this)
        _rows.add(row)
    }

    fun addColumnBinding(binding: StatementColumnBinding) {
        val duplicate = _columnBindings.any { it.bindingKey == binding.bindingKey }
        check(!duplicate) { "Binding key ${binding.bindingKey} already present on sheet $title" }
        binding.attachTo(this)
        _columnBindings.add(binding)
    }

    fun findBindingByKey(key: String): StatementColumnBinding? = _columnBindings.find { it.bindingKey == key }

    fun findBinding(bindingId: Long): StatementColumnBinding? = _columnBindings.find { it.id == bindingId }

    fun updateExternalKey(key: String?) {
        this.externalSheetKey = key
    }

    fun refreshSnapshot(title: String): Boolean {
        require(title.isNotBlank()) { "Sheet title must not be blank" }
        val normalizedTitle = title.trim()
        val changed = this.title != normalizedTitle
        this.title = normalizedTitle
        return changed
    }

    companion object {
        fun create(
            templateSheetId: Long,
            title: String,
            orderNum: Int,
        ): StatementSheetInstance {
            require(title.isNotBlank()) { "Sheet title must not be blank" }
            return StatementSheetInstance().apply {
                this.templateSheetId = templateSheetId
                this.title = title.trim()
                this.orderNum = orderNum
            }
        }
    }
}
