package com.example.sheets.export.domain.i18n

object EnumLabels {
    private val labels: Map<String, Map<String, String>> =
        mapOf(
            "controlType" to
                mapOf(
                    "LECTURE" to "Лекция",
                    "LAB" to "Лабораторная",
                    "PRACTICE" to "Практика",
                    "TEST" to "Контрольная",
                    "HOMEWORK" to "Домашнее задание",
                    "COURSEWORK" to "Курсовая работа",
                    "ESSAY" to "Реферат",
                    "PROJECT" to "Проект",
                    "EXAM" to "Экзамен",
                    "PASS" to "Зачёт",
                    "SCORE" to "Дифф. зачёт",
                ),
            "lessonType" to
                mapOf(
                    "LECTURE" to "Лекция",
                    "LAB" to "Лабораторная",
                    "PRACTICE" to "Практика",
                    "SEMINAR" to "Семинар",
                    "CONSULTATION" to "Консультация",
                    "EXAM_SESSION" to "Сессия",
                ),
            "lessonFormat" to
                mapOf(
                    "IN_PERSON" to "Очно",
                    "ONLINE" to "Онлайн",
                    "HYBRID" to "Гибрид",
                ),
            "indicatorType" to
                mapOf(
                    "TOTAL_SCORE" to "Суммарный балл",
                    "AVERAGE_SCORE" to "Средний балл",
                    "ADMISSION" to "Допуск",
                    "SEMESTER_GRADE" to "Оценка за семестр",
                    "ATTENDANCE_RATE" to "Посещаемость",
                    "CUSTOM" to "Пользовательский",
                ),
            "aggregationType" to
                mapOf(
                    "SUM" to "Сумма",
                    "AVERAGE" to "Среднее",
                    "WEIGHTED_AVERAGE" to "Взвеш. среднее",
                    "MIN" to "Минимум",
                    "MAX" to "Максимум",
                    "COUNT" to "Количество",
                    "COUNT_IF" to "Количество по условию",
                    "PERCENTAGE" to "Процент",
                    "ALL_REQUIRED_PASSED" to "Все обязательные сданы",
                    "MIN_COUNT" to "Мин. количество",
                    "MIN_TOTAL_SCORE" to "Мин. сумма баллов",
                    "MIN_ATTENDANCE" to "Мин. посещаемость",
                    "SCALE_MAPPING" to "По шкале",
                    "CUSTOM" to "Формула",
                ),
            "gradingMethod" to
                mapOf(
                    "POINTS" to "Баллы",
                    "PASS_FAIL" to "Зачёт/Незачёт",
                    "FIVE_POINT" to "5-балльная",
                    "HUNDRED_POINT" to "100-балльная",
                    "PERCENTAGE" to "Проценты",
                    "LETTER" to "Буквенная",
                ),
            "admissionRule" to
                mapOf(
                    "ALL_REQUIRED_PASSED" to "Все обязательные сданы",
                    "MIN_COUNT" to "Мин. количество сданных",
                    "MIN_TOTAL_SCORE" to "Мин. сумма баллов",
                    "MIN_ATTENDANCE" to "Мин. посещаемость, %",
                ),
            "inputType" to
                mapOf(
                    "NUMBER" to "Число",
                    "TEXT" to "Текст",
                    "DROPDOWN" to "Список",
                    "CHECKBOX" to "Флажок",
                    "DATE_PICKER" to "Дата",
                    "MULTI_SELECT" to "Несколько значений",
                    "READONLY" to "Только чтение",
                ),
            "roundingMode" to
                mapOf(
                    "NONE" to "Не округлять",
                    "ROUND" to "Округление",
                    "FLOOR" to "Вниз",
                    "CEILING" to "Вверх",
                ),
            "dataType" to
                mapOf(
                    "STRING" to "Строка",
                    "INTEGER" to "Целое",
                    "DOUBLE" to "Число",
                    "BOOLEAN" to "Да/Нет",
                    "DATE" to "Дата",
                    "DATETIME" to "Дата и время",
                    "ENUM" to "Список",
                    "TEXT" to "Текст",
                    "URL" to "Ссылка",
                ),
            "colorMode" to
                mapOf(
                    "AUTO" to "Авто",
                    "CUSTOM" to "Своё",
                    "NONE" to "Нет",
                ),
            "attemptAggregation" to
                mapOf(
                    "LAST_FILLED" to "Последняя",
                    "FIRST_FILLED" to "Первая",
                    "BEST" to "Лучшая",
                    "AVG" to "Среднее",
                ),
        )

    fun resolve(
        category: String,
        key: String,
    ): String = labels[category]?.get(key) ?: key

    fun allOf(category: String): Map<String, String> = labels[category] ?: emptyMap()
}
