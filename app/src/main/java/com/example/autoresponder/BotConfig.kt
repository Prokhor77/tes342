package com.example.autoresponder

import android.content.Context

data class RelPoint(val fx: Float, val fy: Float) {
    fun x(width: Int) = (fx * width).toInt()
    fun y(height: Int) = (fy * height).toInt()
}

enum class PointKind(val prefix: String) { CHAT("chat"), REOPEN("reopen") }

interface BotConfig {
    val keywords: List<String>
    val flipCommand: String
    val chatPoint: RelPoint?
    val reopenPoint: RelPoint?
}

class PrefsBotConfig(context: Context) : BotConfig {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override var keywords: List<String>
        get() = prefs.getString(KEY_KEYWORDS, Defaults.KEYWORDS).orEmpty()
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }
        set(value) = prefs.edit().putString(KEY_KEYWORDS, value.joinToString(",")).apply()

    override val flipCommand: String
        get() = prefs.getString(KEY_FLIP, Defaults.FLIP_COMMAND) ?: Defaults.FLIP_COMMAND

    override val chatPoint get() = readPoint(PointKind.CHAT)
    override val reopenPoint get() = readPoint(PointKind.REOPEN)

    fun savePoint(kind: PointKind, point: RelPoint) {
        prefs.edit()
            .putFloat("${kind.prefix}_x", point.fx)
            .putFloat("${kind.prefix}_y", point.fy)
            .apply()
    }

    fun clearPoints() {
        val editor = prefs.edit()
        PointKind.values().forEach { editor.remove("${it.prefix}_x").remove("${it.prefix}_y") }
        editor.apply()
    }

    private fun readPoint(kind: PointKind): RelPoint? {
        val xKey = "${kind.prefix}_x"
        val yKey = "${kind.prefix}_y"
        if (!prefs.contains(xKey) || !prefs.contains(yKey)) return null
        return RelPoint(prefs.getFloat(xKey, 0f), prefs.getFloat(yKey, 0f))
    }

    private companion object {
        const val PREFS_NAME = "autoresponder"
        const val KEY_KEYWORDS = "keywords"
        const val KEY_FLIP = "flip_command"
    }
}
