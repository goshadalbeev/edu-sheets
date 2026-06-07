package com.example.sheets.core.export.domain.repository

import com.example.sheets.core.export.contract.ProviderType
import com.example.sheets.core.export.domain.model.ExportJob
import com.example.sheets.core.export.domain.model.StatementExport

interface ExportJobRepository {
    fun save(job: ExportJob): ExportJob

    fun findByIdOrNull(id: Long): ExportJob?

    fun findByStatementInstanceId(statementInstanceId: Long): List<ExportJob>

    fun findActiveForStatement(statementInstanceId: Long): List<ExportJob>

    fun findStaleActiveJobs(olderThan: java.time.Instant): List<ExportJob>

    fun findAll(): List<ExportJob>

    fun deleteById(id: Long)
}

interface StatementExportRepository {
    fun save(export: StatementExport): StatementExport

    fun findByIdOrNull(id: Long): StatementExport?

    fun findByStatementInstanceIdAndProviderType(
        statementInstanceId: Long,
        providerType: ProviderType,
    ): StatementExport?

    fun findByStatementInstanceId(statementInstanceId: Long): List<StatementExport>
}
