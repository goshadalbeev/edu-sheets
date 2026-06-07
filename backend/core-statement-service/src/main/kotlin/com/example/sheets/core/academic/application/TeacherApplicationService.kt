package com.example.sheets.core.academic.application

import com.example.sheets.core.academic.domain.model.Teacher
import com.example.sheets.core.academic.domain.repository.DisciplineOfferingRepository
import com.example.sheets.core.academic.domain.repository.TeacherRepository
import com.example.sheets.core.common.exception.ConflictException
import com.example.sheets.core.common.exception.NotFoundException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional
class TeacherApplicationService(
    private val teachers: TeacherRepository,
    private val offerings: DisciplineOfferingRepository,
) {
    fun create(command: CreateTeacherCommand): Teacher {
        command.email?.let { email ->
            teachers.findByEmailIgnoreCase(email)?.let {
                throw ConflictException("Teacher with email=$email already exists (id=${it.id})")
            }
        }
        val teacher = Teacher.create(command.fullName, command.email, command.department)
        return teachers.save(teacher)
    }

    fun update(
        id: Long,
        command: UpdateTeacherCommand,
    ): Teacher {
        val teacher = loadRequired(id)
        command.fullName?.let { teacher.rename(it) }
        teacher.updateContactInfo(command.email ?: teacher.email, command.department ?: teacher.department)
        return teachers.save(teacher)
    }

    @Transactional(readOnly = true)
    fun findById(id: Long): Teacher = loadRequired(id)

    @Transactional(readOnly = true)
    fun findAll(): List<Teacher> = teachers.findAll()

    fun delete(id: Long) {
        if (!teachers.existsById(id)) return
        if (offerings.existsByTeacherId(id)) {
            throw ConflictException("Преподаватель id=$id привязан к одной или нескольким дисциплинам. Сначала снимите привязку.")
        }
        teachers.deleteById(id)
    }

    private fun loadRequired(id: Long): Teacher = teachers.findByIdOrNull(id) ?: throw NotFoundException("Teacher id=$id not found")
}

data class CreateTeacherCommand(
    val fullName: String,
    val email: String?,
    val department: String?,
)

data class UpdateTeacherCommand(
    val fullName: String?,
    val email: String?,
    val department: String?,
)
