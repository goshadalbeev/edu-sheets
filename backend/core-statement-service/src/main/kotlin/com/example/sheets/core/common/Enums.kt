package com.example.sheets.core.common

enum class TemplateStatus { DRAFT, PUBLISHED, ARCHIVED }

enum class TemplateVersionStatus { DRAFT, PUBLISHED, ARCHIVED }

enum class GenerationMode { PREVIEW, EXPORT }

enum class StatementStatus { DRAFT, COMPILED, EXPORTED, SYNCED, FAILED, ARCHIVED }

enum class OfferingStatus { ACTIVE, ARCHIVED }

enum class AcademicGroupStatus { ACTIVE, ARCHIVED }

enum class ColumnKind { CONTROL, LESSON, INDICATOR, EXTRA_FIELD, SYSTEM }

enum class RowKind { STUDENT, SUMMARY, TECHNICAL }

enum class DataType { STRING, INTEGER, DOUBLE, BOOLEAN, DATE, DATETIME, ENUM, TEXT, URL }

enum class GradingMethod { POINTS, PASS_FAIL, FIVE_POINT, HUNDRED_POINT, PERCENTAGE, LETTER }

enum class ControlType { LECTURE, LAB, PRACTICE, TEST, HOMEWORK, COURSEWORK, ESSAY, PROJECT, EXAM, PASS, SCORE }

enum class LessonType { LECTURE, LAB, PRACTICE, SEMINAR, CONSULTATION, EXAM_SESSION }

enum class LessonFormat { IN_PERSON, ONLINE, HYBRID }

enum class IndicatorType {
    TOTAL_SCORE,
    AVERAGE_SCORE,
    ADMISSION,
    SEMESTER_GRADE,
    ATTENDANCE_RATE,
    CUSTOM,
}

enum class AggregationType {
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

enum class AdmissionRule {
    ALL_REQUIRED_PASSED,
    MIN_COUNT,
    MIN_TOTAL_SCORE,
    MIN_ATTENDANCE,
}

enum class RoundingMode { NONE, ROUND, FLOOR, CEILING }

enum class ExamType { EXAM, PASS, SCORE }

enum class Semester { AUTUMN, SPRING }

enum class InputType { TEXT, NUMBER, DROPDOWN, CHECKBOX, DATE_PICKER, MULTI_SELECT }

enum class FormatScope { HEADER, DATA, ALL }

enum class HorizontalAlignment { LEFT, CENTER, RIGHT }

enum class VerticalAlignment { TOP, MIDDLE, BOTTOM }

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

enum class FormulaScope { COLUMN, CELL, INDICATOR }

enum class CellValueSource { DEFAULT, USER_INPUT, FORMULA, SYNCED_FROM_PROVIDER, EMPTY }
