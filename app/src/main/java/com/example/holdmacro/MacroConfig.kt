package com.example.holdmacro

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class MacroConfig(
    val id: String,
    val name: String,
    val x: Int,
    val y: Int,
    val interval: Long,
    val buttonX: Int = 20,
    val buttonY: Int = 250,
    val buttonLocked: Boolean = false
)

object MacroStore {
    private const val PREFS = "settings"
    private const val KEY = "macro_list"

    fun load(context: Context): MutableList<MacroConfig> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null)

        if (raw.isNullOrBlank()) {
            return mutableListOf(
                MacroConfig(
                    "1",
                    "Nút 1",
                    prefs.getInt("x", 540),
                    prefs.getInt("y", 900),
                    prefs.getLong("interval", 100L).coerceIn(60L, 5000L)
                )
            )
        }

        return try {
            val a = JSONArray(raw)

            MutableList(a.length()) { i ->
                val o = a.getJSONObject(i)

                MacroConfig(
                    id = o.optString("id", "$i"),
                    name = o.optString("name", "Nút ${i + 1}"),
                    x = o.optInt("x", 540),
                    y = o.optInt("y", 900),
                    interval = o.optLong("interval", 100L)
                        .coerceIn(60L, 5000L),
                    buttonX = o.optInt("buttonX", 20),
                    buttonY = o.optInt("buttonY", 250 + i * 90),
                    buttonLocked = o.optBoolean("buttonLocked", false)
                )
            }
        } catch (_: Exception) {
            mutableListOf(
                MacroConfig("1", "Nút 1", 540, 900, 100L)
            )
        }
    }

    fun save(context: Context, items: List<MacroConfig>) {
        val a = JSONArray()

        items.forEach { m ->
            a.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("x", m.x)
                    put("y", m.y)
                    put("interval", m.interval)
                    put("buttonX", m.buttonX)
                    put("buttonY", m.buttonY)
                    put("buttonLocked", m.buttonLocked)
                }
            )
        }

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, a.toString())
            .apply()
    }

    fun update(
        context: Context,
        id: String,
        change: (MacroConfig) -> MacroConfig
    ) {
        val list = load(context)
        val i = list.indexOfFirst { it.id == id }

        if (i >= 0) {
            list[i] = change(list[i])
            save(context, list)
        }
    }
}
