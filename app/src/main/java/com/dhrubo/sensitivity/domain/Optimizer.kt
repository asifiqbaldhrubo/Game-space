package com.dhrubo.sensitivity.domain

import kotlin.math.abs
import kotlin.math.sqrt

sealed interface Advice {
    data class Wait(val why: String) : Advice
    data class Change(val param: Param, val from: Int, val to: Int, val reason: String) : Advice
}

data class Verdict(val ready: Boolean, val text: String)

/** Bounded coordinate descent: one value at a time, small steps, never past the slider. */
object Optimizer {
    const val STEP = 4
    private const val BIAS = 0.15

    fun advise(state: AppState, c: Conditions): Advice {
        val version = state.active ?: return Advice.Wait("Save your settings first.")
        val m = Metrics.of(Metrics.comparable(state, version.id, c))
        if (m.batches < 2 || m.valid < Metrics.MIN_VALID)
            return Advice.Wait("Need 2 steady batches and ${Metrics.MIN_VALID} clear shots. You have ${m.batches} and ${m.valid}.")
        val v = m.verticalBias
        val h = m.horizontalBias
        if (abs(h) >= BIAS && abs(h) > abs(v))
            return Advice.Wait("Misses lean ${if (h > 0) "right" else "left"}. Sensitivity rarely fixes a sideways lean: check thumb position, sleeve and fire button placement first.")
        if (abs(v) < BIAS)
            return Advice.Wait("No clear high or low lean (${m.above} above, ${m.below} below), so there is no evidence for a change. Keep these values or test one of your own.")
        val param = c.scope
        val from = version.values.getValue(param)
        val down = v > 0
        val failed = state.decisions.count {
            !it.accepted && it.param == param && it.conditions == c && it.from == from && (it.to < it.from) == down
        }
        if (failed >= 2) return Advice.Wait("Two smaller and larger steps this way already failed. Something else is likely causing the lean.")
        val step = if (failed == 0) STEP else STEP / 2
        val to = param.clamp(if (down) from - step else from + step)
        if (to == from) return Advice.Wait("${param.label} is already at the slider limit.")
        val side = if (down) "above" else "below"
        val count = if (down) m.above else m.below
        return Advice.Change(param, from, to, "$count of ${m.valid} shots went $side the head, so try ${if (down) "lower" else "higher"} ${param.label}. Trade-off: turning may feel ${if (down) "slower" else "harder to control"}.")
    }

    /** Two-proportion z test on headshot rate between the base and trial values. */
    fun judge(state: AppState, e: Experiment): Verdict {
        val a = Metrics.of(Metrics.comparable(state, e.baseId, e.conditions))
        val b = Metrics.of(Metrics.comparable(state, e.trialId, e.conditions))
        fun short(m: Metrics) = m.batches < 2 || m.valid < Metrics.MIN_VALID
        if (short(a)) return Verdict(false, "The old values have only ${a.valid} clear shots under these conditions; ${Metrics.MIN_VALID} in 2 batches are needed.")
        if (short(b)) return Verdict(false, "New values: ${b.valid}/${Metrics.MIN_VALID} clear shots in ${b.batches}/2 batches.")
        val pool = (a.head + b.head).toDouble() / (a.valid + b.valid)
        val se = sqrt(pool * (1 - pool) * (1.0 / a.valid + 1.0 / b.valid))
        val z = if (se == 0.0) 0.0 else (b.headRate - a.headRate) / se
        val rates = "Headshots ${pct(a.headRate)} → ${pct(b.headRate)}."
        return Verdict(true, rates + when {
            z > 1.64 -> " Likely better."
            z < -1.64 -> " Likely worse."
            else -> " No clear difference yet: more batches will tell."
        })
    }

    fun pct(x: Double) = "${Math.round(x * 100)}%"
}
