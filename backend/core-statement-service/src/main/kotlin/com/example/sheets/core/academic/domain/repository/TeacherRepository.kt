package com.example.sheets.core.academic.domain.repository

import com.example.sheets.core.academic.domain.model.Teacher

interface TeacherRepository {
    fun save(teacher: Teacher): Teacher

    fun findByIdOrNull(id: Long): Teacher?

    fun findAll(): List<Teacher>

    fun existsById(id: Long): Boolean

    fun deleteById(id: Long)

    fun findByEmailIgnoreCase(email: String): Teacher?
}
