package com.dhrubo.gameengine.sensi

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import com.dhrubo.gameengine.monitoring.BatteryMonitor
import com.dhrubo.gameengine.monitoring.ThermalMonitor
import kotlin.math.hypot
import kotlin.math.roundToInt

data class Device(
    val model: String, val android: String, val chip: String, val ramGb: Double,
    val width: Int, val height: Int, val dpi: Float, val inches: Double,
    val maxHz: Int, val nowHz: Int, val temperature: String, val thermal: String,
)

data class Result(val values: List<Int>, val fireSize: Int, val fireRightMm: Float, val fireBottomMm: Float)

object SensiEngine {
    val NAMES = listOf("General", "Red Dot", "2x Scope", "4x Scope", "Sniper Scope", "Free Look")
    @Suppress("DEPRECATION")
    fun metrics(context: Context): DisplayMetrics {
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        return DisplayMetrics().also { display.getRealMetrics(it) }
    }

    /** Real pixels per inch; some phones report a wrong xdpi, so fall back to the density. */
    fun dpi(m: DisplayMetrics): Float =
        DisplayMetrics.DENSITY_DEVICE_STABLE.let { own -> if (m.xdpi > own * 0.75f && m.xdpi < own * 1.25f) m.xdpi else own.toFloat() }

    fun scan(context: Context): Device {
        val m = metrics(context)
        val dpi = dpi(m)
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        return Device(
            model = "${Build.MANUFACTURER} ${Build.MODEL}",
            android = "Android ${Build.VERSION.RELEASE}",
            chip = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else Build.HARDWARE,
            ramGb = memory.totalMem / 1073741824.0,
            width = minOf(m.widthPixels, m.heightPixels),
            height = maxOf(m.widthPixels, m.heightPixels),
            dpi = dpi,
            inches = hypot(m.widthPixels / dpi.toDouble(), m.heightPixels / dpi.toDouble()),
            maxHz = display.supportedModes.maxOf { it.refreshRate.roundToInt() },
            nowHz = display.refreshRate.roundToInt(),
            temperature = "${BatteryMonitor.read(context).temperature}°C",
            thermal = ThermalMonitor.status(context).toString(),
        )
    }

    fun baseline(d: Device): List<Int> {
        val base = when {
            d.ramGb <= 4.2 -> listOf(190, 185, 168, 146, 88, 120)
            d.ramGb <= 6.2 -> listOf(185, 180, 163, 141, 85, 115)
            else -> listOf(180, 175, 158, 136, 83, 110)
        }
        val hz = if (d.maxHz >= 120) 0 else if (d.maxHz >= 90) 2 else 5
        return base.map { (it + hz).coerceAtMost(200) }
    }

    /**
     * Headshot values on the 0-200 scale. The player's own values are the best start when given,
     * otherwise a public-guide baseline; what their matches taught is added on top.
     */
    fun generate(d: Device, near: Int, scope: Int, own: List<Int>?, hudSize: Int, fit: Int = 0): Result {
        val tune = listOf(near, near, scope, scope, 0, 0)
        val values = (own ?: baseline(d)).mapIndexed { i, v -> (v + tune[i]).coerceIn(0, 200) }

        // Smaller screens get a slightly larger button. A measured button stays close to what the thumb knows.
        val size = if (hudSize > 0) hudSize.coerceIn(45, 60)
        else (50 * (6.5 / d.inches.coerceIn(5.0, 8.0)) - 2).roundToInt().coerceIn(35, 70)
        // The player's thumb has the last word on size.
        return Result(values, (size + fit).coerceIn(35, 70), 27f, 22f)
    }
}
