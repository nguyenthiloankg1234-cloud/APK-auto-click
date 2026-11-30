package com.example.holdmacro

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 40, 36, 24)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        pad.addView(TextView(this).apply {
            text = "HOLD MACRO"
            textSize = 26f
        })
        pad.addView(TextView(this).apply {
            text = "Giữ nút nổi để tự động chạm liên tục. Thả tay để dừng.\n\nNhập tọa độ X/Y của điểm cần chạm (pixel tính từ góc trên trái)."
            textSize = 16f
            setPadding(0, 24, 0, 16)
        })
        val xInput = EditText(this).apply { hint = "Tọa độ X (ví dụ 540)"; inputType = 2; setText("540") }
        val yInput = EditText(this).apply { hint = "Tọa độ Y (ví dụ 900)"; inputType = 2; setText("900") }
        val intervalInput = EditText(this).apply { hint = "Khoảng cách giữa lần chạm (ms)"; inputType = 2; setText("100") }
        pad.addView(xInput); pad.addView(yInput); pad.addView(intervalInput)
        val accessibility = Button(this).apply {
            text = "1. Bật quyền Trợ năng"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        val overlay = Button(this).apply {
            text = "2. Cấp quyền hiển thị trên ứng dụng khác"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else Toast.makeText(this@MainActivity, "Đã có quyền hiển thị", Toast.LENGTH_SHORT).show()
            }
        }
        val start = Button(this).apply {
            text = "3. Lưu và bật nút macro"
            setOnClickListener {
                val x = xInput.text.toString().toIntOrNull() ?: 540
                val y = yInput.text.toString().toIntOrNull() ?: 900
                val ms = (intervalInput.text.toString().toLongOrNull() ?: 100L).coerceIn(60L, 5000L)
                getSharedPreferences("settings", MODE_PRIVATE).edit()
                    .putInt("x", x).putInt("y", y).putLong("interval", ms).apply()
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Hãy cấp quyền hiển thị trước.", Toast.LENGTH_LONG).show()
                } else {
                    startService(Intent(this@MainActivity, FloatingControlService::class.java))
                    Toast.makeText(this@MainActivity, "Nút nổi đã bật. Mở game rồi giữ nút để chạy.", Toast.LENGTH_LONG).show()
                }
            }
        }
        val stop = Button(this).apply {
            text = "Tắt nút macro"
            setOnClickListener { stopService(Intent(this@MainActivity, FloatingControlService::class.java)) }
        }
        pad.addView(accessibility); pad.addView(overlay); pad.addView(start); pad.addView(stop)
        setContentView(ScrollView(this).apply { addView(pad) })
    }
}
