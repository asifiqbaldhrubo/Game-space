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
    val STYLES = listOf("Headshot", "Rush", "Balanced", "Sniper")
    val FEELS = listOf("Over head", "Just right", "At chest")

    @Suppress("DEPRECATION")
    fun metrics(context: Context): DisplayMetrics {
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        return DisplayMetrics().also { display.getRealMetrics(it) }
    }

    /** Real pixels per inch; some phones report a wrong xdpi, so fall back to the density. */
    fun dpi(m: DisplayMetrics): Float =
        if (m.xdpi > m.densityDpi * 0.75f && m.xdpi < m.densityDpi * 1.25f) m.xdpi else m.densityDpi.toFloat()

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

    /** Starting values on the 0-200 scale, estimated from public guides. */
    fun generate(d: Device, style: Int, feel: Int): Result {
        val base = when {
            d.ramGb <= 4.2 -> listOf(180, 175, 160, 140, 85, 120)
            d.ramGb <= 6.2 -> listOf(175, 170, 155, 135, 82, 115)
            else -> listOf(170, 165, 150, 130, 80, 110)
        }
        val styled = listOf(
            listOf(10, 10, 8, 6, 3, 0), listOf(12, 8, 0, -4, -5, 10),
            listOf(0, 0, 0, 0, 0, 0), listOf(-5, -5, -5, -8, -12, 0),
        )[style]
        val felt = listOf(listOf(-8, -8, -5, -4, 0, 0), List(6) { 0 }, listOf(8, 8, 5, 4, 0, 0))[feel]
        val hz = if (d.maxHz >= 120) 0 else if (d.maxHz >= 90) 2 else 5
        val values = base.indices.map { (base[it] + styled[it] + felt[it] + hz).coerceIn(0, 200) }

        // Smaller screens get a slightly larger button, so it stays the same size under the thumb.
        val size = (50 * (6.5 / d.inches.coerceIn(5.0, 8.0)) + listOf(-2, 4, 0, -4)[style]).roundToInt().coerceIn(35, 70)
        // Lower button for headshots leaves more room to drag upwards.
        val bottom = listOf(22f, 24f, 25f, 28f)[style]
        return Result(values, size, 27f, bottom)
    }
}
