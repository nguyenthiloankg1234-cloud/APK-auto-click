package com.example.holdmacro

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private lateinit var list: LinearLayout
    override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); buildUi() }
    override fun onResume() { super.onResume(); if(::list.isInitialized) refresh() }

    private fun buildUi() {
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(28,30,28,24) }
        root.addView(TextView(this).apply { text="HOLD MACRO"; textSize=26f; gravity=Gravity.CENTER })
        root.addView(TextView(this).apply { text="Giữ nút nổi để chạm liên tục, thả tay để dừng. Kéo nút nổi để đổi vị trí."; textSize=15f; setPadding(0,14,0,12) })
        root.addView(Button(this).apply { text="1. Bật quyền Trợ năng"; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } })
        root.addView(Button(this).apply { text="2. Cấp quyền hiển thị trên ứng dụng khác"; setOnClickListener {
            if(!Settings.canDrawOverlays(this@MainActivity)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))
            else Toast.makeText(this@MainActivity,"Đã có quyền hiển thị",Toast.LENGTH_SHORT).show()
        } })
        root.addView(Button(this).apply { text="+ Thêm nút macro"; setOnClickListener { addMacro() } })
        list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }; root.addView(list)
        root.addView(Button(this).apply { text="Lưu và bật / cập nhật nút nổi"; setOnClickListener { startFloating() } })
        root.addView(Button(this).apply { text="Tắt tất cả nút nổi"; setOnClickListener { stopService(Intent(this@MainActivity,FloatingControlService::class.java)) } })
        setContentView(ScrollView(this).apply { addView(root) }); refresh()
    }

    private fun refresh() {
        list.removeAllViews()
        MacroStore.load(this).forEach { m ->
            val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(0,10,0,10) }
            card.addView(TextView(this).apply { text="${m.name} • X=${m.x}, Y=${m.y} • ${m.interval} ms"; textSize=15f })
            val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
            row.addView(Button(this).apply { text="Chọn điểm"; setOnClickListener {
                if(!Settings.canDrawOverlays(this@MainActivity)) Toast.makeText(this@MainActivity,"Hãy cấp quyền hiển thị trước.",Toast.LENGTH_LONG).show()
                else { startFloating(); startService(Intent(this@MainActivity,FloatingControlService::class.java).setAction(FloatingControlService.ACTION_SELECT_POINT).putExtra(FloatingControlService.EXTRA_MACRO_ID,m.id)) }
            } },LinearLayout.LayoutParams(0,-2,1f))
            row.addView(Button(this).apply { text="Sửa"; setOnClickListener { edit(m) } },LinearLayout.LayoutParams(0,-2,1f))
            row.addView(Button(this).apply { text="Xóa"; setOnClickListener {
                val a=MacroStore.load(this@MainActivity); a.removeAll { it.id==m.id }; MacroStore.save(this@MainActivity,a); refresh()
            } },LinearLayout.LayoutParams(0,-2,1f))
            card.addView(row); list.addView(card)
        }
    }

    private fun addMacro() {
        val a=MacroStore.load(this); val id=((a.mapNotNull { it.id.toIntOrNull() }.maxOrNull() ?: 0)+1).toString()
        a.add(MacroConfig(id,"Nút $id",540,900,100L,20,250+a.size*95)); MacroStore.save(this,a); refresh()
    }
    private fun edit(m:MacroConfig) {
        val name=EditText(this).apply { setText(m.name); hint="Tên nút" }
        val ms=EditText(this).apply { inputType=2; setText(m.interval.toString()); hint="Khoảng cách nhấn (ms)" }
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(24,8,24,0); addView(name); addView(ms) }
        android.app.AlertDialog.Builder(this).setTitle("Sửa ${m.name}").setView(box)
            .setPositiveButton("Lưu") { _,_ ->
                val a=MacroStore.load(this).map { if(it.id==m.id) it.copy(name=name.text.toString().ifBlank { m.name },interval=(ms.text.toString().toLongOrNull()?:m.interval).coerceIn(60L,5000L)) else it }
                MacroStore.save(this,a); refresh()
            }.setNegativeButton("Hủy",null).show()
    }
    private fun startFloating() {
        if(!Settings.canDrawOverlays(this)) { Toast.makeText(this,"Hãy cấp quyền hiển thị trước.",Toast.LENGTH_LONG).show(); return }
        startService(Intent(this,FloatingControlService::class.java))
    }
}
