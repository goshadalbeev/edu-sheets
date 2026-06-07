package com.example.sheets.export.infrastructure.google

import com.google.api.services.drive.Drive
import com.google.api.services.script.Script
import com.google.api.services.sheets.v4.Sheets

data class GoogleClients(
    val sheets: Sheets,
    val drive: Drive,
    val script: Script,
)
