package com.example.sheets.core.statement.domain.service

import com.example.sheets.core.common.CellValueSource
import com.example.sheets.core.common.DataType
import com.example.sheets.core.common.GradingMethod
import com.example.sheets.core.export.contract.AttemptAggregation
import com.example.sheets.core.statement.domain.model.StatementCell
import com.example.sheets.core.statement.domain.model.StatementCellAttempt

class AttemptAggregator {
    data class AggregatedValue(
        val valueText: String? = null,
        val valueNumber: Double? = null,
        val valueBoolean: Boolean? = null,
        val source: CellValueSource = CellValueSource.EMPTY,
    ) {
        val isEmpty: Boolean get() = source == CellValueSource.EMPTY

        companion object {
            fun empty() = AggregatedValue()
        }
    }

    fun aggregate(
        aggregation: AttemptAggregation,
        attempts: List<StatementCellAttempt>,
        dataType: DataType? = null,
        gradingMethod: GradingMethod? = null,
    ): AggregatedValue {
        val sorted = attempts.sortedBy { it.attemptIndex }
        val filled = sorted.filter { it.isFilled() }

        return when (aggregation) {
            AttemptAggregation.LAST_FILLED -> {
                filled.lastOrNull()?.toValue() ?: AggregatedValue.empty()
            }

            AttemptAggregation.FIRST_FILLED -> {
                filled.firstOrNull()?.toValue() ?: AggregatedValue.empty()
            }

            AttemptAggregation.BEST -> {
                numericMax(filled)
            }

            AttemptAggregation.AVG -> {
                numericAvg(filled)
            }
        }
    }

    fun applyTo(
        cell: StatementCell,
        value: AggregatedValue,
    ) {
        if (value.isEmpty) {
            cell.setText(null, CellValueSource.EMPTY)
        } else {
            when {
                value.valueText != null -> cell.setText(value.valueText, value.source)
                value.valueNumber != null -> cell.setNumber(value.valueNumber, value.source)
                value.valueBoolean != null -> cell.setBoolean(value.valueBoolean, value.source)
            }
        }
    }

    private fun numericMax(filled: List<StatementCellAttempt>): AggregatedValue {
        val best =
            filled.mapNotNull { it.valueNumber }.maxOrNull()
                ?: return AggregatedValue.empty()
        return AggregatedValue(valueNumber = best, source = CellValueSource.FORMULA)
    }

    private fun numericAvg(filled: List<StatementCellAttempt>): AggregatedValue {
        val nums = filled.mapNotNull { it.valueNumber }
        if (nums.isEmpty()) return AggregatedValue.empty()
        val avg = nums.sum() / nums.size
        return AggregatedValue(valueNumber = avg, source = CellValueSource.FORMULA)
    }

    private fun StatementCellAttempt.toValue(): AggregatedValue =
        when {
            valueText != null -> AggregatedValue(valueText = valueText, source = valueSource)
            valueNumber != null -> AggregatedValue(valueNumber = valueNumber, source = valueSource)
            valueBoolean != null -> AggregatedValue(valueBoolean = valueBoolean, source = valueSource)
            else -> AggregatedValue.empty()
        }
}
