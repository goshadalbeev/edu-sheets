package com.example.sheets.core.template.domain.model

import com.example.sheets.core.common.TemplateStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "statement_templates")
class StatementTemplate protected constructor() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @Column(name = "code", nullable = false, unique = true)
    var code: String = ""
        protected set

    @Column(name = "title", nullable = false)
    var title: String = ""
        protected set

    @Column(name = "description")
    var description: String? = null
        protected set

    @Column(name = "author_name")
    var authorName: String? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: TemplateStatus = TemplateStatus.DRAFT
        protected set

    @Column(name = "current_version_id")
    var currentVersionId: Long? = null
        protected set

    @Column(name = "is_system", nullable = false)
    var isSystem: Boolean = false
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
        protected set

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
        protected set

    fun rename(newTitle: String) {
        require(newTitle.isNotBlank()) { "Template title must not be blank" }
        requireNotArchived()
        requireNotSystem("переименовать")
        this.title = newTitle.trim()
        touch()
    }

    fun updateDescription(description: String?) {
        requireNotArchived()
        requireNotSystem("изменить описание")
        this.description = description?.trim()?.takeIf { it.isNotBlank() }
        touch()
    }

    fun updateAuthor(authorName: String?) {
        requireNotArchived()
        requireNotSystem("изменить автора")
        this.authorName = authorName?.trim()?.takeIf { it.isNotBlank() }
        touch()
    }

    fun markPublished(versionId: Long) {
        requireNotArchived()
        this.currentVersionId = versionId
        if (status == TemplateStatus.DRAFT) {
            status = TemplateStatus.PUBLISHED
        }
        touch()
    }

    fun archive() {
        requireNotSystem("архивировать")
        this.status = TemplateStatus.ARCHIVED
        touch()
    }

    fun unarchive() {
        check(status == TemplateStatus.ARCHIVED) { "Template is not archived" }
        status = if (currentVersionId != null) TemplateStatus.PUBLISHED else TemplateStatus.DRAFT
        touch()
    }

    fun markSystem() {
        check(id == null) {
            "markSystem() must be called before the template is persisted (id is already assigned)"
        }
        this.isSystem = true
    }

    private fun requireNotArchived() {
        check(status != TemplateStatus.ARCHIVED) { "Template is archived and cannot be modified" }
    }

    private fun requireNotSystem(action: String) {
        if (isSystem) {
            throw com.example.sheets.core.common.exception.ConflictException(
                "Системный шаблон '$title' нельзя $action. Создайте копию через «Скопировать как мой».",
            )
        }
    }

    private fun touch() {
        this.updatedAt = Instant.now()
    }

    companion object {
        fun create(
            code: String,
            title: String,
            description: String?,
            authorName: String?,
        ): StatementTemplate {
            require(code.isNotBlank()) { "Template code must not be blank" }
            require(title.isNotBlank()) { "Template title must not be blank" }
            return StatementTemplate().apply {
                this.code = code.trim()
                this.title = title.trim()
                this.description = description?.trim()?.takeIf { it.isNotBlank() }
                this.authorName = authorName?.trim()?.takeIf { it.isNotBlank() }
                this.status = TemplateStatus.DRAFT
                val now = Instant.now()
                this.createdAt = now
                this.updatedAt = now
            }
        }
    }
}
