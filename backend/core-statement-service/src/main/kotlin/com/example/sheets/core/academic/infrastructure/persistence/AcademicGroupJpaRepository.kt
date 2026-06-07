package com.example.sheets.core.academic.infrastructure.persistence

import com.example.sheets.core.academic.domain.model.AcademicGroup
import com.example.sheets.core.academic.domain.repository.AcademicGroupRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface AcademicGroupJpaRepository :
    AcademicGroupRepository,
    JpaRepository<AcademicGroup, Long> {
    @EntityGraph(attributePaths = ["_memberships"])
    @Query("SELECT g FROM AcademicGroup g WHERE g.id = :id")
    override fun findByIdOrNull(
        @Param("id") id: Long,
    ): AcademicGroup?

    @EntityGraph(attributePaths = ["_memberships"])
    @Query("SELECT g FROM AcademicGroup g WHERE g.id IN :ids")
    override fun findAllByIds(
        @Param("ids") ids: Collection<Long>,
    ): List<AcademicGroup>

    @EntityGraph(attributePaths = ["_memberships"])
    override fun findAll(): List<AcademicGroup>

    @EntityGraph(attributePaths = ["_memberships"])
    override fun findByCode(code: String): AcademicGroup?

    @EntityGraph(attributePaths = ["_memberships"])
    @Query(
        value = """
            SELECT g FROM AcademicGroup g
            WHERE (:q IS NULL
                   OR LOWER(g.code) LIKE LOWER(CONCAT('%', cast(:q as string), '%'))
                   OR LOWER(g.title) LIKE LOWER(CONCAT('%', cast(:q as string), '%')))
              AND (:faculty IS NULL OR LOWER(COALESCE(g.faculty, '')) LIKE LOWER(CONCAT('%', cast(:faculty as string), '%')))
        """,
        countQuery = """
            SELECT COUNT(g) FROM AcademicGroup g
            WHERE (:q IS NULL
                   OR LOWER(g.code) LIKE LOWER(CONCAT('%', cast(:q as string), '%'))
                   OR LOWER(g.title) LIKE LOWER(CONCAT('%', cast(:q as string), '%')))
              AND (:faculty IS NULL OR LOWER(COALESCE(g.faculty, '')) LIKE LOWER(CONCAT('%', cast(:faculty as string), '%')))
        """,
    )
    override fun findPagedFiltered(
        @Param("q") q: String?,
        @Param("faculty") faculty: String?,
        pageable: Pageable,
    ): Page<AcademicGroup>

    @Query(
        """
        SELECT m.studentId, g.code
        FROM AcademicGroup g JOIN g._memberships m
        WHERE m.studentId IN :studentIds
          AND m.active = true
        ORDER BY g.code
    """,
    )
    override fun findStudentGroupCodes(
        @Param("studentIds") studentIds: Collection<Long>,
    ): List<Array<Any>>

    @Query(
        """
        SELECT COUNT(g) FROM AcademicGroup g
        WHERE NOT EXISTS (
            SELECT 1 FROM GroupMembership m
            WHERE m.group.id = g.id AND m.active = true
        )
    """,
    )
    override fun countWithoutActiveMembers(): Long
}
