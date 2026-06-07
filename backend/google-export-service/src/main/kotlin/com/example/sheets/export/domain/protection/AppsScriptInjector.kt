package com.example.sheets.export.domain.protection

import com.google.api.client.googleapis.json.GoogleJsonResponseException
import com.google.api.services.script.Script
import com.google.api.services.script.model.Content
import com.google.api.services.script.model.CreateProjectRequest
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component

@Component
class AppsScriptInjector(
    @Value("\${google.protection.apps-script-enabled:true}")
    private val enabled: Boolean,
) {
    private val logger = LoggerFactory.getLogger(AppsScriptInjector::class.java)

    fun attachToSpreadsheet(
        script: Script,
        spreadsheetId: String,
        existingScriptId: String? = null,
        googleAccountEmail: String = "unknown",
    ): String? {
        if (!enabled) {
            logger.info("Apps Script injection disabled — skipping for $spreadsheetId")
            return null
        }

        return try {
            val scriptId =
                if (existingScriptId != null) {
                    logger.info("Updating Apps Script $existingScriptId for spreadsheet $spreadsheetId")
                    updateScriptContent(script, existingScriptId)
                    existingScriptId
                } else {
                    val project =
                        script
                            .projects()
                            .create(
                                CreateProjectRequest()
                                    .setTitle("EduSheets Guard")
                                    .setParentId(spreadsheetId),
                            ).execute()
                    val newScriptId = project.scriptId
                    logger.info("Created Apps Script project $newScriptId for spreadsheet $spreadsheetId")
                    updateScriptContent(script, newScriptId)
                    newScriptId
                }
            scriptId
        } catch (e: GoogleJsonResponseException) {
            if (e.statusCode == 403) {
                logger.warn(
                    "Apps Script API not enabled for Google account '{}'. " +
                        "Export succeeded but onEdit protection was NOT attached to {}. " +
                        "To fix: https://script.google.com/home/usersettings",
                    googleAccountEmail,
                    spreadsheetId,
                )
                throw AppsScriptApiNotEnabledException(googleAccountEmail)
            }
            logger.error("Failed to attach Apps Script to $spreadsheetId", e)
            throw e
        } catch (e: Exception) {
            logger.error("Failed to attach Apps Script to $spreadsheetId", e)
            throw e
        }
    }

    private fun updateScriptContent(
        script: Script,
        scriptId: String,
    ) {
        val codeGs = readResource("scripts/Code.gs")
        val manifest = readResource("scripts/appsscript.json")

        val content =
            Content().setFiles(
                listOf(
                    com.google.api.services.script.model
                        .File()
                        .setName("appsscript")
                        .setType("JSON")
                        .setSource(manifest),
                    com.google.api.services.script.model
                        .File()
                        .setName("Code")
                        .setType("SERVER_JS")
                        .setSource(codeGs),
                ),
            )

        script.projects().updateContent(scriptId, content).execute()
        logger.info("Uploaded script content to $scriptId")
    }

    private fun readResource(path: String): String = ClassPathResource(path).inputStream.bufferedReader().readText()
}
