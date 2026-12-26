package com.dhrubo.gameengine.permissions

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import com.dhrubo.gameengine.engine.Shell
import rikka.shizuku.Shizuku

object PermissionManager {
    private const val SHIZUKU = "moe.shizuku.privileged.api"

    fun overlay(context: Context) = Settings.canDrawOverlays(context)

    fun requestOverlay(context: Context) = context.startActivity(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
    )

    fun shizukuReady() = Shell.ready()

    /** Takes the next step towards a Shizuku connection and returns a hint. */
    fun connectShizuku(context: Context): String = runCatching {
        if (!Shizuku.pingBinder()) {
            val app = context.packageManager.getLaunchIntentForPackage(SHIZUKU)
            context.startActivity(app ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
            "Start Shizuku with Wireless debugging, then come back"
        } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(1)
            "Allow the request from Shizuku"
        } else "Shizuku is connected"
    }.getOrDefault("Open Shizuku and allow this app there")
}
