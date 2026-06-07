package com.example.sheets.core.template.infrastructure.bootstrap

import com.example.sheets.core.common.AdmissionRule
import com.example.sheets.core.common.AggregationType
import com.example.sheets.core.common.ConditionType
import com.example.sheets.core.common.ControlType
import com.example.sheets.core.common.DataType
import com.example.sheets.core.common.GradingMethod
import com.example.sheets.core.common.IndicatorType
import com.example.sheets.core.common.LessonFormat
import com.example.sheets.core.common.LessonType

object SystemTemplateCatalog {
    val all: List<SystemTemplateSpec> =
        listOf(
            buildBlank(),
            buildExamClassic(),
            buildPassFail(),
            buildDiffScore(),
            buildCoursework(),
            buildAttendanceOnly(),
            buildAttendanceAndExam(),
            buildFinalDefense(),
            buildWkrMeetingLog(),
        )

    private fun buildBlank() =
        templateSpec("SYSTEM_BLANK", "Чистая ведомость") {
            description("Минимальный шаблон: только колонка «Студент» и пустая итоговая оценка. Подходит для быстрого старта с нуля.")
            sheet("Ведомость") {
                student()
                control(
                    key = "final",
                    title = "Итоговая оценка",
                    controlType = ControlType.SCORE,
                    gradingMethod = GradingMethod.FIVE_POINT,
                    required = true,
                )
            }
        }

    private fun buildExamClassic() =
        templateSpec("SYSTEM_EXAM_CLASSIC", "Экзамен") {
            description("Лабораторные + контрольные + экзамен. Сумма за семестр преобразуется в 5-балльную оценку.")
            sheet("Ведомость") {
                student()
                control("lab1", "ЛР 1", ControlType.LAB, GradingMethod.POINTS, maxScore = 10.0, required = true)
                control("lab2", "ЛР 2", ControlType.LAB, GradingMethod.POINTS, maxScore = 10.0, required = true)
                control("kr1", "КР 1", ControlType.TEST, GradingMethod.POINTS, maxScore = 20.0, required = true)
                control("lab3", "ЛР 3", ControlType.LAB, GradingMethod.POINTS, maxScore = 10.0, required = true)
                control("lab4", "ЛР 4", ControlType.LAB, GradingMethod.POINTS, maxScore = 10.0, required = true)
                control("kr2", "КР 2", ControlType.TEST, GradingMethod.POINTS, maxScore = 20.0, required = true)
                control("exam", "Экзамен", ControlType.EXAM, GradingMethod.FIVE_POINT, required = true)
                indicator(
                    key = "total",
                    title = "Итого баллов",
                    indicatorType = IndicatorType.TOTAL_SCORE,
                    aggregation = AggregationType.SUM,
                    gradingMethod = GradingMethod.POINTS,
                    sources = listOf("lab1", "lab2", "kr1", "lab3", "lab4", "kr2").map(SourceRef::local),
                    conditional =
                        listOf(
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.LESS_THAN,
                                conditionValue = "60",
                                backgroundColor = "#fdeaea",
                                textColor = "#c22929",
                                priority = 1,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.BETWEEN,
                                conditionValue = "60,74",
                                backgroundColor = "#fff3cd",
                                priority = 2,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.GREATER_OR_EQUAL,
                                conditionValue = "75",
                                backgroundColor = "#d4edda",
                                priority = 3,
                            ),
                        ),
                )
                indicator(
                    key = "finalGrade",
                    title = "Итоговая оценка",
                    indicatorType = IndicatorType.SEMESTER_GRADE,
                    aggregation = AggregationType.SCALE_MAPPING,
                    gradingMethod = GradingMethod.FIVE_POINT,
                    sourceIndicator = SourceRef.local("total"),
                    scaleMapping =
                        listOf(
                            ScaleMappingRow(0, 59, 2),
                            ScaleMappingRow(60, 74, 3),
                            ScaleMappingRow(75, 89, 4),
                            ScaleMappingRow(90, 100, 5),
                        ),
                )
                indicator(
                    key = "finalWithExam",
                    title = "Итог с экзаменом",
                    indicatorType = IndicatorType.SEMESTER_GRADE,
                    aggregation = AggregationType.CUSTOM,
                    gradingMethod = GradingMethod.FIVE_POINT,
                    sourceIndicator = SourceRef.local("finalGrade"),
                    expression = "ROUND((finalGrade + exam) / 2)",
                )
                group("Модуль 1", listOf("lab1", "lab2", "kr1"))
                group("Модуль 2", listOf("lab3", "lab4", "kr2"))
                group("Итоги", listOf("total", "finalGrade", "finalWithExam", "exam"))
            }
        }

    private fun buildPassFail() =
        templateSpec("SYSTEM_PASS_FAIL", "Зачёт - допуск по выполнению работ") {
            description(
                "Зачёт: студент получает допуск только при выполнении всех лабораторных и домашних работ. Итог — «Зачтено» / «Не зачтено».",
            )
            sheet("Ведомость") {
                student()
                control("lab1", "ЛР 1", ControlType.LAB, GradingMethod.POINTS, maxScore = 10.0, required = true)
                control("lab2", "ЛР 2", ControlType.LAB, GradingMethod.POINTS, maxScore = 10.0, required = true)
                control("lab3", "ЛР 3", ControlType.LAB, GradingMethod.POINTS, maxScore = 10.0, required = true)
                control("hw1", "ДЗ 1", ControlType.HOMEWORK, GradingMethod.POINTS, maxScore = 10.0, required = true)
                control("hw2", "ДЗ 2", ControlType.HOMEWORK, GradingMethod.POINTS, maxScore = 10.0, required = true)
                indicator(
                    key = "admission",
                    title = "Допуск",
                    indicatorType = IndicatorType.ADMISSION,
                    aggregation = AggregationType.ALL_REQUIRED_PASSED,
                    gradingMethod = GradingMethod.POINTS,
                    admissionRule = AdmissionRule.ALL_REQUIRED_PASSED,
                    sources = listOf("lab1", "lab2", "lab3", "hw1", "hw2").map(SourceRef::local),
                    conditional =
                        listOf(
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.EQUAL,
                                conditionValue = "Допущен",
                                backgroundColor = "#d4edda",
                                textColor = "#155724",
                                priority = 1,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.EQUAL,
                                conditionValue = "Не допущен",
                                backgroundColor = "#fdeaea",
                                textColor = "#c22929",
                                priority = 2,
                            ),
                        ),
                )
                indicator(
                    key = "result",
                    title = "Итог зачёта",
                    indicatorType = IndicatorType.SEMESTER_GRADE,
                    aggregation = AggregationType.SCALE_MAPPING,
                    gradingMethod = GradingMethod.PASS_FAIL,
                    sourceIndicator = SourceRef.local("admission"),
                    scaleMapping =
                        listOf(
                            ScaleMappingRow(0, 0, "Не зачтено"),
                            ScaleMappingRow(1, 1, "Зачтено"),
                        ),
                    conditional =
                        listOf(
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.EQUAL,
                                conditionValue = "Зачтено",
                                backgroundColor = "#d4edda",
                                textColor = "#155724",
                                priority = 1,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.EQUAL,
                                conditionValue = "Не зачтено",
                                backgroundColor = "#fdeaea",
                                textColor = "#c22929",
                                priority = 2,
                            ),
                        ),
                )
                group("Работы семестра", listOf("lab1", "lab2", "lab3", "hw1", "hw2"))
                group("Итоги", listOf("admission", "result"))
            }
        }

    private fun buildDiffScore() =
        templateSpec("SYSTEM_DIFF_SCORE", "Дифференцированный зачёт") {
            description("Дифференцированный зачёт: лабораторные + контрольная, итог 0–100 баллов, автоматический перевод в оценку.")
            sheet("Ведомость") {
                student()
                control("lab1", "ЛР 1", ControlType.LAB, GradingMethod.POINTS, maxScore = 25.0, required = true)
                control("lab2", "ЛР 2", ControlType.LAB, GradingMethod.POINTS, maxScore = 25.0, required = true)
                control("lab3", "ЛР 3", ControlType.LAB, GradingMethod.POINTS, maxScore = 25.0, required = true)
                control("kr1", "КР", ControlType.TEST, GradingMethod.POINTS, maxScore = 25.0, required = true)
                control("defence", "Защита", ControlType.SCORE, GradingMethod.FIVE_POINT, required = true)
                indicator(
                    key = "total",
                    title = "Итого баллов",
                    indicatorType = IndicatorType.TOTAL_SCORE,
                    aggregation = AggregationType.SUM,
                    gradingMethod = GradingMethod.HUNDRED_POINT,
                    sources = listOf("lab1", "lab2", "lab3", "kr1").map(SourceRef::local),
                    conditional =
                        listOf(
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.LESS_THAN,
                                conditionValue = "60",
                                backgroundColor = "#fdeaea",
                                textColor = "#c22929",
                                priority = 1,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.BETWEEN,
                                conditionValue = "60,74",
                                backgroundColor = "#fff3cd",
                                priority = 2,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.GREATER_OR_EQUAL,
                                conditionValue = "75",
                                backgroundColor = "#d4edda",
                                priority = 3,
                            ),
                        ),
                )
                indicator(
                    key = "finalGrade",
                    title = "Итоговая оценка",
                    indicatorType = IndicatorType.SEMESTER_GRADE,
                    aggregation = AggregationType.SCALE_MAPPING,
                    gradingMethod = GradingMethod.FIVE_POINT,
                    sourceIndicator = SourceRef.local("total"),
                    scaleMapping =
                        listOf(
                            ScaleMappingRow(0, 59, 2),
                            ScaleMappingRow(60, 74, 3),
                            ScaleMappingRow(75, 89, 4),
                            ScaleMappingRow(90, 100, 5),
                        ),
                )
                group("Работы семестра", listOf("lab1", "lab2", "lab3", "kr1"))
                group("Итоги", listOf("total", "finalGrade", "defence"))
            }
        }

    private fun buildCoursework() =
        templateSpec("SYSTEM_COURSEWORK", "Курсовая работа") {
            description("Курсовая работа: учёт этапов (утверждение темы, черновик, предзащита) и итоговая оценка за защиту.")
            sheet("Ведомость") {
                student()
                extraField(key = "theme", title = "Тема работы", dataType = DataType.TEXT, required = false, width = 220)
                extraField(key = "supervisor", title = "Руководитель", dataType = DataType.STRING, required = false, width = 160)
                control("topic_approved", "Утверждение темы", ControlType.TEST, GradingMethod.PASS_FAIL, required = true)
                control("draft_submitted", "Черновик сдан", ControlType.TEST, GradingMethod.PASS_FAIL, required = true)
                control("prezashchita", "Предзащита", ControlType.TEST, GradingMethod.FIVE_POINT, required = true)
                indicator(
                    key = "admission",
                    title = "Допуск к защите",
                    indicatorType = IndicatorType.ADMISSION,
                    aggregation = AggregationType.ALL_REQUIRED_PASSED,
                    gradingMethod = GradingMethod.PASS_FAIL,
                    admissionRule = AdmissionRule.ALL_REQUIRED_PASSED,
                    sources = listOf("topic_approved", "draft_submitted", "prezashchita").map(SourceRef::local),
                    conditional =
                        listOf(
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.EQUAL,
                                conditionValue = "Допущен",
                                backgroundColor = "#d4edda",
                                textColor = "#155724",
                                priority = 1,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.EQUAL,
                                conditionValue = "Не допущен",
                                backgroundColor = "#fdeaea",
                                textColor = "#c22929",
                                priority = 2,
                            ),
                        ),
                )
                control("defence", "Защита курсовой", ControlType.COURSEWORK, GradingMethod.FIVE_POINT, required = true)
                group("Этапы", listOf("topic_approved", "draft_submitted", "prezashchita"))
                group("Итоги", listOf("defence", "admission"))
            }
        }

    private fun buildAttendanceOnly() =
        templateSpec("SYSTEM_ATTENDANCE_ONLY", "Посещаемость") {
            description("Лист посещаемости на 32 занятия с автоматическим расчётом процента присутствия на занятиях.")
            sheet("Посещаемость") {
                student()
                val lessonTypes = listOf(LessonType.LECTURE, LessonType.SEMINAR, LessonType.LAB, LessonType.PRACTICE)
                for (i in 1..32) {
                    lesson(
                        key = "lesson$i",
                        title = "Занятие $i",
                        lessonType = lessonTypes[(i - 1) % lessonTypes.size],
                        format = LessonFormat.IN_PERSON,
                    )
                }
                indicator(
                    key = "attendanceRate",
                    title = "Посещаемость, %",
                    indicatorType = IndicatorType.ATTENDANCE_RATE,
                    aggregation = AggregationType.PERCENTAGE,
                    gradingMethod = GradingMethod.PERCENTAGE,
                    sources = (1..32).map { SourceRef.local("lesson$it") },
                    presentValues = listOf("Присутствовал"),
                    conditional =
                        listOf(
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.LESS_THAN,
                                conditionValue = "0.75",
                                backgroundColor = "#fdeaea",
                                textColor = "#c22929",
                                priority = 1,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.GREATER_OR_EQUAL,
                                conditionValue = "0.75",
                                backgroundColor = "#d4edda",
                                priority = 2,
                            ),
                        ),
                    width = 120,
                )
                group("Занятия 1–8", (1..8).map { "lesson$it" })
                group("Занятия 9–16", (9..16).map { "lesson$it" })
                group("Занятия 17–24", (17..24).map { "lesson$it" })
                group("Занятия 25–32", (25..32).map { "lesson$it" })
            }
        }

    private fun buildAttendanceAndExam() =
        templateSpec("SYSTEM_ATTENDANCE_AND_EXAM", "Посещаемость + Экзамен") {
            description(
                "Два листа: посещаемость (16 занятий) и ведомость экзамена. Допуск к экзамену — автоматически по порогу посещаемости 75%.",
            )
            sheet("Посещаемость") {
                student()
                val lessonTypes = listOf(LessonType.LECTURE, LessonType.SEMINAR, LessonType.LAB, LessonType.PRACTICE)
                for (i in 1..16) {
                    lesson(
                        key = "lesson$i",
                        title = "Занятие $i",
                        lessonType = lessonTypes[(i - 1) % lessonTypes.size],
                        format = LessonFormat.IN_PERSON,
                    )
                }
                indicator(
                    key = "attendanceRate",
                    title = "Посещаемость, %",
                    indicatorType = IndicatorType.ATTENDANCE_RATE,
                    aggregation = AggregationType.PERCENTAGE,
                    gradingMethod = GradingMethod.PERCENTAGE,
                    sources = (1..16).map { SourceRef.local("lesson$it") },
                    presentValues = listOf("Присутствовал"),
                    conditional =
                        listOf(
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.LESS_THAN,
                                conditionValue = "0.75",
                                backgroundColor = "#fdeaea",
                                textColor = "#c22929",
                                priority = 1,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.GREATER_OR_EQUAL,
                                conditionValue = "0.75",
                                backgroundColor = "#d4edda",
                                priority = 2,
                            ),
                        ),
                    width = 120,
                )
                group("Занятия 1–8", (1..8).map { "lesson$it" })
                group("Занятия 9–16", (9..16).map { "lesson$it" })
            }
            sheet("Ведомость") {
                student()
                control("lab1", "ЛР 1", ControlType.LAB, GradingMethod.POINTS, maxScore = 20.0, required = true)
                control("lab2", "ЛР 2", ControlType.LAB, GradingMethod.POINTS, maxScore = 20.0, required = true)
                control("kr1", "КР", ControlType.TEST, GradingMethod.POINTS, maxScore = 20.0, required = true)
                control("exam", "Экзамен", ControlType.EXAM, GradingMethod.FIVE_POINT, required = true)
                indicator(
                    key = "admission",
                    title = "Допуск (≥75% посещений)",
                    indicatorType = IndicatorType.ADMISSION,
                    aggregation = AggregationType.MIN_ATTENDANCE,
                    gradingMethod = GradingMethod.PASS_FAIL,
                    admissionRule = AdmissionRule.MIN_ATTENDANCE,
                    threshold = 75,
                    presentValues = listOf("Присутствовал"),
                    sources = (1..16).map { SourceRef.cross("Посещаемость", "lesson$it") },
                    conditional =
                        listOf(
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.EQUAL,
                                conditionValue = "Допущен",
                                backgroundColor = "#d4edda",
                                textColor = "#155724",
                                priority = 1,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.EQUAL,
                                conditionValue = "Не допущен",
                                backgroundColor = "#fdeaea",
                                textColor = "#c22929",
                                priority = 2,
                            ),
                        ),
                )
                indicator(
                    key = "total",
                    title = "Итого баллов (без экзамена)",
                    indicatorType = IndicatorType.TOTAL_SCORE,
                    aggregation = AggregationType.SUM,
                    gradingMethod = GradingMethod.POINTS,
                    sources = listOf("lab1", "lab2", "kr1").map(SourceRef::local),
                    conditional =
                        listOf(
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.BETWEEN,
                                conditionValue = "0,29.4",
                                backgroundColor = "#fdeaea",
                                textColor = "#c22929",
                                priority = 1,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.BETWEEN,
                                conditionValue = "30,44.4",
                                backgroundColor = "#fff9db",
                                textColor = "#8a6d00",
                                priority = 2,
                            ),
                            ConditionalFormattingRuleSpec(
                                conditionType = ConditionType.BETWEEN,
                                conditionValue = "45,60",
                                backgroundColor = "#e6f7e6",
                                textColor = "#1e6e1e",
                                priority = 3,
                            ),
                        ),
                )
                group("Работы семестра", listOf("lab1", "lab2", "kr1"))
                group("Итоги", listOf("admission", "total", "exam"))
            }
        }

    private fun buildFinalDefense() =
        templateSpec("SYSTEM_FINAL_DEFENSE", "ВКР / Итоговая защита") {
            description(
                "Выпускная квалификационная работа: тема, руководитель, рецензент, дата защиты, оценки комиссии и итоговая оценка ГЭК.",
            )
            sheet("Ведомость") {
                student()
                extraField(key = "theme", title = "Тема ВКР", dataType = DataType.TEXT, width = 240)
                extraField(key = "supervisor", title = "Руководитель", dataType = DataType.STRING, width = 160)
                extraField(key = "reviewer", title = "Рецензент", dataType = DataType.STRING, width = 160)
                extraField(key = "defenceDate", title = "Дата защиты", dataType = DataType.DATE, width = 120)
                control("admission", "Допуск к защите", ControlType.TEST, GradingMethod.PASS_FAIL, required = true)
                control("prezashchita", "Предзащита", ControlType.TEST, GradingMethod.FIVE_POINT, required = false)
                control("supervisorGrade", "Оценка руководителя", ControlType.TEST, GradingMethod.FIVE_POINT, required = true)
                control("reviewerGrade", "Оценка рецензента", ControlType.TEST, GradingMethod.FIVE_POINT, required = true)
                control("defence", "Оценка ГЭК", ControlType.EXAM, GradingMethod.FIVE_POINT, required = true)
                indicator(
                    key = "avgReviews",
                    title = "Средний балл (комиссия)",
                    indicatorType = IndicatorType.AVERAGE_SCORE,
                    aggregation = AggregationType.AVERAGE,
                    gradingMethod = GradingMethod.FIVE_POINT,
                    sources = listOf("prezashchita", "supervisorGrade", "reviewerGrade").map(SourceRef::local),
                )
                indicator(
                    key = "finalGek",
                    title = "Итоговая оценка ГЭК",
                    indicatorType = IndicatorType.SEMESTER_GRADE,
                    aggregation = AggregationType.SCALE_MAPPING,
                    gradingMethod = GradingMethod.FIVE_POINT,
                    sourceIndicator = SourceRef.local("avgReviews"),
                    scaleMapping =
                        listOf(
                            ScaleMappingRow(2.0, 3.4, 3),
                            ScaleMappingRow(3.5, 4.4, 4),
                            ScaleMappingRow(4.5, 5.0, 5),
                        ),
                )
                group("Подготовка", listOf("admission", "prezashchita"))
                group("Оценки", listOf("supervisorGrade", "reviewerGrade"))
                group("Итоги", listOf("avgReviews", "finalGek", "defence"))
            }
        }

    private fun buildWkrMeetingLog() =
        templateSpec(
            "SYSTEM_WKR_MEETING_LOG",
            "Защита ВКР (консультации)",
        ) {
            description(
                "Шаблон для научных руководителей и комиссий: каждый студент имеет " +
                    "свёрнутый лог из 15 встреч. Удобен для дипломных работ, курсовых " +
                    "со многими итерациями, индивидуальных консультаций.",
            )
            sheet("Ведомость") {
                student()

                val meetingLog =
                    mapOf(
                        "enabled" to true,
                        "maxAttempts" to 15,
                        "aggregation" to "LAST_FILLED",
                        "slotLabelTemplate" to "Встреча {n}",
                    )
                extraField(
                    key = "theme",
                    title = "Тема ВКР",
                    dataType = DataType.STRING,
                    width = 220,
                )
                extraField(
                    key = "meetingDate",
                    title = "Дата встречи",
                    dataType = DataType.DATE,
                    width = 120,
                    attemptLog = meetingLog,
                )
                extraField(
                    key = "meetingNote",
                    title = "Что показал",
                    dataType = DataType.STRING,
                    width = 220,
                    attemptLog = meetingLog,
                )
                group("Встречи", listOf("theme", "meetingDate", "meetingNote"))
            }
        }
}
