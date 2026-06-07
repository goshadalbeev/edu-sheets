package com.example.sheets.core.statement.domain.model

import com.example.sheets.core.common.CellValueSource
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
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.time.LocalDate

@Entity
@Table(name = "statement_cells")
class StatementCell protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "statement_row_id", nullable = false)
    var row: StatementRow? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "column_binding_id", nullable = false)
    var columnBinding: StatementColumnBinding? = null
        protected set

    @Column(name = "value_text", columnDefinition = "text")
    var valueText: String? = null
        protected set

    @Column(name = "value_number")
    var valueNumber: Double? = null
        protected set

    @Column(name = "value_boolean")
    var valueBoolean: Boolean? = null
        protected set

    @Column(name = "value_date")
    var valueDate: LocalDate? = null
        protected set

    @Column(name = "value_datetime")
    var valueDatetime: Instant? = null
        protected set

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "value_json", columnDefinition = "jsonb")
    var valueJson: String? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "value_source", nullable = false)
    var valueSource: CellValueSource = CellValueSource.EMPTY
        protected set

    @Column(name = "computed_display")
    var computedDisplay: String? = null
        protected set

    @Column(name = "last_updated_at", nullable = false)
    var lastUpdatedAt: Instant = Instant.now()
        protected set

    internal fun attachTo(row: StatementRow) {
        this.row = row
    }

    fun setText(
        value: String?,
        source: CellValueSource,
    ) {
        clearValues()
        this.valueText = value
        this.valueSource = source
        touch()
    }

    fun setNumber(
        value: Double?,
        source: CellValueSource,
    ) {
        clearValues()
        this.valueNumber = value
        this.valueSource = source
        touch()
    }

    fun setBoolean(
        value: Boolean?,
        source: CellValueSource,
    ) {
        clearValues()
        this.valueBoolean = value
        this.valueSource = source
        touch()
    }

    fun setDate(
        value: LocalDate?,
        source: CellValueSource,
    ) {
        clearValues()
        this.valueDate = value
        this.valueSource = source
        touch()
    }

    fun setDisplay(display: String?) {
        this.computedDisplay = display
        touch()
    }

    fun setComputedFromProvider(display: String?) {
        this.computedDisplay = display
        this.valueSource = CellValueSource.FORMULA
        touch()
    }

    private fun clearValues() {
        this.valueText = null
        this.valueNumber = null
        this.valueBoolean = null
        this.valueDate = null
        this.valueDatetime = null
        this.valueJson = null
    }

    private fun touch() {
        this.lastUpdatedAt = Instant.now()
    }

    companion object {
        fun empty(binding: StatementColumnBinding): StatementCell =
            StatementCell().apply {
                this.columnBinding = binding
                this.valueSource = CellValueSource.EMPTY
                this.lastUpdatedAt = Instant.now()
            }
    }
}
