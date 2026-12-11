package com.timegrain.data

import android.content.Context

data class TimerSnapshot(
    val startMillis: Long,
    val categoryId: Long,
    val mode: Int,
    val pomoMinutes: Int,
    val breakMinutes: Int,
    val paused: Boolean = false,
    /** 本次暂停开始的时间，0 表示没暂停 */
    val pausedAt: Long = 0L,
    /** 之前累计的暂停总时长 */
    val pauseAccum: Long = 0L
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
    private const val KEY_PAUSED_AT = "paused_at"
    private const val KEY_PAUSE_ACCUM = "pause_accum"

    private fun p(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun start(c: Context, categoryId: Long, mode: Int, pomoMinutes: Int, breakMinutes: Int) {
        p(c).edit()
            .putLong(KEY_START, System.currentTimeMillis())
            .putLong(KEY_CAT, categoryId)
            .putInt(KEY_MODE, mode)
            .putInt(KEY_POMO, pomoMinutes)
            .putInt(KEY_BREAK, breakMinutes)
            .putLong(KEY_PAUSED_AT, 0L)
            .putLong(KEY_PAUSE_ACCUM, 0L)
            .apply()
    }

    fun stop(c: Context) {
        p(c).edit().clear().apply()
    }

    fun pause(c: Context) {
        val prefs = p(c)
        if (prefs.getLong(KEY_PAUSED_AT, 0L) > 0L) return
        prefs.edit().putLong(KEY_PAUSED_AT, System.currentTimeMillis()).apply()
    }

    fun resume(c: Context) {
        val prefs = p(c)
        val pausedAt = prefs.getLong(KEY_PAUSED_AT, 0L)
        if (pausedAt <= 0L) return
        val add = (System.currentTimeMillis() - pausedAt).coerceAtLeast(0L)
        prefs.edit()
            .putLong(KEY_PAUSE_ACCUM, prefs.getLong(KEY_PAUSE_ACCUM, 0L) + add)
            .putLong(KEY_PAUSED_AT, 0L)
            .apply()
    }

    fun snapshot(c: Context): TimerSnapshot? {
        val prefs = p(c)
        val start = prefs.getLong(KEY_START, 0L)
        if (start <= 0L) return null
        val pausedAt = prefs.getLong(KEY_PAUSED_AT, 0L)
        return TimerSnapshot(
            startMillis = start,
            categoryId = prefs.getLong(KEY_CAT, 0L),
            mode = prefs.getInt(KEY_MODE, TimerMode.NORMAL),
            pomoMinutes = prefs.getInt(KEY_POMO, 25),
            breakMinutes = prefs.getInt(KEY_BREAK, 5),
            paused = pausedAt > 0L,
            pausedAt = pausedAt,
            pauseAccum = prefs.getLong(KEY_PAUSE_ACCUM, 0L)
        )
    }
}
