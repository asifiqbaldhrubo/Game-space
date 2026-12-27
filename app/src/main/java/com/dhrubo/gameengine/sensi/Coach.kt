package com.dhrubo.gameengine.sensi

import android.content.Context
import com.dhrubo.gameengine.engine.Boost

/** Learns from what the player reports after each match. */
object Coach {
    const val HIGH = -1
    const val GOOD = 0
    const val LOW = 1

    data class State(val offset: Int, val matches: Int, val headshots: Int)

    fun state(c: Context) = Boost.prefs(c).let {
        State(it.getInt("coach.offset", 0), it.getInt("coach.matches", 0), it.getInt("coach.good", 0))
    }

    /** Big corrections first; smaller ones each time the answer flips or the aim is right. */
    fun report(c: Context, answer: Int) {
        val p = Boost.prefs(c)
        var step = p.getInt("coach.step", 6)
        val last = p.getInt("coach.last", GOOD)
        if (answer == GOOD) step = maxOf(2, step - 1)
        else if (last != GOOD && last != answer) step = maxOf(2, step / 2)
        val s = state(c)
        p.edit()
            .putInt("coach.offset", (s.offset + answer * step).coerceIn(-30, 30))
            .putInt("coach.matches", s.matches + 1)
            .putInt("coach.good", s.headshots + if (answer == GOOD) 1 else 0)
            .putInt("coach.step", step)
            .putInt("coach.last", answer)
            .apply()
    }

    fun reset(c: Context) = Boost.prefs(c).edit().remove("coach.offset").remove("coach.matches")
        .remove("coach.good").remove("coach.step").remove("coach.last").apply()
}
