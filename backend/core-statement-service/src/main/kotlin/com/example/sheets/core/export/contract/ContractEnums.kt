package com.example.sheets.core.export.contract

enum class ProviderType {
    GOOGLE_SHEETS,
}

enum class ExportJobStatus {
    CREATED,
    QUEUED,
    RUNNING,
    SUCCEEDED,
    FAILED,
}

enum class ColumnKind { CONTROL, LESSON, INDICATOR, EXTRA_FIELD, SYSTEM }

enum class DataType { STRING, INTEGER, DOUBLE, BOOLEAN, DATE, DATETIME, ENUM, TEXT, URL }

enum class GradingMethod { POINTS, PASS_FAIL, FIVE_POINT, HUNDRED_POINT, PERCENTAGE, LETTER }

enum class IndicatorKind {
    TOTAL_SCORE,
    AVERAGE_SCORE,
    ADMISSION,
    SEMESTER_GRADE,
    ATTENDANCE_RATE,
    CUSTOM,
}

enum class AggregationKind {
    SUM,
    AVERAGE,
    WEIGHTED_AVERAGE,
    MIN,
    MAX,
    COUNT,
    COUNT_IF,
    PERCENTAGE,
    ALL_REQUIRED_PASSED,
    MIN_COUNT,
    MIN_TOTAL_SCORE,
    MIN_ATTENDANCE,
    SCALE_MAPPING,
    CUSTOM,
}

enum class AdmissionRuleKind {
    ALL_REQUIRED_PASSED,
    MIN_COUNT,
    MIN_TOTAL_SCORE,
    MIN_ATTENDANCE,
}

enum class InputType { TEXT, NUMBER, DROPDOWN, CHECKBOX, DATE_PICKER, MULTI_SELECT }

enum class FormatScope { HEADER, DATA, ALL }

enum class HorizontalAlign { LEFT, CENTER, RIGHT }

enum class VerticalAlign { TOP, MIDDLE, BOTTOM }

enum class ApplyScope { CELL, ROW }

enum class ConditionType {
    LESS_THAN,
    LESS_OR_EQUAL,
    GREATER_THAN,
    GREATER_OR_EQUAL,
    EQUAL,
    NOT_EQUAL,
    IS_EMPTY,
    IS_NOT_EMPTY,
    TEXT_CONTAINS,
    CUSTOM_FORMULA,
    BETWEEN,
}

enum class RowKind { STUDENT, SUMMARY, TECHNICAL }

enum class CellValueSource { DEFAULT, USER_INPUT, FORMULA, SYNCED_FROM_PROVIDER, EMPTY }
