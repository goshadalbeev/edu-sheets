package com.example.sheets.core.template.infrastructure.bootstrap

import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component

@Component
@Order(10)
class SystemTemplatesSeeder(
    private val applicator: SystemTemplateApplicator,
) : ApplicationRunner {
    private val log = LoggerFactory.getLogger(SystemTemplatesSeeder::class.java)

    override fun run(args: ApplicationArguments?) {
        val specs = SystemTemplateCatalog.all

        log.info("Seeding {} system templates (pass A: create)...", specs.size)
        var created = 0
        var skipped = 0
        for (spec in specs) {
            val result = applicator.apply(spec)
            if (result is SystemTemplateApplicator.ApplyResult.Created) created++ else skipped++
        }
        log.info("System templates pass A done: {} created, {} already existed", created, skipped)

        log.info("Re-applying system template specs for {} system templates (pass B)...", specs.size)
        var specsUpdated = 0
        for (spec in specs) {
            val result = applicator.reapplySystemTemplateSpec(spec)
            if (result is SystemTemplateApplicator.ReapplyResult.Updated) {
                specsUpdated++
                log.debug(
                    "Spec updated for '{}': {} group(s), {} validation(s), {} conditional formatting rule(s)",
                    spec.code,
                    result.groupCount,
                    result.validationCount,
                    result.conditionalFormattingCount,
                )
            }
        }
        log.info(
            "System templates pass B done: specs reapplied for {}/{} templates",
            specsUpdated,
            specs.size,
        )
    }
}
