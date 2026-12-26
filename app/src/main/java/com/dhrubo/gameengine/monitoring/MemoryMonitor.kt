package com.dhrubo.gameengine.monitoring

import android.app.ActivityManager
import android.content.Context

data class Memory(val usedMb: Long, val totalMb: Long) {
    val fraction get() = usedMb.toFloat() / totalMb.coerceAtLeast(1)
}

object MemoryMonitor {
    fun read(context: Context): Memory {
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        return Memory((info.totalMem - info.availMem) / 1048576, info.totalMem / 1048576)
    }
}
