package com.timegrain.data

import android.content.Context

data class TimerSnapshot(
    val startMillis: Long,
    val categoryId: Long,
    val mode: Int,
    val pomoMinutes: Int,
    val breakMinutes: Int
)

/**
 * 计时状态只在 SharedPreferences 里存「开始时间 + 分类 + 模式」，
 * 不靠服务记时间。App 或服务被杀，读出来照样能算。
 */
object TimerState {
    private const val FILE = "timer_state"
    private const val KEY_START = "start"
    private const val KEY_CAT = "category"
    private const val KEY_MODE = "mode"
    private const val KEY_POMO = "pomo"
    private const val KEY_BREAK = "break"

    private fun p(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun start(c: Context, categoryId: Long, mode: Int, pomoMinutes: Int, breakMinutes: Int) {
        p(c).edit()
            .putLong(KEY_START, System.currentTimeMillis())
            .putLong(KEY_CAT, categoryId)
            .putInt(KEY_MODE, mode)
            .putInt(KEY_POMO, pomoMinutes)
            .putInt(KEY_BREAK, breakMinutes)
            .apply()
    }

    fun stop(c: Context) {
        p(c).edit().clear().apply()
    }

    fun snapshot(c: Context): TimerSnapshot? {
        val prefs = p(c)
        val start = prefs.getLong(KEY_START, 0L)
        if (start <= 0L) return null
        return TimerSnapshot(
            startMillis = start,
            categoryId = prefs.getLong(KEY_CAT, 0L),
            mode = prefs.getInt(KEY_MODE, TimerMode.NORMAL),
            pomoMinutes = prefs.getInt(KEY_POMO, 25),
            breakMinutes = prefs.getInt(KEY_BREAK, 5)
        )
    }
}
