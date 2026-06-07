package com.example.sheets.core.academic.application

import com.example.sheets.core.academic.domain.model.DisciplineOffering
import com.example.sheets.core.academic.domain.repository.AcademicGroupRepository
import com.example.sheets.core.academic.domain.repository.DisciplineOfferingRepository
import com.example.sheets.core.academic.domain.repository.TeacherRepository
import com.example.sheets.core.common.ExamType
import com.example.sheets.core.common.Semester
import com.example.sheets.core.common.exception.NotFoundException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional
class DisciplineOfferingApplicationService(
    private val offerings: DisciplineOfferingRepository,
    private val teachers: TeacherRepository,
    private val groups: AcademicGroupRepository,
) {
    fun create(command: CreateOfferingCommand): DisciplineOffering {
        command.teacherId?.let {
            if (!teachers.existsById(it)) throw NotFoundException("Teacher id=$it not found")
        }
        val offering =
            DisciplineOffering.create(
                title = command.title,
                faculty = command.faculty,
                semester = command.semester,
                academicYear = command.academicYear,
                teacherId = command.teacherId,
                examType = command.examType,
                description = command.description,
            )
        return offerings.save(offering)
    }

    fun update(
        id: Long,
        command: UpdateOfferingCommand,
    ): DisciplineOffering {
        val offering = loadRequired(id)
        command.title?.let { offering.rename(it) }
        if (command.hasFacultyUpdate) {
            offering.updateFaculty(command.faculty)
        }
        if (command.hasDescriptionUpdate) {
            offering.updateDescription(command.description)
        }
        if (command.hasTeacherUpdate) {
            command.teacherId?.let {
                if (!teachers.existsById(it)) throw NotFoundException("Teacher id=$it not found")
            }
            offering.assignTeacher(command.teacherId)
        }
        if (command.hasExamTypeUpdate) {
            offering.changeExamType(command.examType)
        }
        command.archive?.let { if (it) offering.archive() }
        return offerings.save(offering)
    }

    fun attachGroup(
        offeringId: Long,
        groupId: Long,
    ): DisciplineOffering {
        val offering = loadRequired(offeringId)
        if (!groups.existsById(groupId)) {
            throw NotFoundException("AcademicGroup id=$groupId not found")
        }
        offering.attachGroup(groupId)
        return offerings.save(offering)
    }

    fun detachGroup(
        offeringId: Long,
        groupId: Long,
    ): DisciplineOffering {
        val offering = loadRequired(offeringId)
        offering.detachGroup(groupId)
        return offerings.save(offering)
    }

    @Transactional(readOnly = true)
    fun findById(id: Long): DisciplineOffering = loadRequired(id)

    @Transactional(readOnly = true)
    fun findAll(): List<DisciplineOffering> = offerings.findAll()

    fun delete(id: Long) {
        if (!offerings.existsById(id)) return
        offerings.deleteById(id)
    }

    private fun loadRequired(id: Long): DisciplineOffering =
        offerings.findByIdOrNull(id)
            ?: throw NotFoundException("DisciplineOffering id=$id not found")
}

data class CreateOfferingCommand(
    val title: String,
    val faculty: String?,
    val semester: Semester,
    val academicYear: String,
    val teacherId: Long?,
    val examType: ExamType?,
    val description: String?,
)

data class UpdateOfferingCommand(
    val title: String?,
    val faculty: String?,
    val hasFacultyUpdate: Boolean,
    val teacherId: Long?,
    val hasTeacherUpdate: Boolean,
    val examType: ExamType?,
    val hasExamTypeUpdate: Boolean,
    val description: String?,
    val hasDescriptionUpdate: Boolean,
    val archive: Boolean?,
)
