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
@Table(name = "statement_cell_attempt")
class StatementCellAttempt protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "statement_cell_id", nullable = false)
    var cell: StatementCell? = null
        protected set

    @Column(name = "attempt_index", nullable = false)
    var attemptIndex: Int = 0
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

    @Column(name = "noted_at")
    var notedAt: LocalDate? = null
        protected set

    @Column(name = "note", columnDefinition = "text")
    var note: String? = null
        protected set

    @Column(name = "value_source", nullable = false)
    @Enumerated(EnumType.STRING)
    var valueSource: CellValueSource = CellValueSource.EMPTY
        protected set

    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now()
        protected set

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
        protected set

    fun isFilled(): Boolean =
        valueSource != CellValueSource.EMPTY &&
            (
                valueText != null ||
                    valueNumber != null ||
                    valueBoolean != null ||
                    valueDate != null ||
                    valueDatetime != null ||
                    valueJson != null
            )

    companion object {
        fun create(
            cell: StatementCell,
            attemptIndex: Int,
            valueText: String? = null,
            valueNumber: Double? = null,
            valueBoolean: Boolean? = null,
            valueDate: LocalDate? = null,
            valueDatetime: Instant? = null,
            valueJson: String? = null,
            notedAt: LocalDate? = null,
            note: String? = null,
            valueSource: CellValueSource = CellValueSource.SYNCED_FROM_PROVIDER,
        ): StatementCellAttempt {
            val attempt = StatementCellAttempt()
            attempt.cell = cell
            attempt.attemptIndex = attemptIndex
            attempt.valueText = valueText
            attempt.valueNumber = valueNumber
            attempt.valueBoolean = valueBoolean
            attempt.valueDate = valueDate
            attempt.valueDatetime = valueDatetime
            attempt.valueJson = valueJson
            attempt.notedAt = notedAt
            attempt.note = note
            attempt.valueSource = valueSource
            return attempt
        }
    }

    fun updateValues(
        valueText: String? = null,
        valueNumber: Double? = null,
        valueBoolean: Boolean? = null,
        valueDate: LocalDate? = null,
        valueDatetime: Instant? = null,
        valueJson: String? = null,
        notedAt: LocalDate? = null,
        note: String? = null,
        valueSource: CellValueSource = CellValueSource.SYNCED_FROM_PROVIDER,
    ) {
        this.valueText = valueText
        this.valueNumber = valueNumber
        this.valueBoolean = valueBoolean
        this.valueDate = valueDate
        this.valueDatetime = valueDatetime
        this.valueJson = valueJson
        this.notedAt = notedAt
        this.note = note
        this.valueSource = valueSource
        this.updatedAt = Instant.now()
    }
}
