package com.dhrubo.gameengine.sensi

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.dhrubo.gameengine.engine.Boost
import com.dhrubo.gameengine.engine.Shell
import kotlin.math.roundToInt

/** Screen density through Shizuku, undone automatically unless the player keeps it. */
object Dpi {
    const val TRIAL_MS = 15_000L
    private val ui = Handler(Looper.getMainLooper())
    private var undo: Runnable? = null

    /** A modest change towards a 440 dp wide screen, never far from the phone's own density. */
    fun recommended(shortSidePx: Int, native: Int) =
        (shortSidePx * 160f / 440f).coerceIn(native * 0.85f, native * 1.1f).roundToInt()

    /** (factory density, current density), or null when it cannot be read. Blocking. */
    fun read(): Pair<Int, Int>? {
        val out = Shell.run("wm density")
        val native = Regex("Physical density: (\\d+)").find(out)?.groupValues?.get(1)?.toInt() ?: return null
        val current = Regex("Override density: (\\d+)").find(out)?.groupValues?.get(1)?.toInt() ?: native
        return native to current
    }

    fun pending(c: Context) = Boost.prefs(c).getLong("dpi.until", 0L)

    fun apply(c: Context, dpi: Int) {
        val app = c.applicationContext
        Shell.BG.execute {
            val now = read() ?: return@execute
            val before = if (now.first == now.second) "reset" else now.second.toString()
            Boost.prefs(app).edit().putString("dpi.before", before)
                .putLong("dpi.until", System.currentTimeMillis() + TRIAL_MS).commit()
            schedule(app, TRIAL_MS)
            Shell.run("wm density $dpi")
        }
    }

    private fun schedule(c: Context, delay: Long) {
        undo?.let { ui.removeCallbacks(it) }
        undo = Runnable { revert(c) }.also { ui.postDelayed(it, delay) }
    }

    fun keep(c: Context) {
        undo?.let { ui.removeCallbacks(it) }
        Boost.prefs(c).edit().remove("dpi.until").apply()
    }

    fun revert(c: Context) {
        val before = Boost.prefs(c).getString("dpi.before", "reset")!!
        keep(c)
        Shell.BG.execute { Shell.run("wm density $before") }
    }

    fun reset(c: Context) {
        keep(c)
        Shell.BG.execute { Shell.run("wm density reset") }
    }

    /** Finishes a trial that was still open when the app was closed. */
    fun recover(c: Context) {
        val until = pending(c)
        if (until == 0L || !Shell.ready()) return
        val left = until - System.currentTimeMillis()
        if (left <= 0) revert(c.applicationContext) else schedule(c.applicationContext, left)
    }
}
