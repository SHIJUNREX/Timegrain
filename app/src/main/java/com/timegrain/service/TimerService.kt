package com.timegrain.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.timegrain.MainActivity
import com.timegrain.R
import com.timegrain.data.TimeUtils
import com.timegrain.data.TimerMode
import com.timegrain.data.TimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null
    private var pomoNotified = false

    companion object {
        private const val CHANNEL_TIMER = "timer"
        private const val CHANNEL_POMO = "pomo"
        private const val ID_TIMER = 2001
        private const val ID_POMO = 2002

        fun start(context: Context) {
            try {
                val intent = Intent(context, TimerService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Throwable) {
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TimerService::class.java))
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val snap = TimerState.snapshot(this)
        if (snap == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(ID_TIMER, buildTimerNotification(snap.categoryId, 0L))
        pomoNotified = false
        if (loop?.isActive != true) {
            loop = scope.launch {
                while (isActive) {
                    val s = TimerState.snapshot(this@TimerService) ?: break
                    val elapsed = (System.currentTimeMillis() - s.startMillis).coerceAtLeast(0L)
                    if (s.mode == TimerMode.POMODORO && !pomoNotified) {
                        val target = s.pomoMinutes * 60_000L
                        if (elapsed >= target) {
                            pomoNotified = true
                            notifyBreak(s.breakMinutes)
                        }
                    }
                    updateTimerNotification(s.categoryId, elapsed)
                    delay(15_000L)
                }
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        loop?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_TIMER, "计时中", NotificationManager.IMPORTANCE_LOW)
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_POMO, "番茄提醒", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    private fun contentIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildTimerNotification(categoryId: Long, elapsed: Long): Notification {
        return NotificationCompat.Builder(this, CHANNEL_TIMER)
            .setContentTitle("计时中")
            .setContentText(TimeUtils.formatClock(elapsed))
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentIntent(contentIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
    }

    private fun updateTimerNotification(categoryId: Long, elapsed: Long) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(ID_TIMER, buildTimerNotification(categoryId, elapsed))
    }

    private fun notifyBreak(breakMinutes: Int) {
        val builder = NotificationCompat.Builder(this, CHANNEL_POMO)
            .setContentTitle("这一轮完成了")
            .setContentText("休息 $breakMinutes 分钟，别急着切手机")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(contentIntent())
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
        getSystemService(NotificationManager::class.java).notify(ID_POMO, builder.build())
    }
}
