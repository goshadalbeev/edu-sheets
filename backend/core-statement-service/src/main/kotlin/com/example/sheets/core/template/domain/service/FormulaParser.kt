package com.example.sheets.core.template.domain.service

object FormulaParser {
    val KNOWN_FUNCTIONS: Set<String> =
        setOf(
            "SUM",
            "AVG",
            "AVERAGE",
            "MIN",
            "MAX",
            "COUNT",
            "COUNTA",
            "COUNTIF",
            "COUNTIFS",
            "IF",
            "IFS",
            "IFERROR",
            "IFNA",
            "AND",
            "OR",
            "NOT",
            "TRUE",
            "FALSE",
            "ROUND",
            "ROUNDUP",
            "ROUNDDOWN",
            "FLOOR",
            "CEILING",
            "ABS",
            "INT",
            "TRUNC",
            "MOD",
            "POWER",
            "SQRT",
            "SIGN",
            "CONCAT",
            "CONCATENATE",
            "TEXT",
            "LEN",
            "UPPER",
            "LOWER",
            "TRIM",
            "NOW",
            "TODAY",
            "YEAR",
            "MONTH",
            "DAY",
            "LOOKUP",
            "VLOOKUP",
            "HMATCH",
            "MATCH",
            "INDEX",
            "ISBLANK",
            "ISNUMBER",
            "ISTEXT",
            "ISERROR",
        )

    private val IDENTIFIER_RE = Regex("""[A-Za-z_][A-Za-z0-9_]*""")

    private val STRING_LITERAL_RE = Regex(""""(?:[^"\\]|\\.)*"""")

    private val ID_REF_RE = Regex("""\{(\d+)\}""")

    fun extractColumnIdRefs(expression: String): Set<Long> {
        if (expression.isBlank()) return emptySet()
        val expr = expression.trimStart().removePrefix("=")
        return ID_REF_RE
            .findAll(expr)
            .mapNotNull { it.groupValues[1].toLongOrNull() }
            .toSet()
    }

    fun extractColumnKeyRefs(expression: String): Set<String> {
        if (expression.isBlank()) return emptySet()
        val expr = expression.trimStart().removePrefix("=")
        val cleaned = STRING_LITERAL_RE.replace(expr, "\"\"")
        return IDENTIFIER_RE
            .findAll(cleaned)
            .map { it.value }
            .filterNot { it in KNOWN_FUNCTIONS }
            .toSet()
    }

    fun checkSyntax(expression: String): List<String> {
        if (expression.isBlank()) return listOf("Expression must not be empty")
        val expr = expression.trimStart().removePrefix("=")
        val errors = mutableListOf<String>()

        var depth = 0
        var inString = false
        for (i in expr.indices) {
            val ch = expr[i]
            when {
                ch == '"' && !inString -> {
                    inString = true
                }

                ch == '"' && inString -> {
                    inString = i + 1 < expr.length && expr[i + 1] != '"'
                }

                !inString && ch == '(' -> {
                    depth++
                }

                !inString && ch == ')' -> {
                    depth--
                    if (depth < 0) {
                        errors += "Unmatched closing parenthesis ')'"
                        break
                    }
                }
            }
        }
        if (depth > 0) errors += "Unclosed parenthesis: $depth '(' without matching ')'"
        return errors
    }
}
