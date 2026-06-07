package com.example.sheets.core.template.domain.repository

import com.example.sheets.core.template.domain.model.StatementTemplate

interface StatementTemplateRepository {
    fun save(template: StatementTemplate): StatementTemplate

    fun findByIdOrNull(id: Long): StatementTemplate?

    fun findByCode(code: String): StatementTemplate?

    fun findAll(): List<StatementTemplate>

    fun existsById(id: Long): Boolean

    fun deleteById(id: Long)
}
