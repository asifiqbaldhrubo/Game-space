package com.dhrubo.gameengine.sensi

import android.content.Context
import com.dhrubo.gameengine.engine.Boost
import kotlin.math.abs

/** The player's real fire button, measured on a screenshot of their Custom HUD. */
object Hud {
    fun size(c: Context) = Boost.prefs(c).getInt("hud.size", 0)

    fun matches(d: Device, imageW: Int, imageH: Int) =
        imageW > imageH && abs(imageW.toFloat() / imageH - d.height.toFloat() / d.width) < 0.04f

    /** Centre and diameter are in screenshot pixels, which cover the whole screen. */
    fun save(c: Context, d: Device, imageW: Int, imageH: Int, x: Float, y: Float, diameter: Float, hudSize: Int) {
        val scale = d.height.toFloat() / imageW
        val mm = 25.4f / d.dpi
        val right = (imageW - x) * scale * mm
        val bottom = (imageH - y) * scale * mm
        Boost.prefs(c).edit()
            .putFloat("guide.right", right)
            // A headshot drags upwards, so a high button is brought down to leave room above it.
            .putFloat("guide.bottom", bottom.coerceAtMost(26f))
            .putFloat("guide.pxpct", diameter * scale / hudSize)
            .putInt("hud.size", hudSize)
            .apply()
    }

    fun clear(c: Context) = Boost.prefs(c).edit()
        .remove("guide.right").remove("guide.bottom").remove("guide.pxpct").remove("hud.size").apply()
}
