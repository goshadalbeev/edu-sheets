package com.example.sheets.core.template.infrastructure.persistence

import com.example.sheets.core.template.domain.model.StatementTemplate
import com.example.sheets.core.template.domain.repository.StatementTemplateRepository
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface StatementTemplateJpaRepository :
    StatementTemplateRepository,
    JpaRepository<StatementTemplate, Long> {
    @Query("SELECT s FROM StatementTemplate s WHERE s.id = :id")
    override fun findByIdOrNull(
        @Param("id") id: Long,
    ): StatementTemplate?

    override fun findByCode(code: String): StatementTemplate?
}
