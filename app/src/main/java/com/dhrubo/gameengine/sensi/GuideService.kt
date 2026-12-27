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
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/** A ring showing where to place the fire button. It only draws; it never touches the game. */
class GuideService : Service() {
    private lateinit var wm: WindowManager
    private var ring: Ring? = null
    private var bar: LinearLayout? = null
    private lateinit var ringParams: WindowManager.LayoutParams
    private var moving = false
    private var rightMm = 27f
    private var bottomMm = 22f
    private var size = 50
    private var style = 0
    private var color = Color.rgb(10, 132, 255)

    override fun onBind(intent: Intent?): android.os.IBinder? = null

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
        rightMm = intent.getFloatExtra("right", 27f)
        bottomMm = intent.getFloatExtra("bottom", 22f)
        size = intent.getIntExtra("size", 50)
        style = intent.getIntExtra("style", 0)
        color = intent.getIntExtra("color", color)
        remove()
        moving = false
        show()
        return START_NOT_STICKY
    }

    private fun px(mm: Float) = mm / 25.4f * SensiEngine.dpi(SensiEngine.metrics(this))
    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()
    private fun diameter() = px(7f + size * 0.12f).roundToInt()

    private fun params(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.LEFT
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }

    private fun ringFlags() = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
        if (moving) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

    private fun place() {
        val m = SensiEngine.metrics(this)
        val d = diameter()
        ringParams.width = d
        ringParams.height = d
        ringParams.x = (m.widthPixels - px(rightMm) - d / 2f).roundToInt()
        ringParams.y = (m.heightPixels - px(bottomMm) - d / 2f).roundToInt()
    }

    private fun show() {
        val view = Ring(this)
        ringParams = params(diameter(), diameter(), ringFlags())
        // Android 12+ only passes touches through overlays that are at most 80% opaque.
        ringParams.alpha = 0.8f
        place()
        var startX = 0f
        var startY = 0f
        view.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_MOVE) {
                val mm = 25.4f / SensiEngine.dpi(SensiEngine.metrics(this))
                rightMm -= (e.rawX - startX) * mm
                bottomMm -= (e.rawY - startY) * mm
                place()
                wm.updateViewLayout(view, ringParams)
            }
            startX = e.rawX
            startY = e.rawY
            true
        }
        wm.addView(view, ringParams)
        ring = view
        showBar()
    }

    private fun showBar() {
        val row = LinearLayout(this)
        row.background = GradientDrawable().apply {
            setColor(Color.argb(215, 30, 32, 40))
            cornerRadius = dp(30).toFloat()
            setStroke(dp(1), Color.argb(90, 255, 255, 255))
        }
        row.setPadding(dp(6), dp(2), dp(6), dp(2))
        fun button(label: String, action: (TextView) -> Unit) = row.addView(TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(dp(12), dp(9), dp(12), dp(9))
            setOnClickListener { action(this) }
        })
        fun refresh() {
            ringParams.flags = ringFlags()
            place()
            ring?.let { wm.updateViewLayout(it, ringParams); it.invalidate() }
        }
        button("Move") {
            moving = !moving
            it.text = if (moving) "Lock" else "Move"
            refresh()
        }
        button("−") { size = (size - 2).coerceAtLeast(20); refresh() }
        button("+") { size = (size + 2).coerceAtMost(100); refresh() }
        button("Hide") {
            ring?.let { r -> r.visibility = if (r.visibility == View.VISIBLE) View.INVISIBLE else View.VISIBLE }
            it.text = if (ring?.visibility == View.VISIBLE) "Hide" else "Show"
        }
        button("Close") { stopSelf() }
        val p = params(-2, -2, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        p.y = dp(8)
        wm.addView(row, p)
        bar = row
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ring?.let { place(); wm.updateViewLayout(it, ringParams) }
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

        override fun onDraw(canvas: Canvas) {
            val c = width / 2f
            val line = width * 0.05f
            paint.color = color
            if (style == 2) {
                paint.style = Paint.Style.FILL
                paint.alpha = 110
                canvas.drawCircle(c, c, c - line, paint)
                paint.alpha = 255
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = line
            canvas.drawCircle(c, c, c - line, paint)
            if (style == 1) {
                canvas.drawLine(c, width * 0.2f, c, width * 0.8f, paint)
                canvas.drawLine(width * 0.2f, c, width * 0.8f, c, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = width * 0.18f
            canvas.drawText("$size%", c, width * if (style == 1) 0.34f else 0.56f, paint)
        }
    }
}
