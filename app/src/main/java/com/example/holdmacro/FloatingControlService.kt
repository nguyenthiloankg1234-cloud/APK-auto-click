package com.example.holdmacro

import android.animation.ValueAnimator
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.Toast

class FloatingControlService : Service() {
    private lateinit var wm: WindowManager
    private var control: Button? = null
    private var marker: TargetMarkerView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var targetX = 540
    private var targetY = 900
    private var interval = 100L

    private val repeat = object : Runnable {
        override fun run() {
            if (!running) return
            val service = TapAccessibilityService.instance
            if (service == null) {
                Toast.makeText(this@FloatingControlService, "Hãy bật quyền Trợ năng cho Hold Macro.", Toast.LENGTH_SHORT).show()
                stopRepeating()
                return
            }
            marker?.pulse()
            service.tapAt(targetX, targetY)
            handler.postDelayed(this, interval)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        targetX = prefs.getInt("x", 540)
        targetY = prefs.getInt("y", 900)
        interval = prefs.getLong("interval", 100L).coerceIn(60L, 5000L)

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (prefs.getBoolean("show_marker", true)) {
            showTargetMarker()
        }

        val button = Button(this).apply {
            text = "GIỮ\nĐỂ CLICK"
            textSize = 12f
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> { startRepeating(); true }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { stopRepeating(); true }
                    else -> true
                }
            }
        }
        control = button
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 20
            y = 250
        }
        wm.addView(button, params)
    }

    private fun showTargetMarker() {
        val markerSize = (64 * resources.displayMetrics.density).toInt()
        val view = TargetMarkerView(this)
        marker = view
        val params = WindowManager.LayoutParams(
            markerSize,
            markerSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = targetX - markerSize / 2
            y = targetY - markerSize / 2
        }
        try {
            wm.addView(view, params)
        } catch (_: Exception) {
            marker = null
        }
    }

    private fun startRepeating() {
        if (running) return
        running = true
        repeat.run()
    }

    private fun stopRepeating() {
        running = false
        handler.removeCallbacks(repeat)
    }

    override fun onDestroy() {
        stopRepeating()
        control?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        marker?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        control = null
        marker = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

private class TargetMarkerView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var pulseProgress = 1f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f

        paint.color = 0xFF35E66B.toInt()
        paint.strokeWidth = 2.5f * density
        paint.style = Paint.Style.STROKE
        canvas.drawCircle(cx, cy, 15f * density, paint)
        canvas.drawLine(cx - 27f * density, cy, cx + 27f * density, cy, paint)
        canvas.drawLine(cx, cy - 27f * density, cx, cy + 27f * density, paint)

        paint.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, 4f * density, paint)

        if (pulseProgress < 1f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f * density
            paint.alpha = ((1f - pulseProgress) * 220).toInt()
            canvas.drawCircle(cx, cy, (19f + pulseProgress * 15f) * density, paint)
            paint.alpha = 255
        }
    }

    fun pulse() {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 350
            addUpdateListener {
                pulseProgress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }
}
