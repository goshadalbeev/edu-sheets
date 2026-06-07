package com.example.sheets.core.statement.domain.repository

import com.example.sheets.core.statement.domain.model.StatementCellAttempt

interface StatementCellAttemptRepository {
    fun save(attempt: StatementCellAttempt): StatementCellAttempt

    fun findByCellId(cellId: Long): List<StatementCellAttempt>

    fun findByCellIdAndAttemptIndex(
        cellId: Long,
        attemptIndex: Int,
    ): StatementCellAttempt?

    fun deleteByCellId(cellId: Long)
}
