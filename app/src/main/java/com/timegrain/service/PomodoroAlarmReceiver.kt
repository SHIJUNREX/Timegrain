package com.timegrain.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.timegrain.MainActivity
import com.timegrain.data.Prefs
import com.timegrain.data.TimerMode
import com.timegrain.data.TimerState

/**
 * 番茄到点闹钟的接收器。
 *
 * 只负责「到点提醒」这件事，不负责结算：
 * 结算交给前台服务（活着时）或下次打开 App 自动补算，避免两边重复记账。
 */
class PomodoroAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val snap = TimerState.snapshot(context) ?: return
        if (snap.mode != TimerMode.POMODORO) return
        val target = snap.startMillis + snap.pomoMinutes * 60_000L + snap.pauseAccum
        // 已经提前结束、或者时间被改过，就不提醒
        if (System.currentTimeMillis() < target - 10_000L) return

        val breakMinutes = PomodoroAlarm.breakMinutesFrom(intent, Prefs.breakMinutes(context))
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        // 服务可能已经被系统杀了，通知渠道要自己保证存在
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                nm.createNotificationChannel(
                    NotificationChannel("pomo", "番茄提醒", NotificationManager.IMPORTANCE_HIGH)
                )
            }
        }

        val pi = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, "pomo")
            .setContentTitle("这一轮完成了")
            .setContentText("已经记下来了，休息 $breakMinutes 分钟")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        runCatching { nm.notify(2002, notification) }
    }
}
