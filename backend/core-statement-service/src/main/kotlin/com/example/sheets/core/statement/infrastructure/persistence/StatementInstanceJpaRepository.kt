package com.example.sheets.core.statement.infrastructure.persistence

import com.example.sheets.core.statement.domain.model.StatementInstance
import com.example.sheets.core.statement.domain.repository.StatementInstanceRepository
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface StatementInstanceJpaRepository :
    StatementInstanceRepository,
    JpaRepository<StatementInstance, Long> {
    @Query("SELECT s FROM StatementInstance s WHERE s.id = :id")
    override fun findByIdOrNull(
        @Param("id") id: Long,
    ): StatementInstance?

    @Query("SELECT s FROM StatementInstance s WHERE s.templateVersionId = :templateVersionId")
    override fun findByTemplateVersionId(
        @Param("templateVersionId") templateVersionId: Long,
    ): List<StatementInstance>
}
