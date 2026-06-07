package com.example.sheets.core.academic.infrastructure.persistence

import com.example.sheets.core.academic.domain.model.Student
import com.example.sheets.core.academic.domain.repository.StudentRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface StudentJpaRepository :
    StudentRepository,
    JpaRepository<Student, Long> {
    @Query("SELECT s FROM Student s WHERE s.id = :id")
    override fun findByIdOrNull(
        @Param("id") id: Long,
    ): Student?

    @Query("SELECT s FROM Student s WHERE s.id IN :ids")
    override fun findAllByIds(
        @Param("ids") ids: Collection<Long>,
    ): List<Student>

    override fun findByEmailIgnoreCase(email: String): Student?

    @Modifying
    @Query("DELETE FROM Student s WHERE s.id IN :ids")
    override fun deleteAllByIdIn(
        @Param("ids") ids: Collection<Long>,
    )

    @Query(
        value = """
            SELECT s FROM Student s
            WHERE (:q IS NULL
                   OR LOWER(s.fullName) LIKE LOWER(CONCAT('%', cast(:q as string), '%'))
                   OR LOWER(COALESCE(s.email, '')) LIKE LOWER(CONCAT('%', cast(:q as string), '%')))
              AND (:active IS NULL OR s.active = :active)
              AND (:groupId IS NULL OR EXISTS (
                    SELECT 1 FROM GroupMembership m
                    WHERE m.studentId = s.id
                      AND m.group.id = :groupId
                      AND m.active = true
              ))
        """,
        countQuery = """
            SELECT COUNT(s) FROM Student s
            WHERE (:q IS NULL
                   OR LOWER(s.fullName) LIKE LOWER(CONCAT('%', cast(:q as string), '%'))
                   OR LOWER(COALESCE(s.email, '')) LIKE LOWER(CONCAT('%', cast(:q as string), '%')))
              AND (:active IS NULL OR s.active = :active)
              AND (:groupId IS NULL OR EXISTS (
                    SELECT 1 FROM GroupMembership m
                    WHERE m.studentId = s.id
                      AND m.group.id = :groupId
                      AND m.active = true
              ))
        """,
    )
    override fun findPagedFiltered(
        @Param("q") q: String?,
        @Param("active") active: Boolean?,
        @Param("groupId") groupId: Long?,
        pageable: Pageable,
    ): Page<Student>

    @Query("SELECT COUNT(s) FROM Student s WHERE s.active = :active")
    override fun countByActive(
        @Param("active") active: Boolean,
    ): Long

    @Query("SELECT COUNT(s) FROM Student s WHERE s.email IS NOT NULL AND s.email <> ''")
    override fun countWithEmail(): Long

    @Query(
        """
        SELECT COUNT(s) FROM Student s
        WHERE NOT EXISTS (
            SELECT 1 FROM GroupMembership m
            WHERE m.studentId = s.id AND m.active = true
        )
    """,
    )
    override fun countOrphans(): Long
}
