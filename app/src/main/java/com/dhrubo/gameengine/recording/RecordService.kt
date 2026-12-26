package com.dhrubo.gameengine.recording

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.IBinder
import android.widget.Toast

class RecordService : Service() {
    companion object {
        var active = false
            private set
    }

    private val capture by lazy { ScreenCaptureManager(this) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop" || intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (active) return START_NOT_STICKY
        val microphone = intent.getBooleanExtra("mic", false)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("rec", "Screen recording", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, RecordService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE
        )
        val note = Notification.Builder(this, "rec")
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("Recording. Tap to stop.")
            .setContentIntent(stop).build()
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        if (microphone) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        try {
            startForeground(2, note, type)
            @Suppress("DEPRECATION")
            val data = intent.getParcelableExtra<Intent>("data")!!
            val projection = getSystemService(MediaProjectionManager::class.java)
                .getMediaProjection(Activity.RESULT_OK, data)!!
            capture.start(projection, microphone) { stopSelf() }
            active = true
        } catch (e: Exception) {
            Toast.makeText(this, "Recording failed: ${e.message}", Toast.LENGTH_LONG).show()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        val saved = capture.stop()
        if (active && saved) Toast.makeText(this, "Saved to Movies/DhruboEngine", Toast.LENGTH_SHORT).show()
        active = false
        super.onDestroy()
    }
}
