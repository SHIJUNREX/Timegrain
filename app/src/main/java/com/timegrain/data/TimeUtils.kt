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

    /** 所在周的周一 00:00，周一为一周起点；base 可传固定时间方便测试 */
    fun startOfWeek(base: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = base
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

    /** 23:00 这种钟点 */
    fun formatTimeOfDay(millis: Long): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(millis)

    fun dateKey(millis: Long): String =
        SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(millis)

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
    private const val KEY_AWARDED_IDS = "awarded_achievement_ids"
    private const val KEY_AWARD_INIT = "award_baseline_done"
    private const val KEY_PENDING_AWARD = "pending_achievement_ids"
    private const val KEY_NOTIFY_ASKED = "notify_permission_asked"
    private const val KEY_END_CAPTURE = "end_capture_enabled"
    private const val KEY_ENERGY_SUMMARY = "energy_summary_enabled"

    /** 计时结束后是否弹补记卡（状态 + 备注），默认开 */
    fun endCaptureEnabled(context: Context): Boolean =
        p(context).getBoolean(KEY_END_CAPTURE, true)

    fun setEndCaptureEnabled(context: Context, v: Boolean) {
        p(context).edit().putBoolean(KEY_END_CAPTURE, v).apply()
    }

    /** 统计页的状态总结句是否显示，默认开 */
    fun energySummaryEnabled(context: Context): Boolean =
        p(context).getBoolean(KEY_ENERGY_SUMMARY, true)

    fun setEnergySummaryEnabled(context: Context, v: Boolean) {
        p(context).edit().putBoolean(KEY_ENERGY_SUMMARY, v).apply()
    }
    private const val KEY_SLEEP_START = "sleep_started_at"
    private const val KEY_SLEEP_GOAL = "sleep_goal_minutes"
    private const val KEY_SLEEP_QUALITY_PROMPT = "sleep_quality_prompt"
    private const val KEY_SLEEP_GOAL_TIP = "sleep_goal_tip_seen"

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

    /** 已经提示过解锁的成就 id */
    fun awardedIds(context: Context): Set<String> =
        p(context).getStringSet(KEY_AWARDED_IDS, emptySet())?.toSet() ?: emptySet()

    fun setAwardedIds(context: Context, ids: Set<String>) {
        p(context).edit().putStringSet(KEY_AWARDED_IDS, ids.toSet()).apply()
    }

    /** 是否已建立成就基线（升级后第一次静默记账） */
    fun achievementInitialized(context: Context): Boolean =
        p(context).getBoolean(KEY_AWARD_INIT, false)

    fun setAchievementInitialized(context: Context, v: Boolean) {
        p(context).edit().putBoolean(KEY_AWARD_INIT, v).apply()
    }

    /** 后台结算产生、等 App 回来再弹的成就 id */
    fun pendingAwardIds(context: Context): Set<String> =
        p(context).getStringSet(KEY_PENDING_AWARD, emptySet())?.toSet() ?: emptySet()

    fun addPendingAwardIds(context: Context, ids: Collection<String>) {
        val merged = pendingAwardIds(context) + ids
        p(context).edit().putStringSet(KEY_PENDING_AWARD, merged).apply()
    }

    fun clearPendingAwardIds(context: Context) {
        p(context).edit().remove(KEY_PENDING_AWARD).apply()
    }

    /** 通知权限是否已经问过一次（Android 13+ 只问一次，别反复骚扰） */
    fun notifyPermissionAsked(context: Context): Boolean =
        p(context).getBoolean(KEY_NOTIFY_ASKED, false)

    fun setNotifyPermissionAsked(context: Context, v: Boolean) {
        p(context).edit().putBoolean(KEY_NOTIFY_ASKED, v).apply()
    }

    /** 正在睡觉的入睡时间，0 表示没在睡 */
    fun sleepStartedAt(context: Context): Long = p(context).getLong(KEY_SLEEP_START, 0L)

    fun setSleepStartedAt(context: Context, v: Long) {
        p(context).edit().putLong(KEY_SLEEP_START, v).apply()
    }

    /** 每晚睡眠目标（分钟），默认 7.5 小时；限制在 4–12 小时 */
    fun sleepGoalMinutes(context: Context): Int = p(context).getInt(KEY_SLEEP_GOAL, 450)
    fun setSleepGoalMinutes(context: Context, v: Int) {
        p(context).edit().putInt(KEY_SLEEP_GOAL, v.coerceIn(240, 720)).apply()
    }

    /** 起床记完后是否自动问睡眠质量，默认开 */
    fun sleepQualityPromptEnabled(context: Context): Boolean =
        p(context).getBoolean(KEY_SLEEP_QUALITY_PROMPT, true)
    fun setSleepQualityPromptEnabled(context: Context, v: Boolean) {
        p(context).edit().putBoolean(KEY_SLEEP_QUALITY_PROMPT, v).apply()
    }

    /** 睡眠目标入口的首次引导提示是否已经看过（看过就不再显示） */
    fun sleepGoalTipSeen(context: Context): Boolean = p(context).getBoolean(KEY_SLEEP_GOAL_TIP, false)
    fun setSleepGoalTipSeen(context: Context, v: Boolean) {
        p(context).edit().putBoolean(KEY_SLEEP_GOAL_TIP, v).apply()
    }
}
