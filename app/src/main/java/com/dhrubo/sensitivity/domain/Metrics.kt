package com.dhrubo.sensitivity.domain

import kotlin.math.sqrt

data class Metrics(
    val batches: Int, val total: Int, val valid: Int, val head: Int, val body: Int,
    val above: Int, val below: Int, val left: Int, val right: Int,
    /** Standard deviation of per-batch headshot rate, in points; null below two batches. */
    val spread: Double?,
) {
    private fun ratio(n: Int) = if (valid == 0) 0.0 else n.toDouble() / valid
    val headRate get() = ratio(head)
    val accuracy get() = ratio(head + body)
    val bodyRate get() = ratio(body)
    /** Positive means shots go above the head. */
    val verticalBias get() = ratio(above) - ratio(below)
    /** Positive means shots go right. */
    val horizontalBias get() = ratio(right) - ratio(left)

    /** 95 % Wilson score interval for the headshot rate. */
    val headInterval: Pair<Double, Double> get() {
        if (valid == 0) return 0.0 to 1.0
        val z = 1.96
        val n = valid.toDouble()
        val d = 1 + z * z / n
        val c = (headRate + z * z / (2 * n)) / d
        val h = z * sqrt(headRate * (1 - headRate) / n + z * z / (4 * n * n)) / d
        return (c - h).coerceAtLeast(0.0) to (c + h).coerceAtMost(1.0)
    }

    val confidence get() = when {
        batches >= 3 && valid >= 80 && (spread ?: 100.0) <= 10.0 -> "High"
        batches >= 2 && valid >= MIN_VALID -> "Medium"
        else -> "Low"
    }

    companion object {
        const val MIN_VALID = 40

        fun of(list: List<Batch>): Metrics {
            val shots = list.flatMap { it.shots }
            fun count(o: Outcome) = shots.count { it == o }
            val rates = list.mapNotNull { b ->
                val valid = b.shots.count { it != Outcome.UNCERTAIN }
                if (valid == 0) null else 100.0 * b.shots.count { it == Outcome.HEAD } / valid
            }
            val spread = if (rates.size < 2) null else {
                val mean = rates.average()
                sqrt(rates.sumOf { (it - mean) * (it - mean) } / (rates.size - 1))
            }
            return Metrics(
                list.size, shots.size, shots.size - count(Outcome.UNCERTAIN), count(Outcome.HEAD), count(Outcome.BODY),
                count(Outcome.ABOVE), count(Outcome.BELOW), count(Outcome.LEFT), count(Outcome.RIGHT), spread,
            )
        }

        /** Batches that may be pooled: same values, same conditions, no frame drops or heat. */
        fun comparable(state: AppState, versionId: Int, c: Conditions) =
            state.batches.filter { it.versionId == versionId && it.conditions == c && !it.unstable }
    }
}
