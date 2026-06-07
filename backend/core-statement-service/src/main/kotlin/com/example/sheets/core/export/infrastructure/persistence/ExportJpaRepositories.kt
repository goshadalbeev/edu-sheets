package com.example.sheets.core.export.infrastructure.persistence

import com.example.sheets.core.export.contract.ProviderType
import com.example.sheets.core.export.domain.model.ExportJob
import com.example.sheets.core.export.domain.model.StatementExport
import com.example.sheets.core.export.domain.repository.ExportJobRepository
import com.example.sheets.core.export.domain.repository.StatementExportRepository
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.Instant

@Repository
interface ExportJobJpaRepository :
    ExportJobRepository,
    JpaRepository<ExportJob, Long> {
    @Query("SELECT j FROM ExportJob j WHERE j.id = :id")
    override fun findByIdOrNull(
        @Param("id") id: Long,
    ): ExportJob?

    override fun findByStatementInstanceId(statementInstanceId: Long): List<ExportJob>

    @Query(
        "SELECT j FROM ExportJob j WHERE j.statementInstanceId = :sid " +
            "AND j.status IN (com.example.sheets.core.export.contract.ExportJobStatus.CREATED, " +
            "com.example.sheets.core.export.contract.ExportJobStatus.QUEUED, " +
            "com.example.sheets.core.export.contract.ExportJobStatus.RUNNING)",
    )
    override fun findActiveForStatement(
        @Param("sid") statementInstanceId: Long,
    ): List<ExportJob>

    @Query(
        "SELECT j FROM ExportJob j WHERE j.status IN " +
            "(com.example.sheets.core.export.contract.ExportJobStatus.QUEUED, " +
            "com.example.sheets.core.export.contract.ExportJobStatus.RUNNING) " +
            "AND j.requestedAt < :olderThan",
    )
    override fun findStaleActiveJobs(
        @Param("olderThan") olderThan: Instant,
    ): List<ExportJob>
}

@Repository
interface StatementExportJpaRepository :
    StatementExportRepository,
    JpaRepository<StatementExport, Long> {
    @Query("SELECT s FROM StatementExport s WHERE s.id = :id")
    override fun findByIdOrNull(
        @Param("id") id: Long,
    ): StatementExport?

    override fun findByStatementInstanceIdAndProviderType(
        statementInstanceId: Long,
        providerType: ProviderType,
    ): StatementExport?

    override fun findByStatementInstanceId(statementInstanceId: Long): List<StatementExport>
}
