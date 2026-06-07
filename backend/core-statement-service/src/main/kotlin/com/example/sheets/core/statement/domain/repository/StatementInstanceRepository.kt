package com.example.sheets.core.statement.domain.repository

import com.example.sheets.core.statement.domain.model.StatementInstance

interface StatementInstanceRepository {
    fun save(instance: StatementInstance): StatementInstance

    fun findByIdOrNull(id: Long): StatementInstance?

    fun findAll(): List<StatementInstance>

    fun findByTemplateVersionId(templateVersionId: Long): List<StatementInstance>

    fun existsById(id: Long): Boolean

    fun deleteById(id: Long)
}
