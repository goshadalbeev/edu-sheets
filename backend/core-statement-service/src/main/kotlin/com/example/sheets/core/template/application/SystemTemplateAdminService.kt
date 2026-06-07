package com.example.sheets.core.template.application

import com.example.sheets.core.template.domain.model.StatementTemplate
import com.example.sheets.core.template.domain.repository.StatementTemplateRepository
import com.example.sheets.core.template.infrastructure.bootstrap.SystemTemplateApplicator
import com.example.sheets.core.template.infrastructure.bootstrap.SystemTemplateSpec
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import com.example.sheets.core.common.exception.NotFoundException as NotFoundException

@Service
@Transactional
class SystemTemplateAdminService(
    private val applicator: SystemTemplateApplicator,
    private val templates: StatementTemplateRepository,
) {
    private val log = LoggerFactory.getLogger(SystemTemplateAdminService::class.java)

    fun seed(spec: SystemTemplateSpec): SystemTemplateApplicator.ApplyResult {
        log.info("REST seed: code='{}'", spec.code)
        return applicator.apply(spec)
    }

    fun reapply(spec: SystemTemplateSpec): SystemTemplateApplicator.ReapplyResult.Updated {
        log.info("REST reapply: code='{}'", spec.code)
        return when (val result = applicator.reapplySystemTemplateSpec(spec)) {
            is SystemTemplateApplicator.ReapplyResult.Updated -> {
                result
            }

            SystemTemplateApplicator.ReapplyResult.TemplateNotFound -> {
                throw NotFoundException("System template '${spec.code}' not found")
            }

            SystemTemplateApplicator.ReapplyResult.NoPublishedVersion -> {
                throw NotFoundException("System template '${spec.code}' has no published version")
            }
        }
    }

    fun delete(code: String) {
        val template =
            templates.findByCode(code)
                ?: throw NotFoundException("System template with code='$code' not found")
        log.warn("REST hard-delete: code='{}' (id={})", code, template.id)
        templates.deleteById(template.id!!)
    }

    @Transactional(readOnly = true)
    fun listAll(): List<StatementTemplate> = templates.findAll().filter { it.isSystem }
}
