package com.example.sheets.core.academic.infrastructure.persistence

import com.example.sheets.core.academic.domain.model.DisciplineOffering
import com.example.sheets.core.academic.domain.repository.DisciplineOfferingRepository
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface DisciplineOfferingJpaRepository :
    DisciplineOfferingRepository,
    JpaRepository<DisciplineOffering, Long> {
    @EntityGraph(attributePaths = ["_groupLinks"])
    @Query("SELECT d FROM DisciplineOffering d WHERE d.id = :id")
    override fun findByIdOrNull(
        @Param("id") id: Long,
    ): DisciplineOffering?

    @EntityGraph(attributePaths = ["_groupLinks"])
    override fun findAll(): List<DisciplineOffering>
}
