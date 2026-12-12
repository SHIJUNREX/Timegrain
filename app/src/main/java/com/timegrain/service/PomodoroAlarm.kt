package com.timegrain.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * 番茄到点闹钟。
 *
 * 为什么需要它：前台服务被系统杀掉以后，服务里那个 15 秒循环就停了，
 * 番茄到点不会有任何提醒。用 AlarmManager 精确闹钟兜底，进程死了也能响。
 *
 * 权限：Android 12+ 需要 SCHEDULE_EXACT_ALARM，用户可以拒绝。
 * 没有权限时降级成 setAndAllowWhileIdle（可能晚几分钟，但能响）。
 */
object PomodoroAlarm {

    const val ACTION_POMODORO_DONE = "com.timegrain.action.POMODORO_DONE"
    private const val EXTRA_BREAK = "breakMinutes"
    private const val REQUEST_CODE = 4001

    /** 精确闹钟权限是否可用；API 31 以下不需要 */
    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return am.canScheduleExactAlarms()
    }

    /** 设一个到点闹钟；权限不够会降级，失败也不影响计时本身 */
    fun schedule(context: Context, triggerAt: Long, breakMinutes: Int) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(context, breakMinutes)
        try {
            if (canScheduleExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: SecurityException) {
            // 没权限就退到不精确的，别影响计时
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi) }
        } catch (_: Throwable) {
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        runCatching { am.cancel(pendingIntent(context, 0)) }
    }

    private fun pendingIntent(context: Context, breakMinutes: Int): PendingIntent {
        val intent = Intent(context, PomodoroAlarmReceiver::class.java).apply {
            action = ACTION_POMODORO_DONE
            putExtra(EXTRA_BREAK, breakMinutes)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun breakMinutesFrom(intent: Intent, fallback: Int): Int =
        intent.getIntExtra(EXTRA_BREAK, fallback)
}
