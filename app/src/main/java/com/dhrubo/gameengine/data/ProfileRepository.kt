package com.dhrubo.gameengine.data

import android.content.Context
import com.dhrubo.gameengine.engine.Boost

data class Profile(
    val mode: Int = 2,
    val hz: Int = 0,
    val scale: Int = 100,
    val dnd: Boolean = true,
    val closeApps: Boolean = true,
    val lockBrightness: Boolean = false,
)

class ProfileRepository(context: Context) {
    private val prefs = Boost.prefs(context)

    fun load(pkg: String) = Profile(
        prefs.getInt("$pkg.mode", 2), prefs.getInt("$pkg.hz", 0), prefs.getInt("$pkg.scale", 100),
        prefs.getBoolean("$pkg.dnd", true), prefs.getBoolean("$pkg.kill", true), prefs.getBoolean("$pkg.bright", false),
    )

    fun save(pkg: String, p: Profile) = prefs.edit()
        .putInt("$pkg.mode", p.mode).putInt("$pkg.hz", p.hz).putInt("$pkg.scale", p.scale)
        .putBoolean("$pkg.dnd", p.dnd).putBoolean("$pkg.kill", p.closeApps).putBoolean("$pkg.bright", p.lockBrightness)
        .apply()
}
