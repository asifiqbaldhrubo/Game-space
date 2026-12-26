package com.dhrubo.gameengine.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import com.dhrubo.gameengine.engine.Boost

data class Game(val pkg: String, val name: String, val icon: Drawable, val favourite: Boolean, val lastPlayed: Long)

class GameRepository(private val context: Context) {
    private val prefs get() = Boost.prefs(context)

    private fun launchable() = context.packageManager.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
    ).filter { it.activityInfo.packageName != context.packageName }

    /** All launchable apps as (package, name), for manual adding. */
    fun allApps(): List<Pair<String, String>> = launchable()
        .map { it.activityInfo.packageName to it.loadLabel(context.packageManager).toString() }
        .distinctBy { it.first }
        .sortedBy { it.second.lowercase() }

    fun games(): List<Game> {
        val pm = context.packageManager
        val added = set("added")
        val removed = set("removed")
        val favourites = set("favourites")
        return launchable()
            .filter {
                val p = it.activityInfo.packageName
                p !in removed && (p in added || it.activityInfo.applicationInfo.category == ApplicationInfo.CATEGORY_GAME)
            }
            .distinctBy { it.activityInfo.packageName }
            .map {
                val p = it.activityInfo.packageName
                Game(p, it.loadLabel(pm).toString(), it.loadIcon(pm), p in favourites, prefs.getLong("recent.$p", 0))
            }
            .sortedBy { it.name.lowercase() }
    }

    fun add(pkg: String) { edit("added", pkg, true); edit("removed", pkg, false) }
    fun remove(pkg: String) { edit("added", pkg, false); edit("removed", pkg, true) }
    fun favourite(pkg: String, on: Boolean) = edit("favourites", pkg, on)
    fun played(pkg: String) = prefs.edit().putLong("recent.$pkg", System.currentTimeMillis()).apply()

    private fun set(key: String): Set<String> = prefs.getStringSet(key, emptySet()) ?: emptySet()

    private fun edit(key: String, value: String, add: Boolean) {
        val s = set(key).toMutableSet()
        if (add) s.add(value) else s.remove(value)
        prefs.edit().putStringSet(key, s).apply()
    }
}
