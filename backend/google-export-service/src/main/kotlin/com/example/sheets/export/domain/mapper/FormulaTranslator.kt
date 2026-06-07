package com.example.sheets.export.domain.mapper

object FormulaTranslator {
    private val ID_REF_RE = Regex("""\{(\d+)\}""")

    fun translate(
        expression: String,
        keyToColIndex: Map<String, Int>,
        rowIndex: Int,
        idToColIndex: Map<Long, Int> = emptyMap(),
    ): String {
        if (expression.isBlank()) return ""

        var expr = expression.trimStart().removePrefix("=")

        val row1 = rowIndex + 1

        if (idToColIndex.isNotEmpty()) {
            expr =
                ID_REF_RE.replace(expr) { matchResult: MatchResult ->
                    val id = matchResult.groupValues[1].toLongOrNull()
                    val colIdx = id?.let { colId -> idToColIndex[colId] }
                    if (colIdx != null) {
                        "${colLetter(colIdx)}$row1"
                    } else {
                        matchResult.value
                    }
                }
        }

        if (keyToColIndex.isNotEmpty()) {
            val substitutions =
                keyToColIndex.entries
                    .sortedByDescending { it.key.length }
                    .map { (key, colIdx) -> key to "${colLetter(colIdx)}$row1" }
            for ((key, ref) in substitutions) {
                expr = expr.replace(Regex("\\b${Regex.escape(key)}\\b"), ref)
            }
        }

        expr = localizeCommas(expr)

        return "=$expr"
    }

    fun localizeCommas(expression: String): String {
        val sb = StringBuilder(expression.length)
        var inString = false
        var i = 0
        while (i < expression.length) {
            val ch = expression[i]
            when {
                ch == '"' -> {
                    sb.append(ch)
                    if (inString && i + 1 < expression.length && expression[i + 1] == '"') {
                        sb.append(expression[i + 1])
                        i += 2
                        continue
                    }
                    inString = !inString
                }

                ch == ',' && !inString -> {
                    sb.append(';')
                }

                else -> {
                    sb.append(ch)
                }
            }
            i++
        }
        return sb.toString()
    }

    fun colLetter(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val r = (n - 1) % 26
            sb.insert(0, ('A'.code + r).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }
}
