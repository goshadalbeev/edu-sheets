package com.example.sheets.core.statement.infrastructure.persistence

import com.example.sheets.core.statement.domain.model.StatementCellAttempt
import com.example.sheets.core.statement.domain.repository.StatementCellAttemptRepository
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface StatementCellAttemptJpaRepository :
    StatementCellAttemptRepository,
    JpaRepository<StatementCellAttempt, Long> {
    @Query("SELECT a FROM StatementCellAttempt a WHERE a.cell.id = :cellId ORDER BY a.attemptIndex ASC")
    override fun findByCellId(
        @Param("cellId") cellId: Long,
    ): List<StatementCellAttempt>

    @Query("SELECT a FROM StatementCellAttempt a WHERE a.cell.id = :cellId AND a.attemptIndex = :idx")
    override fun findByCellIdAndAttemptIndex(
        @Param("cellId") cellId: Long,
        @Param("idx") attemptIndex: Int,
    ): StatementCellAttempt?

    @Modifying
    @Query("DELETE FROM StatementCellAttempt a WHERE a.cell.id = :cellId")
    override fun deleteByCellId(
        @Param("cellId") cellId: Long,
    )
}
