package com.dhrubo.gameengine.sensi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.dhrubo.gameengine.engine.Boost
import kotlin.math.roundToInt

/** A liquid ring marking where the fire button goes. It only draws; it never taps the game. */
class GuideService : Service() {
    private lateinit var wm: WindowManager
    private var ring: Ring? = null
    private var bar: LinearLayout? = null
    private lateinit var ringParams: WindowManager.LayoutParams
    private var moving = false
    private var calibrating = false
    private var rightMm = 27f
    private var bottomMm = 22f
    private var size = 50
    private var hudSize = 50
    private var ringPx = 0f
    private var first = Color.rgb(139, 124, 255)
    private var second = Color.rgb(64, 224, 255)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("guide", "Fire button guide", NotificationManager.IMPORTANCE_LOW))
        startForeground(2, Notification.Builder(this, "guide")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Fire button guide is on").build())
        wm = getSystemService(WindowManager::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent ?: return START_NOT_STICKY
        val p = Boost.prefs(this)
        rightMm = p.getFloat("guide.right", intent.getFloatExtra("right", 27f))
        bottomMm = p.getFloat("guide.bottom", intent.getFloatExtra("bottom", 22f))
        size = intent.getIntExtra("size", 50)
        first = intent.getIntExtra("first", first)
        second = intent.getIntExtra("second", second)
        moving = false
        calibrating = false
        remove()
        show()
        return START_NOT_STICKY
    }

    private fun px(mm: Float) = mm / 25.4f * SensiEngine.dpi(SensiEngine.metrics(this))
    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    /** Exact after calibration; an estimate before it. */
    private fun diameter(): Int {
        if (calibrating) return ringPx.roundToInt()
        val perPercent = Boost.prefs(this).getFloat("guide.pxpct", 0f)
        return (if (perPercent > 0f) perPercent * size else px(7f + size * 0.12f)).roundToInt()
    }

    private fun params(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        // Measure from the real screen edges, ignoring the status and navigation bars.
        fitInsetsTypes = 0
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }

    private fun ringFlags() = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
        (if (moving) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)

    private fun place() {
        val m = SensiEngine.metrics(this)
        val d = diameter()
        ringParams.width = d
        ringParams.height = d
        ringParams.x = (m.widthPixels - px(rightMm) - d / 2f).roundToInt()
        ringParams.y = (m.heightPixels - px(bottomMm) - d / 2f).roundToInt()
    }

    private fun refresh() {
        val view = ring ?: return
        ringParams.flags = ringFlags()
        place()
        wm.updateViewLayout(view, ringParams)
    }

    private fun show() {
        val view = Ring(this)
        ringParams = params(diameter(), diameter(), ringFlags())
        // Android 12+ only passes touches through overlays that are at most 80% opaque.
        ringParams.alpha = 0.8f
        place()
        var lastX = 0f
        var lastY = 0f
        view.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_MOVE) {
                val mm = 25.4f / SensiEngine.dpi(SensiEngine.metrics(this))
                rightMm -= (e.rawX - lastX) * mm
                bottomMm -= (e.rawY - lastY) * mm
                refresh()
            }
            lastX = e.rawX
            lastY = e.rawY
            true
        }
        wm.addView(view, ringParams)
        ring = view
        showBar()
    }

    private fun showBar() {
        bar?.let { wm.removeView(it) }
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.background = GradientDrawable().apply {
            setColor(Color.argb(225, 24, 22, 38))
            cornerRadius = dp(26).toFloat()
            setStroke(dp(1), Color.argb(90, 255, 255, 255))
        }
        box.setPadding(dp(8), dp(4), dp(8), dp(4))
        fun row() = LinearLayout(this).also { it.gravity = Gravity.CENTER; box.addView(it) }
        fun item(row: LinearLayout, label: String, action: ((TextView) -> Unit)? = null) = TextView(this).also { t ->
            t.text = label
            t.setTextColor(Color.WHITE)
            t.textSize = 14f
            t.setPadding(dp(13), dp(10), dp(13), dp(10))
            if (action != null) t.setOnClickListener { action(t) }
            row.addView(t)
        }

        if (!calibrating) {
            val r = row()
            item(r, if (moving) "Lock" else "Move") {
                moving = !moving
                it.text = if (moving) "Lock" else "Move"
                if (!moving) Boost.prefs(this).edit().putFloat("guide.right", rightMm)
                    .putFloat("guide.bottom", bottomMm).apply()
                refresh()
            }
            item(r, "Match my size") {
                ringPx = diameter().toFloat()
                hudSize = size
                calibrating = true
                moving = true
                refresh()
                showBar()
            }
            item(r, "Close") { stopSelf() }
        } else {
            val target = rightMm to bottomMm
            item(row(), "Drag the ring over your fire button")
            val a = row()
            item(a, "Ring  −") { ringPx = (ringPx * 0.97f).coerceAtLeast(40f); refresh() }
            item(a, "+") { ringPx = (ringPx * 1.03f).coerceAtMost(600f); refresh() }
            val b = row()
            var label: TextView? = null
            item(b, "−") { hudSize = (hudSize - 1).coerceAtLeast(10); label?.text = "Game shows $hudSize%" }
            label = item(b, "Game shows $hudSize%")
            item(b, "+") { hudSize = (hudSize + 1).coerceAtMost(200); label?.text = "Game shows $hudSize%" }
            item(row(), "Save size") {
                Boost.prefs(this).edit().putFloat("guide.pxpct", ringPx / hudSize).apply()
                calibrating = false
                moving = false
                rightMm = Boost.prefs(this).getFloat("guide.right", 27f)
                bottomMm = Boost.prefs(this).getFloat("guide.bottom", 22f)
                refresh()
                showBar()
            }
        }
        val p = params(-2, -2, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        p.y = dp(10)
        wm.addView(box, p)
        bar = box
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refresh()
    }

    private fun remove() {
        ring?.let { wm.removeView(it) }
        bar?.let { wm.removeView(it) }
        ring = null
        bar = null
    }

    override fun onDestroy() {
        remove()
        super.onDestroy()
    }

    private inner class Ring(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val spin = Matrix()

        override fun onDraw(canvas: Canvas) {
            val c = width / 2f
            val line = width * 0.07f
            val t = (SystemClock.uptimeMillis() % 3600) / 10f

            paint.style = Paint.Style.FILL
            paint.shader = RadialGradient(c, c * 0.7f, c * 1.2f,
                intArrayOf(Color.argb(40, 255, 255, 255), (second and 0xFFFFFF) or (90 shl 24),
                    (first and 0xFFFFFF) or (170 shl 24)), null, Shader.TileMode.CLAMP)
            canvas.drawCircle(c, c, c - line, paint)

            spin.setRotate(t, c, c)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = line
            paint.shader = SweepGradient(c, c, intArrayOf(first, second, Color.WHITE, first), null)
                .also { it.setLocalMatrix(spin) }
            canvas.drawCircle(c, c, c - line / 2, paint)

            paint.shader = null
            paint.color = Color.argb(150, 255, 255, 255)
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = line * 0.6f
            canvas.drawArc(RectF(width * 0.18f, width * 0.14f, width * 0.82f, width * 0.78f), 220f, 70f, false, paint)

            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            canvas.drawCircle(c, c, width * 0.035f, paint)
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = width * 0.15f
            canvas.drawText("${if (calibrating) hudSize else size}%", c, width * 0.74f, paint)
            postInvalidateDelayed(33)
        }
    }
}
