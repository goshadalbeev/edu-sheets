package com.example.sheets.export.domain.mapper

data class RowLayout(
    val titleRows: Int,
    val groupRows: Int,
    val paramValuesRows: Int,
    val metaRows: Int,
    val attemptRowsPerStudent: Int,
    val studentCount: Int,
    val studentAbsoluteIndicesMap: List<Int> = emptyList(),
) {
    val firstStudentRow: Int get() = titleRows + groupRows + paramValuesRows + metaRows
    val frozenRows: Int get() = titleRows + groupRows + paramValuesRows
    val rowsPerStudent: Int get() = 1 + attemptRowsPerStudent

    fun studentAbsoluteIndex(i: Int): Int =
        if (studentAbsoluteIndicesMap.isNotEmpty()) {
            studentAbsoluteIndicesMap[i]
        } else {
            firstStudentRow + i * rowsPerStudent
        }

    fun attemptAbsoluteIndices(studentIdx: Int): List<Int> =
        (0 until attemptRowsPerStudent).map { a ->
            studentAbsoluteIndex(studentIdx) + 1 + a
        }

    val studentAbsoluteIndices: List<Int>
        get() = (0 until studentCount).map { studentAbsoluteIndex(it) }

    val attemptAbsoluteIndicesByStudent: List<List<Int>>
        get() = (0 until studentCount).map { attemptAbsoluteIndices(it) }

    val lastContentRow: Int
        get() =
            if (studentAbsoluteIndicesMap.isNotEmpty()) {
                studentAbsoluteIndicesMap.last() + rowsPerStudent
            } else {
                firstStudentRow + studentCount * rowsPerStudent
            }

    val headerRowCount: Int get() = firstStudentRow

    val paramValuesRowIndex: Int get() = titleRows + groupRows
}

data class RowGroupSpec(
    val startIndex: Int,
    val endIndex: Int,
    val collapsed: Boolean = true,
)
