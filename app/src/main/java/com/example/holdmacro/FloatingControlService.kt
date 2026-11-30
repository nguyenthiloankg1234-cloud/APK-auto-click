package com.example.holdmacro

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.Toast

class FloatingControlService : Service() {
    private lateinit var wm: WindowManager
    private var control: Button? = null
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
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 20; y = 250 }
        wm.addView(button, params)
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
        control = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
