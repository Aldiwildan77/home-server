package dev.homeserver.tvpower

import android.content.Context
import android.content.SharedPreferences

private fun SharedPreferences.edit(change: SharedPreferences.Editor.() -> Unit) = edit().apply(change).apply()

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val url get() = prefs.getString("url", "")!!
    val device get() = prefs.getString("device", "tv")!!
    val ca get() = prefs.getString("ca", "")!!

    var sentUntil: Long
        get() = prefs.getLong("sentUntil", 0)
        set(value) = prefs.edit { putLong("sentUntil", value) }

    var lastError: String?
        get() = prefs.getString("lastError", null)
        set(value) = prefs.edit { putString("lastError", value) }

    fun configure(url: String, device: String, ca: String) = prefs.edit {
        putString("url", url.trimEnd('/'))
        putString("device", device)
        putString("ca", ca)
    }
}
