package com.example.sheets.core.template.domain.repository

import com.example.sheets.core.template.domain.model.StatementTemplateVersion

interface StatementTemplateVersionRepository {
    fun save(version: StatementTemplateVersion): StatementTemplateVersion

    fun saveAndFlush(version: StatementTemplateVersion): StatementTemplateVersion

    fun findByIdOrNull(id: Long): StatementTemplateVersion?

    fun findAll(): List<StatementTemplateVersion>

    fun findByTemplateIdOrderByVersionNumberDesc(templateId: Long): List<StatementTemplateVersion>

    fun findLatestVersionNumber(templateId: Long): Int?

    fun existsById(id: Long): Boolean

    fun deleteById(id: Long)
}
