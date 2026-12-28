package com.dhrubo.gameengine

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.dhrubo.gameengine.data.GameRepository
import com.dhrubo.gameengine.engine.Boost
import com.dhrubo.gameengine.engine.Shell
import com.dhrubo.gameengine.overlay.OverlayService
import com.dhrubo.gameengine.permissions.PermissionManager
import com.dhrubo.gameengine.sensi.Dpi
import com.dhrubo.gameengine.ui.App
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    /** Bumped whenever permissions or connections may have changed. */
    private var version by mutableIntStateOf(0)
    private val arrived = Shizuku.OnBinderReceivedListener { runOnUiThread { Dpi.recover(this); version++ } }
    private val died = Shizuku.OnBinderDeadListener { runOnUiThread { version++ } }
    private val answered = Shizuku.OnRequestPermissionResultListener { _, _ -> runOnUiThread { version++ } }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the status and navigation bars, with light icons on the dark background.
        enableEdgeToEdge(
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        Shizuku.addBinderReceivedListenerSticky(arrived)
        Shizuku.addBinderDeadListener(died)
        Shizuku.addRequestPermissionResultListener(answered)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 2)
        // Ask for the fastest refresh rate so animations stay smooth.
        window.attributes = window.attributes.apply {
            val screen = getSystemService(android.hardware.display.DisplayManager::class.java)
                .getDisplay(android.view.Display.DEFAULT_DISPLAY)
            val now = screen.mode
            screen.supportedModes
                .filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
                .maxByOrNull { it.refreshRate }
                ?.let { preferredDisplayModeId = it.modeId; preferredRefreshRate = it.refreshRate }
        }
        Dpi.recover(this)
        setContent { App(version, ::launch, intent.getIntExtra("tab", 0).coerceIn(0, 2)) }
    }

    override fun onResume() {
        super.onResume()
        version++
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(arrived)
        Shizuku.removeBinderDeadListener(died)
        Shizuku.removeRequestPermissionResultListener(answered)
        super.onDestroy()
    }

    private fun launch(pkg: String) {
        val game = packageManager.getLaunchIntentForPackage(pkg) ?: return
        GameRepository(this).played(pkg)
        if (!Shell.ready()) Toast.makeText(this, "Shizuku off: opening without boost", Toast.LENGTH_SHORT).show()
        Shell.BG.execute {
            Boost.apply(applicationContext, pkg)
            runOnUiThread {
                if (PermissionManager.overlay(this)) {
                    startForegroundService(Intent(this, OverlayService::class.java).putExtra("pkg", pkg))
                }
                startActivity(game)
            }
        }
    }
}
