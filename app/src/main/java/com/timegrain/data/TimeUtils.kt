package com.timegrain.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object TimeUtils {
    fun startOfDay(offsetDays: Int = 0): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -offsetDays)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfWeek(): Long {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfMonth(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfYear(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_YEAR, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** 00:00:00 或 12:34 */
    fun formatClock(millis: Long): String {
        val totalSec = millis / 1000L
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    /** 3 小时 12 分 / 42 分钟 / 30 秒 */
    fun formatDuration(millis: Long): String {
        val totalSec = millis / 1000L
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        return when {
            h > 0 -> "$h 小时 ${m} 分"
            m > 0 -> "$m 分钟"
            else -> "$totalSec 秒"
        }
    }

    fun dayLabel(millis: Long): String =
        SimpleDateFormat("M月d日", Locale.getDefault()).format(millis)

    fun dateKey(millis: Long): String =
        SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(millis)

    fun daysInYear(): Int {
        val cal = Calendar.getInstance()
        return cal.getActualMaximum(Calendar.DAY_OF_YEAR)
    }

    /** yyyy 年 d 日对应的日期（用于热力图） */
    fun dayOfYearToMillis(dayOfYear: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_YEAR, dayOfYear)
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun todayOfYear(): Int = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
}

/** 应用设置（轻量键值） */
object Prefs {
    private const val FILE = "timegrain_settings"
    private const val KEY_DEFAULT_MODE = "default_mode"
    private const val KEY_POMO_MINUTES = "pomo_minutes"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_BREAK_MINUTES = "break_minutes"
    private const val KEY_DAILY_GOAL = "daily_goal"
    private const val KEY_PAUSE_TIMEOUT = "pause_timeout"
    private const val KEY_ANNUAL_GOAL = "annual_goal"
    private const val KEY_ANNUAL_ENABLED = "annual_goal_enabled"
    private const val KEY_LAST_WEEKLY = "last_weekly_report"

    const val THEME_SYSTEM = 0
    const val THEME_DARK = 1
    const val THEME_LIGHT = 2

    private fun p(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun defaultMode(context: Context): Int = p(context).getInt(KEY_DEFAULT_MODE, TimerMode.NORMAL)
    fun setDefaultMode(context: Context, v: Int) {
        p(context).edit().putInt(KEY_DEFAULT_MODE, v).apply()
    }

    fun pomoMinutes(context: Context): Int = p(context).getInt(KEY_POMO_MINUTES, 25)
    fun setPomoMinutes(context: Context, v: Int) {
        p(context).edit().putInt(KEY_POMO_MINUTES, v).apply()
    }

    fun breakMinutes(context: Context): Int = p(context).getInt(KEY_BREAK_MINUTES, 5)
    fun setBreakMinutes(context: Context, v: Int) {
        p(context).edit().putInt(KEY_BREAK_MINUTES, v).apply()
    }

    fun themeMode(context: Context): Int = p(context).getInt(KEY_THEME, THEME_SYSTEM)
    fun setThemeMode(context: Context, v: Int) {
        p(context).edit().putInt(KEY_THEME, v).apply()
    }

    /** 每日目标（分钟），默认 120 分钟 */
    fun dailyGoal(context: Context): Int = p(context).getInt(KEY_DAILY_GOAL, 120)
    fun setDailyGoal(context: Context, v: Int) {
        p(context).edit().putInt(KEY_DAILY_GOAL, v).apply()
    }

    /** 上次弹出周报的周标识，如 2026-W50 */
    fun lastWeeklyReport(context: Context): String = p(context).getString(KEY_LAST_WEEKLY, "").orEmpty()
    fun setLastWeeklyReport(context: Context, v: String) {
        p(context).edit().putString(KEY_LAST_WEEKLY, v).apply()
    }

    /** 是否启用年度目标环，默认关 */
    fun annualGoalEnabled(context: Context): Boolean = p(context).getBoolean(KEY_ANNUAL_ENABLED, false)
    fun setAnnualGoalEnabled(context: Context, v: Boolean) {
        p(context).edit().putBoolean(KEY_ANNUAL_ENABLED, v).apply()
    }

    /** 年度目标（小时），默认 500 */
    fun annualGoal(context: Context): Int = p(context).getInt(KEY_ANNUAL_GOAL, 500)
    fun setAnnualGoal(context: Context, v: Int) {
        p(context).edit().putInt(KEY_ANNUAL_GOAL, v).apply()
    }

    /** 暂停超过多少分钟自动结束，0 表示不自动结束 */
    fun pauseTimeout(context: Context): Int = p(context).getInt(KEY_PAUSE_TIMEOUT, 10)
    fun setPauseTimeout(context: Context, v: Int) {
        p(context).edit().putInt(KEY_PAUSE_TIMEOUT, v).apply()
    }
}
