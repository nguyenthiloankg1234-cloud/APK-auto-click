package com.example.holdmacro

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
import kotlin.math.abs

class FloatingControlService : Service() {

    companion object {
        const val ACTION_SELECT_POINT = "com.example.holdmacro.SELECT_POINT"
        const val EXTRA_MACRO_ID = "macro_id"
    }

    private lateinit var wm: WindowManager

    private val buttons = mutableMapOf<String, Button>()
    private val lockButtons = mutableMapOf<String, Button>()
    private val markers = mutableMapOf<String, TargetMarkerView>()
    private val handlers = mutableMapOf<String, Handler>()
    private val running = mutableSetOf<String>()

    private var selector: PointSelectorView? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        rebuild()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        if (intent?.action == ACTION_SELECT_POINT) {
            intent.getStringExtra(EXTRA_MACRO_ID)?.let {
                showSelector(it)
            }
        } else {
            rebuild()
        }

        return START_NOT_STICKY
    }

    private fun rebuild() {
        buttons.values.forEach {
            try { wm.removeView(it) } catch (_: Exception) {}
        }

        lockButtons.values.forEach {
            try { wm.removeView(it) } catch (_: Exception) {}
        }

        markers.values.forEach {
            try { wm.removeView(it) } catch (_: Exception) {}
        }

        buttons.clear()
        lockButtons.clear()
        markers.clear()

        MacroStore.load(this).forEach {
            addButton(it)
            addMarker(it)
        }
    }

    private fun addButton(m: MacroConfig) {
        val density = resources.displayMetrics.density

        val b = Button(this).apply {
            text = m.name
            textSize = 12f
            setPadding(8, 2, 8, 2)
        }

        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = m.buttonX
            y = m.buttonY
        }

        // Nút khóa/mở khóa riêng
        val lock = Button(this).apply {
            text = if (m.buttonLocked) "🔒" else "🔓"
            textSize = 13f
            setPadding(0, 0, 0, 0)

            setOnClickListener {
                MacroStore.update(this@FloatingControlService, m.id) {
                    it.copy(buttonLocked = !it.buttonLocked)
                }

                stopMacro(m.id)
                rebuild()
            }
        }

        val lockParams = WindowManager.LayoutParams(
            (48 * density).toInt(),
            (48 * density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = m.buttonX + (95 * density).toInt()
            y = m.buttonY
        }

        var sx = 0f
        var sy = 0f
        var ox = 0
        var oy = 0
        var drag = false

        val slop = (12 * density).toInt()

        b.setOnTouchListener { _, e ->
            when (e.action) {

                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX
                    sy = e.rawY
                    ox = p.x
                    oy = p.y
                    drag = false

                    startMacro(m)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - sx).toInt()
                    val dy = (e.rawY - sy).toInt()

                    if (!m.buttonLocked &&
                        !drag &&
                        (abs(dx) > slop || abs(dy) > slop)
                    ) {
                        drag = true
                        stopMacro(m.id)
                    }

                    if (!m.buttonLocked && drag) {
                        p.x = ox + dx
                        p.y = oy + dy

                        try {
                            wm.updateViewLayout(b, p)

                            lockParams.x = p.x + (95 * density).toInt()
                            lockParams.y = p.y
                            wm.updateViewLayout(lock, lockParams)
                        } catch (_: Exception) {}
                    }

                    true
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    if (drag && !m.buttonLocked) {
                        MacroStore.update(this, m.id) {
                            it.copy(buttonX = p.x, buttonY = p.y)
                        }
                    }

                    stopMacro(m.id)
                    true
                }

                else -> true
            }
        }

        try {
            wm.addView(b, p)
            buttons[m.id] = b

            wm.addView(lock, lockParams)
            lockButtons[m.id] = lock

        } catch (_: Exception) {}
    }

    private fun startMacro(m: MacroConfig) {
        if (!running.add(m.id)) return

        val h = handlers.getOrPut(m.id) {
            Handler(Looper.getMainLooper())
        }

        val task = object : Runnable {
            override fun run() {
                if (!running.contains(m.id)) return

                val svc = TapAccessibilityService.instance

                if (svc == null) {
                    Toast.makeText(
                        this@FloatingControlService,
                        "Trợ năng Hold Macro chưa bật.",
                        Toast.LENGTH_SHORT
                    ).show()

                    stopMacro(m.id)
                    return
                }

                markers[m.id]?.pulse()
                svc.tapAt(m.x, m.y)

                h.postDelayed(
                    this,
                    m.interval.coerceIn(60L, 5000L)
                )
            }
        }

        h.removeCallbacksAndMessages(null)
        h.post(task)
    }

    private fun stopMacro(id: String) {
        running.remove(id)
        handlers[id]?.removeCallbacksAndMessages(null)
    }

    private fun addMarker(m: MacroConfig) {
        val size = (58 * resources.displayMetrics.density).toInt()

        val v = TargetMarkerView(this)

        val p = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = m.x - size / 2
            y = m.y - size / 2
        }

        try {
            wm.addView(v, p)
            markers[m.id] = v
        } catch (_: Exception) {}
    }

    private fun showSelector(id: String) {
        selector?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }

        val v = PointSelectorView(this) { x, y ->
            MacroStore.update(this, id) {
                it.copy(x = x, y = y)
            }

            selector?.let {
                try { wm.removeView(it) } catch (_: Exception) {}
            }

            selector = null
            rebuild()

            Toast.makeText(
                this,
                "Đã lưu X=$x, Y=$y",
                Toast.LENGTH_SHORT
            ).show()
        }

        selector = v

        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        try {
            wm.addView(v, p)
        } catch (_: Exception) {
            selector = null
        }
    }

    override fun onDestroy() {
        running.toList().forEach { stopMacro(it) }

        buttons.values.forEach {
            try { wm.removeView(it) } catch (_: Exception) {}
        }

        lockButtons.values.forEach {
            try { wm.removeView(it) } catch (_: Exception) {}
        }

        markers.values.forEach {
            try { wm.removeView(it) } catch (_: Exception) {}
        }

        selector?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }

        buttons.clear()
        lockButtons.clear()
        markers.clear()
        selector = null

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

private class TargetMarkerView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density
    private var pulse = 1f

    override fun onDraw(c: Canvas) {
        val x = width / 2f
        val y = height / 2f

        paint.color = 0xFF35E66B.toInt()
        paint.strokeWidth = 2.5f * d
        paint.style = Paint.Style.STROKE

        c.drawCircle(x, y, 14f * d, paint)
        c.drawLine(x - 25 * d, y, x + 25 * d, y, paint)
        c.drawLine(x, y - 25 * d, x, y + 25 * d, paint)

        paint.style = Paint.Style.FILL
        c.drawCircle(x, y, 3.5f * d, paint)

        if (pulse < 1f) {
            paint.style = Paint.Style.STROKE
            paint.alpha = ((1 - pulse) * 220).toInt()
            c.drawCircle(x, y, (18 + 13 * pulse) * d, paint)
            paint.alpha = 255
        }
    }

    fun pulse() {
        pulse = 0f
        val start = System.currentTimeMillis()
        val h = Handler(Looper.getMainLooper())

        val r = object : Runnable {
            override fun run() {
                pulse = (
                    (System.currentTimeMillis() - start) / 300f
                ).coerceIn(0f, 1f)

                invalidate()

                if (pulse < 1f) h.postDelayed(this, 16)
            }
        }

        h.post(r)
    }
}

private class PointSelectorView(
    context: Context,
    val confirm: (Int, Int) -> Unit
) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density

    private var px = resources.displayMetrics.widthPixels / 2f
    private var py = resources.displayMetrics.heightPixels / 2f

    private var confirmPressed = false

    private fun isConfirmButton(x: Float, y: Float): Boolean {
        return x >= width / 2f - 78 * d &&
            x <= width / 2f + 78 * d &&
            y >= height - 31 * d &&
            y <= height - 5 * d
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0x66000000)

        paint.color = 0xFF35E66B.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3 * d

        c.drawCircle(px, py, 24 * d, paint)
        c.drawLine(px - 40 * d, py, px + 40 * d, py, paint)
        c.drawLine(px, py - 40 * d, px, py + 40 * d, paint)

        paint.style = Paint.Style.FILL
        paint.color = 0xEE101820.toInt()

        c.drawRect(
            0f,
            height - 68 * d,
            width.toFloat(),
            height.toFloat(),
            paint
        )

        paint.color = -1
        paint.textSize = 15 * d
        paint.textAlign = Paint.Align.CENTER

        c.drawText(
            "Kéo tâm ngắm đến điểm cần chạm",
            width / 2f,
            height - 40 * d,
            paint
        )

        paint.color = 0xFF35E66B.toInt()

        c.drawRoundRect(
            width / 2f - 78 * d,
            height - 31 * d,
            width / 2f + 78 * d,
            height - 5 * d,
            10 * d,
            10 * d,
            paint
        )

        paint.color = 0xFF07130B.toInt()
        paint.textSize = 13 * d

        c.drawText(
            "XÁC NHẬN",
            width / 2f,
            height - 13 * d,
            paint
        )
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {

            MotionEvent.ACTION_DOWN -> {
                confirmPressed = isConfirmButton(e.x, e.y)

                if (!confirmPressed && e.y < height - 68 * d) {
                    px = e.x.coerceIn(0f, width.toFloat())
                    py = e.y.coerceIn(0f, height - 68 * d)
                    invalidate()
                }

                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!confirmPressed && e.y < height - 68 * d) {
                    px = e.x.coerceIn(0f, width.toFloat())
                    py = e.y.coerceIn(0f, height - 68 * d)
                    invalidate()
                }

                return true
            }

            MotionEvent.ACTION_UP -> {
                if (confirmPressed && isConfirmButton(e.x, e.y)) {
                    confirm(px.toInt(), py.toInt())
                }

                confirmPressed = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                confirmPressed = false
                return true
            }
        }

        return true
    }
}
