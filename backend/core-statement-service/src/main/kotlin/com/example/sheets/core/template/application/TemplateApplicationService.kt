package com.example.sheets.core.template.application

import com.example.sheets.core.common.exception.ConflictException
import com.example.sheets.core.common.exception.NotFoundException
import com.example.sheets.core.template.domain.model.StatementTemplate
import com.example.sheets.core.template.domain.repository.StatementTemplateRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional
class TemplateApplicationService(
    private val templates: StatementTemplateRepository,
) {
    fun create(command: CreateTemplateCommand): StatementTemplate {
        require(!command.code.trim().startsWith(SYSTEM_CODE_PREFIX)) {
            "Код шаблона не может начинаться с '$SYSTEM_CODE_PREFIX' — это зарезервированный префикс системных шаблонов"
        }
        templates.findByCode(command.code)?.let {
            throw ConflictException("Template with code=${command.code} already exists (id=${it.id})")
        }
        val template =
            StatementTemplate.create(
                code = command.code,
                title = command.title,
                description = command.description,
                authorName = command.authorName,
            )
        return templates.save(template)
    }

    fun update(
        id: Long,
        command: UpdateTemplateCommand,
    ): StatementTemplate {
        val template = loadRequired(id)
        if (template.isSystem) {
            throw ConflictException(
                "Системный шаблон '${template.title}' нельзя редактировать. Создайте копию через «Скопировать как мой».",
            )
        }
        command.title?.let { template.rename(it) }
        if (command.hasDescriptionUpdate) template.updateDescription(command.description)
        if (command.hasAuthorUpdate) template.updateAuthor(command.authorName)
        return templates.save(template)
    }

    fun archive(id: Long): StatementTemplate {
        val template = loadRequired(id)
        template.archive()
        return templates.save(template)
    }

    fun restore(id: Long): StatementTemplate {
        val template = loadRequired(id)
        template.unarchive()
        return templates.save(template)
    }

    fun delete(id: Long) {
        val template = templates.findByIdOrNull(id) ?: throw NotFoundException("Template id=$id not found")
        if (template.isSystem) {
            throw ConflictException(
                "Системный шаблон '${template.title}' нельзя удалить. Создайте копию через «Скопировать как мой».",
            )
        }
        templates.deleteById(id)
    }

    fun cloneFrom(
        sourceId: Long,
        command: CloneTemplateCommand,
    ): StatementTemplate {
        val source = loadRequired(sourceId)
        val code =
            command.newCode?.trim()?.takeIf { it.isNotBlank() }
                ?: "${source.code}_COPY_${System.currentTimeMillis()}"
        if (code.startsWith(SYSTEM_CODE_PREFIX)) {
            throw ConflictException(
                "Код '$code' зарезервирован за системными шаблонами. Укажите другой.",
            )
        }
        templates.findByCode(code)?.let {
            throw ConflictException("Шаблон с кодом '$code' уже существует (id=${it.id})")
        }
        val title =
            command.newTitle?.trim()?.takeIf { it.isNotBlank() }
                ?: "${source.title} (копия)"
        val clone =
            StatementTemplate.create(
                code = code,
                title = title,
                description = source.description,
                authorName = command.authorName ?: source.authorName,
            )
        return templates.save(clone)
    }

    @Transactional(readOnly = true)
    fun findById(id: Long): StatementTemplate = loadRequired(id)

    @Transactional(readOnly = true)
    fun findAll(): List<StatementTemplate> = templates.findAll()

    private fun loadRequired(id: Long): StatementTemplate =
        templates.findByIdOrNull(id) ?: throw NotFoundException("Template id=$id not found")

    companion object {
        const val SYSTEM_CODE_PREFIX = "SYSTEM_"
    }
}

data class CreateTemplateCommand(
    val code: String,
    val title: String,
    val description: String?,
    val authorName: String?,
)

data class UpdateTemplateCommand(
    val title: String?,
    val description: String?,
    val hasDescriptionUpdate: Boolean,
    val authorName: String?,
    val hasAuthorUpdate: Boolean,
)

data class CloneTemplateCommand(
    val newCode: String?,
    val newTitle: String?,
    val authorName: String?,
)
