package com.dhrubo.gameengine.sensi

import android.content.Context
import com.dhrubo.gameengine.engine.Boost

/** Learns from what the player reports after each match, separately for close and scoped fights. */
object Coach {
    const val HIGH = -1
    const val GOOD = 0
    const val LOW = 1
    const val NEAR = "near"
    const val SCOPE = "scope"

    data class State(val offset: Int, val matches: Int, val headshots: Int)

    fun state(c: Context, range: String) = Boost.prefs(c).let {
        State(it.getInt("coach.$range.offset", 0), it.getInt("coach.$range.matches", 0), it.getInt("coach.$range.good", 0))
    }

    /** Big corrections first; smaller ones each time the answer flips or the aim is right. */
    fun report(c: Context, range: String, answer: Int) {
        val p = Boost.prefs(c)
        var step = p.getInt("coach.$range.step", 6)
        val last = p.getInt("coach.$range.last", GOOD)
        if (answer == GOOD) step = maxOf(2, step - 1)
        else if (last != GOOD && last != answer) step = maxOf(2, step / 2)
        val s = state(c, range)
        p.edit()
            .putInt("coach.$range.offset", (s.offset + answer * step).coerceIn(-30, 30))
            .putInt("coach.$range.matches", s.matches + 1)
            .putInt("coach.$range.good", s.headshots + if (answer == GOOD) 1 else 0)
            .putInt("coach.$range.step", step)
            .putInt("coach.$range.last", answer)
            .apply()
    }

    /** Fire button change from how it feels under the thumb, in game percent. */
    fun fit(c: Context) = Boost.prefs(c).getInt("fire.fit", 0)

    fun resize(c: Context, by: Int) =
        Boost.prefs(c).edit().putInt("fire.fit", (fit(c) + by).coerceIn(-10, 10)).apply()

    fun reset(c: Context) {
        val p = Boost.prefs(c)
        p.edit().also { e -> p.all.keys.filter { it.startsWith("coach.") }.forEach { e.remove(it) } }.apply()
    }
}
