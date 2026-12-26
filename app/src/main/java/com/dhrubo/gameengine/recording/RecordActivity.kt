package com.dhrubo.gameengine.recording

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import com.dhrubo.gameengine.engine.Boost

/** Invisible screen that shows Android's capture consent dialog. */
class RecordActivity : Activity() {
    private var microphone = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        microphone = Boost.prefs(this).getBoolean("mic", false)
        if (microphone && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        } else consent()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        microphone = results.firstOrNull() == PackageManager.PERMISSION_GRANTED
        consent()
    }

    private fun consent() = startActivityForResult(
        getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent(), 2
    )

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode == RESULT_OK && data != null) {
            startForegroundService(
                Intent(this, RecordService::class.java).putExtra("data", data).putExtra("mic", microphone)
            )
        }
        finish()
    }
}
