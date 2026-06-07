package com.example.sheets.core.academic.domain.repository

import com.example.sheets.core.academic.domain.model.DisciplineOffering

interface DisciplineOfferingRepository {
    fun save(offering: DisciplineOffering): DisciplineOffering

    fun findByIdOrNull(id: Long): DisciplineOffering?

    fun findAll(): List<DisciplineOffering>

    fun existsById(id: Long): Boolean

    fun deleteById(id: Long)

    fun existsByTeacherId(teacherId: Long): Boolean
}
