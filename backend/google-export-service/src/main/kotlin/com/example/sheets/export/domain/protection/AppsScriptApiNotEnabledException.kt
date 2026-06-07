package com.example.sheets.export.domain.protection

class AppsScriptApiNotEnabledException(
    googleEmail: String,
) : RuntimeException(
        "Apps Script API is not enabled for Google account '$googleEmail'. " +
            "Visit https://script.google.com/home/usersettings to enable it.",
    )
