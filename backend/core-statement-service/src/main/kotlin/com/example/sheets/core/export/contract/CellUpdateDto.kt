package com.example.sheets.core.export.contract

import java.time.LocalDate

data class CellUpdateDto(
    val columnBindingId: Long,
    val rowId: Long,
    val valueText: String? = null,
    val valueNumber: Double? = null,
    val valueBoolean: Boolean? = null,
    val valueDate: LocalDate? = null,
    val isEmpty: Boolean = false,
    val attemptIndex: Int? = null,
    val isComputed: Boolean = false,
)
