package com.dhrubo.gameengine.monitoring

import com.dhrubo.gameengine.engine.Shell
import java.io.File

class CpuMonitor {
    private var total = 0L
    private var idle = 0L

    /** Load 0..1, or null if unavailable. Needs Shizuku. Call off the main thread. */
    fun load(): Float? {
        val f = Shell.run("head -1 /proc/stat").trim().split(Regex("\\s+"))
        if (f.size < 6 || f[0] != "cpu") return null
        val n = f.drop(1).take(8).map { it.toLongOrNull() ?: return null }
        val t = n.sum()
        val i = n[3] + n[4]
        val result = if (total == 0L || t == total) null else 1f - (i - idle).toFloat() / (t - total)
        total = t
        idle = i
        return result
    }

    /** Current clock of each core in MHz; empty if this phone hides it. */
    fun clocks(): List<Int> = (0 until Runtime.getRuntime().availableProcessors()).mapNotNull {
        val path = "/sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq"
        val text = runCatching { File(path).readText() }.getOrElse { Shell.run("cat $path") }
        text.trim().toIntOrNull()?.div(1000)
    }
}
