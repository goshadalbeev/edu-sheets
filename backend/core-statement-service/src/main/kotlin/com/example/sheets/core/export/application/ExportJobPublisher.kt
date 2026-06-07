package com.example.sheets.core.export.application

import com.example.sheets.core.export.contract.ExportJobRequestedMessage

interface ExportJobPublisher {
    fun publish(message: ExportJobRequestedMessage)
}
