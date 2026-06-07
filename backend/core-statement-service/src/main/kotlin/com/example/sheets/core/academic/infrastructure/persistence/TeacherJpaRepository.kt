package com.example.sheets.core.academic.infrastructure.persistence

import com.example.sheets.core.academic.domain.model.Teacher
import com.example.sheets.core.academic.domain.repository.TeacherRepository
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface TeacherJpaRepository :
    TeacherRepository,
    JpaRepository<Teacher, Long> {
    @Query("SELECT t FROM Teacher t WHERE t.id = :id")
    override fun findByIdOrNull(
        @Param("id") id: Long,
    ): Teacher?

    override fun findByEmailIgnoreCase(email: String): Teacher?
}
