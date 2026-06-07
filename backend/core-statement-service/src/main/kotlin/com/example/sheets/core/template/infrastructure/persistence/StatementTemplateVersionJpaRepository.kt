package com.example.sheets.core.template.infrastructure.persistence

import com.example.sheets.core.template.domain.model.StatementTemplateVersion
import com.example.sheets.core.template.domain.repository.StatementTemplateVersionRepository
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface StatementTemplateVersionJpaRepository :
    StatementTemplateVersionRepository,
    JpaRepository<StatementTemplateVersion, Long> {
    @Query("SELECT s FROM StatementTemplateVersion s WHERE s.id = :id")
    override fun findByIdOrNull(
        @Param("id") id: Long,
    ): StatementTemplateVersion?

    override fun findByTemplateIdOrderByVersionNumberDesc(templateId: Long): List<StatementTemplateVersion>

    @Query(
        "SELECT MAX(v.versionNumber) FROM StatementTemplateVersion v WHERE v.templateId = :templateId",
    )
    override fun findLatestVersionNumber(
        @Param("templateId") templateId: Long,
    ): Int?
}
