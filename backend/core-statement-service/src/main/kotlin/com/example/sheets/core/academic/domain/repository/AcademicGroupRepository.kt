package com.example.sheets.core.academic.domain.repository

import com.example.sheets.core.academic.domain.model.AcademicGroup
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable

interface AcademicGroupRepository {
    fun save(group: AcademicGroup): AcademicGroup

    fun findByIdOrNull(id: Long): AcademicGroup?

    fun findByCode(code: String): AcademicGroup?

    fun findAllByIds(ids: Collection<Long>): List<AcademicGroup>

    fun findAll(): List<AcademicGroup>

    fun existsById(id: Long): Boolean

    fun deleteById(id: Long)

    fun findPagedFiltered(
        q: String?,
        faculty: String?,
        pageable: Pageable,
    ): Page<AcademicGroup>

    fun findStudentGroupCodes(studentIds: Collection<Long>): List<Array<Any>>

    fun countWithoutActiveMembers(): Long
}
