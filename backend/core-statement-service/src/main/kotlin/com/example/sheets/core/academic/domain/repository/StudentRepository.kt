package com.example.sheets.core.academic.domain.repository

import com.example.sheets.core.academic.domain.model.Student
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable

interface StudentRepository {
    fun save(student: Student): Student

    fun findByIdOrNull(id: Long): Student?

    fun findAllByIds(ids: Collection<Long>): List<Student>

    fun findAll(): List<Student>

    fun existsById(id: Long): Boolean

    fun deleteById(id: Long)

    fun deleteAllByIdIn(ids: Collection<Long>)

    fun findByEmailIgnoreCase(email: String): Student?

    fun findPagedFiltered(
        q: String?,
        active: Boolean?,
        groupId: Long?,
        pageable: Pageable,
    ): Page<Student>

    fun countByActive(active: Boolean): Long

    fun countWithEmail(): Long

    fun countOrphans(): Long
}
