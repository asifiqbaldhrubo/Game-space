package com.dhrubo.gameengine.monitoring

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import kotlin.math.roundToInt

object DisplayMonitor {
    private fun display(context: Context) =
        context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)

    fun hz(context: Context) = display(context).refreshRate.roundToInt()
    fun rates(context: Context) = display(context).supportedModes.map { it.refreshRate.roundToInt() }.distinct().sorted()
    fun resolution(context: Context) = display(context).mode.let { "${it.physicalWidth} x ${it.physicalHeight}" }
}
