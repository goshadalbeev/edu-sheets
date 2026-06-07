package com.example.sheets.core.template.domain.service

import com.example.sheets.core.common.AdmissionRule
import com.example.sheets.core.common.AggregationType
import com.example.sheets.core.common.IndicatorType
import com.example.sheets.core.common.RoundingMode
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

class IndicatorEvaluator {
    fun evaluate(
        config: Map<String, Any?>,
        ctx: RowContext,
    ): EvaluationResult {
        val typeRaw =
            config["indicatorType"] as? String
                ?: return EvaluationResult(null, null, listOf("indicatorType is not set"))
        val indicatorType =
            runCatching { IndicatorType.valueOf(typeRaw) }.getOrNull()
                ?: return EvaluationResult(null, null, listOf("Unknown indicatorType='$typeRaw'"))

        val handler =
            handlers[indicatorType]
                ?: return EvaluationResult(null, null, listOf("No handler registered for $indicatorType"))

        val rounding =
            (config["rounding"] as? String)?.let {
                runCatching { RoundingMode.valueOf(it) }.getOrNull()
            } ?: RoundingMode.NONE

        val raw = handler.evaluate(config, ctx)
        return raw.copy(value = applyRounding(raw.value, rounding))
    }

    private val handlers: Map<IndicatorType, ScenarioHandler> =
        mapOf(
            IndicatorType.TOTAL_SCORE to TotalScoreHandler,
            IndicatorType.AVERAGE_SCORE to AverageScoreHandler,
            IndicatorType.ADMISSION to AdmissionHandler,
            IndicatorType.SEMESTER_GRADE to SemesterGradeHandler,
            IndicatorType.ATTENDANCE_RATE to AttendanceRateHandler,
            IndicatorType.CUSTOM to CustomHandler,
        )

    private interface ScenarioHandler {
        fun evaluate(
            config: Map<String, Any?>,
            ctx: RowContext,
        ): EvaluationResult
    }

    private object TotalScoreHandler : ScenarioHandler {
        override fun evaluate(
            config: Map<String, Any?>,
            ctx: RowContext,
        ): EvaluationResult {
            val sources = readSources(config, ctx)
            return when (readAggregation(config)) {
                AggregationType.SUM -> numeric(sources.sumOf { it.value ?: 0.0 })
                AggregationType.WEIGHTED_AVERAGE -> weightedAverage(sources)
                else -> EvaluationResult(null, null, listOf("TOTAL_SCORE: unsupported aggregation"))
            }
        }
    }

    private object AverageScoreHandler : ScenarioHandler {
        override fun evaluate(
            config: Map<String, Any?>,
            ctx: RowContext,
        ): EvaluationResult {
            val sources = readSources(config, ctx).filter { it.value != null }
            if (sources.isEmpty()) return EvaluationResult(null, null, listOf("AVERAGE_SCORE: no source values"))
            return when (readAggregation(config)) {
                AggregationType.AVERAGE -> numeric(sources.sumOf { it.value!! } / sources.size)
                AggregationType.WEIGHTED_AVERAGE -> weightedAverage(sources)
                else -> EvaluationResult(null, null, listOf("AVERAGE_SCORE: unsupported aggregation"))
            }
        }
    }

    private object AdmissionHandler : ScenarioHandler {
        override fun evaluate(
            config: Map<String, Any?>,
            ctx: RowContext,
        ): EvaluationResult {
            val ruleRaw = config["admissionRule"] as? String
            val rule =
                runCatching { ruleRaw?.let { AdmissionRule.valueOf(it) } }.getOrNull()
                    ?: return EvaluationResult(null, null, listOf("ADMISSION: admissionRule is not set"))
            val threshold = (config["threshold"] as? Number)?.toDouble()
            val sources = readSources(config, ctx)

            val pass: Boolean =
                when (rule) {
                    AdmissionRule.ALL_REQUIRED_PASSED -> {
                        val requiredSources = sources.filter { src -> src.meta["required"] as? Boolean ?: true }
                        requiredSources.isNotEmpty() &&
                            requiredSources.all { src ->
                                val minScore = (src.meta["minScore"] as? Number)?.toDouble() ?: 0.0
                                (src.value ?: Double.NEGATIVE_INFINITY) >= minScore
                            }
                    }

                    AdmissionRule.MIN_COUNT -> {
                        if (threshold == null) return EvaluationResult(null, null, listOf("ADMISSION.MIN_COUNT: threshold is not set"))
                        val passed =
                            sources.count { src ->
                                val minScore = (src.meta["minScore"] as? Number)?.toDouble() ?: 0.0
                                (src.value ?: Double.NEGATIVE_INFINITY) >= minScore
                            }
                        passed.toDouble() >= threshold
                    }

                    AdmissionRule.MIN_TOTAL_SCORE -> {
                        if (threshold ==
                            null
                        ) {
                            return EvaluationResult(null, null, listOf("ADMISSION.MIN_TOTAL_SCORE: threshold is not set"))
                        }
                        sources.sumOf { it.value ?: 0.0 } >= threshold
                    }

                    AdmissionRule.MIN_ATTENDANCE -> {
                        if (threshold == null) return EvaluationResult(null, null, listOf("ADMISSION.MIN_ATTENDANCE: threshold is not set"))
                        val present = (config["presentValues"] as? List<*>).orEmpty().map { it.toString() }
                        val total = sources.size
                        if (total == 0) {
                            false
                        } else {
                            val visited = sources.count { it.rawString != null && it.rawString in present }
                            (visited.toDouble() / total) * 100.0 >= threshold
                        }
                    }
                }

            return EvaluationResult(if (pass) 1.0 else 0.0, if (pass) "Допущен" else "Не допущен", emptyList())
        }
    }

    private object SemesterGradeHandler : ScenarioHandler {
        override fun evaluate(
            config: Map<String, Any?>,
            ctx: RowContext,
        ): EvaluationResult {
            val aggregation = readAggregation(config)
            val base: Double? =
                (config["sourceIndicatorId"] as? Number)?.toLong()?.let {
                    ctx.indicatorValues[it]
                } ?: run {
                    val sources = readSources(config, ctx)
                    if (sources.isEmpty()) null else sources.sumOf { it.value ?: 0.0 }
                }

            return when (aggregation) {
                AggregationType.SCALE_MAPPING -> {
                    if (base == null) return EvaluationResult(null, null, listOf("SEMESTER_GRADE: base value is null"))
                    @Suppress("UNCHECKED_CAST")
                    val mapping = (config["scaleMapping"] as? List<Map<String, Any?>>).orEmpty()
                    val match =
                        mapping.firstOrNull { row ->
                            val from = (row["from"] as? Number)?.toDouble() ?: Double.NEGATIVE_INFINITY
                            val to = (row["to"] as? Number)?.toDouble() ?: Double.POSITIVE_INFINITY
                            base in from..to
                        }
                    if (match == null) {
                        EvaluationResult(null, "—", listOf("SEMESTER_GRADE: base=$base не попало ни в один диапазон"))
                    } else {
                        val grade = match["grade"]
                        val numeric = (grade as? Number)?.toDouble()
                        EvaluationResult(numeric, grade?.toString(), emptyList())
                    }
                }

                AggregationType.CUSTOM -> {
                    EvaluationResult(null, null, listOf("SEMESTER_GRADE × CUSTOM: expression eval is not implemented yet"))
                }

                else -> {
                    EvaluationResult(null, null, listOf("SEMESTER_GRADE: unsupported aggregation=$aggregation"))
                }
            }
        }
    }

    private object AttendanceRateHandler : ScenarioHandler {
        override fun evaluate(
            config: Map<String, Any?>,
            ctx: RowContext,
        ): EvaluationResult {
            val sources = readSources(config, ctx)
            if (sources.isEmpty()) return EvaluationResult(null, "—", listOf("ATTENDANCE_RATE: no source lessons"))
            val present = (config["presentValues"] as? List<*>).orEmpty().map { it.toString() }
            val visited = sources.count { it.rawString != null && it.rawString in present }
            val ratio = visited.toDouble() / sources.size
            return EvaluationResult(ratio, "%.1f%%".format(ratio * 100), emptyList())
        }
    }

    private object CustomHandler : ScenarioHandler {
        override fun evaluate(
            config: Map<String, Any?>,
            ctx: RowContext,
        ): EvaluationResult {
            val expr = (config["expression"] as? String).orEmpty()
            if (expr.isBlank()) return EvaluationResult(null, null, listOf("CUSTOM: expression is empty"))
            return EvaluationResult(null, null, listOf("CUSTOM: expression evaluation is not implemented yet"))
        }
    }

    private fun applyRounding(
        value: Double?,
        mode: RoundingMode,
    ): Double? {
        if (value == null) return null
        return when (mode) {
            RoundingMode.NONE -> value
            RoundingMode.ROUND -> value.roundToLong().toDouble()
            RoundingMode.FLOOR -> floor(value)
            RoundingMode.CEILING -> ceil(value)
        }
    }

    companion object {
        private fun readSources(
            config: Map<String, Any?>,
            ctx: RowContext,
        ): List<SourceValue> {
            val ids =
                (config["sourceColumnIds"] as? List<*>)
                    .orEmpty()
                    .mapNotNull { (it as? Number)?.toLong() }
            return ids.map { id ->
                val meta = ctx.sourceMeta[id] ?: emptyMap()
                val value = ctx.sourceValues[id]
                SourceValue(
                    columnId = id,
                    value = value as? Double ?: (value as? Number)?.toDouble(),
                    rawString = value?.toString(),
                    meta = meta,
                )
            }
        }

        private fun readAggregation(config: Map<String, Any?>): AggregationType? {
            val raw = config["aggregationType"] as? String ?: return null
            return runCatching { AggregationType.valueOf(raw) }.getOrNull()
        }

        private fun numeric(value: Double): EvaluationResult = EvaluationResult(value, value.toString(), emptyList())

        private fun weightedAverage(sources: List<SourceValue>): EvaluationResult {
            val totalWeight = sources.sumOf { (it.meta["weight"] as? Number)?.toDouble() ?: 0.0 }
            if (totalWeight == 0.0) {
                return EvaluationResult(null, null, listOf("WEIGHTED_AVERAGE: total weight is 0"))
            }
            val weighted =
                sources.sumOf {
                    val w = (it.meta["weight"] as? Number)?.toDouble() ?: 0.0
                    val v = it.value ?: 0.0
                    v * w
                }
            val result = weighted / totalWeight
            return numeric(result)
        }
    }
}

data class RowContext(
    val sourceValues: Map<Long, Any?> = emptyMap(),
    val indicatorValues: Map<Long, Double?> = emptyMap(),
    val sourceMeta: Map<Long, Map<String, Any?>> = emptyMap(),
)

private data class SourceValue(
    val columnId: Long,
    val value: Double?,
    val rawString: String?,
    val meta: Map<String, Any?>,
)

data class EvaluationResult(
    val value: Double?,
    val display: String?,
    val warnings: List<String>,
)
