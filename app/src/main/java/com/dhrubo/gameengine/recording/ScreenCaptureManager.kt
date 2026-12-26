package com.dhrubo.gameengine.recording

import android.content.ContentValues
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.view.WindowManager

/** Records the screen to Movies/DhruboEngine using an approved MediaProjection. */
class ScreenCaptureManager(private val context: Context) {
    private var projection: MediaProjection? = null
    private var recorder: MediaRecorder? = null
    private var screen: VirtualDisplay? = null
    private var file: ParcelFileDescriptor? = null
    private var uri: Uri? = null

    fun start(p: MediaProjection, microphone: Boolean, onEnd: () -> Unit) {
        val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val shrink = minOf(1f, 1920f / maxOf(bounds.width(), bounds.height()))
        val w = (bounds.width() * shrink).toInt() / 2 * 2
        val h = (bounds.height() * shrink).toInt() / 2 * 2
        projection = p
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() = onEnd()
        }, Handler(Looper.getMainLooper()))

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "DGE_${System.currentTimeMillis()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/DhruboEngine")
        }
        uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        file = context.contentResolver.openFileDescriptor(uri!!, "w")

        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        recorder = r
        if (microphone) r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
        if (microphone) r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setVideoSize(w, h)
        r.setVideoFrameRate(60)
        r.setVideoEncodingBitRate(12_000_000)
        r.setOutputFile(file!!.fileDescriptor)
        r.prepare()
        screen = p.createVirtualDisplay(
            "dge", w, h, context.resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null,
        )
        r.start()
    }

    /** Returns true if a video was saved. */
    fun stop(): Boolean {
        val saved = recorder?.let { runCatching { it.stop() }.isSuccess } ?: false
        recorder?.release()
        screen?.release()
        projection?.stop()
        file?.close()
        if (!saved) uri?.let { context.contentResolver.delete(it, null, null) }
        recorder = null; screen = null; projection = null; file = null; uri = null
        return saved
    }
}
