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
import com.timegrain.data.AchievementTracker
import com.timegrain.data.TimeUtils
import com.timegrain.data.TimerMode
import com.timegrain.data.TimeRepository
import com.timegrain.data.Prefs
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
        val nowMs = System.currentTimeMillis()
        startForeground(
            ID_TIMER,
            buildTimerNotification(
                elapsed = (nowMs - snap.startMillis - snap.pauseAccum).coerceAtLeast(0L),
                paused = snap.paused,
                pausedFor = if (snap.paused) (nowMs - snap.pausedAt).coerceAtLeast(0L) else 0L
            )
        )
        // 服务重启时把番茄到点闹钟补上（比如 App 被系统杀了之后重新拉起）
        if (snap.mode == TimerMode.POMODORO) {
            PomodoroAlarm.schedule(
                this,
                snap.startMillis + snap.pomoMinutes * 60_000L,
                snap.breakMinutes
            )
        }
        if (loop?.isActive != true) {
            loop = scope.launch {
                while (isActive) {
                    val s = TimerState.snapshot(this@TimerService) ?: break
                    val now = System.currentTimeMillis()
                    if (s.paused) {
                        val pausedFor = (now - s.pausedAt).coerceAtLeast(0L)
                        val timeoutMin = Prefs.pauseTimeout(this@TimerService)
                        if (timeoutMin > 0 && pausedFor > timeoutMin * 60_000L) {
                            // 暂停太久，自动结束并结算已过的时间
                            val effective = (s.pausedAt - s.startMillis - s.pauseAccum).coerceAtLeast(0L)
                            val pauseTotal = s.pauseAccum + pausedFor
                            runCatching {
                                TimeRepository.get(applicationContext).addSession(
                                    s.categoryId,
                                    s.startMillis,
                                    s.startMillis + effective,
                                    s.mode,
                                    "",
                                    pauseTotal
                                )
                            }
                            TimerState.stop(this@TimerService)
                            PomodoroAlarm.cancel(this@TimerService)
                            // 后台结算也可能解锁成就，存成待提示，等 App 回到前台再弹
                            runCatching {
                                val fresh = AchievementTracker.detect(this@TimerService)
                                AchievementTracker.pushPending(this@TimerService, fresh)
                            }
                            notifyAutoStop()
                            break
                        }
                        updateTimerNotification(s.categoryId, pausedFor, paused = true)
                    } else {
                        val elapsed = (now - s.startMillis - s.pauseAccum).coerceAtLeast(0L)
                        // 番茄钟到点直接收工：按整轮时长记账，不再只是发个通知让你自己停
                        if (s.mode == TimerMode.POMODORO) {
                            val target = s.pomoMinutes * 60_000L
                            if (elapsed >= target) {
                                runCatching {
                                    TimeRepository.get(applicationContext).addSession(
                                        s.categoryId,
                                        s.startMillis,
                                        s.startMillis + target,
                                        s.mode,
                                        "",
                                        s.pauseAccum
                                    )
                                }
                                TimerState.stop(this@TimerService)
                                PomodoroAlarm.cancel(this@TimerService)
                                runCatching {
                                    val fresh = AchievementTracker.detect(this@TimerService)
                                    AchievementTracker.pushPending(this@TimerService, fresh)
                                }
                                notifyPomoDone(s.breakMinutes)
                                break
                            }
                        }
                        updateTimerNotification(s.categoryId, elapsed, paused = false)
                    }
                    // 根据离下一个事件（番茄到点 / 暂停超时）的剩余时间决定下次检查间隔，
                    // 最长还是 15 秒，到点/超时更准时，也不增加平时耗电
                    val nextDelay = if (s.paused) {
                        val timeoutMin = Prefs.pauseTimeout(this@TimerService)
                        if (timeoutMin > 0) {
                            val remain = timeoutMin * 60_000L - (now - s.pausedAt)
                            remain.coerceIn(250L, 15_000L)
                        } else 15_000L
                    } else if (s.mode == TimerMode.POMODORO) {
                        val remain = s.pomoMinutes * 60_000L - (now - s.startMillis - s.pauseAccum)
                        remain.coerceIn(250L, 15_000L)
                    } else 15_000L
                    delay(nextDelay)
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

    private fun buildTimerNotification(elapsed: Long, paused: Boolean, pausedFor: Long): Notification {
        val title = if (paused) "已暂停" else "计时中"
        val builder = NotificationCompat.Builder(this, CHANNEL_TIMER)
            .setContentTitle(title)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentIntent(contentIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        if (paused) {
            // 暂停时用静态文本显示暂停了多久
            builder.setContentText("暂停了 ${TimeUtils.formatDuration(pausedFor)}，记得回来")
                .setShowWhen(false)
            builder.setUsesChronometer(false)
        } else {
            // 计时中用系统 chronometer 实时走秒，不用靠 15 秒一次的刷新
            builder.setContentText("正在计时")
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setWhen(System.currentTimeMillis() - elapsed)
        }
        return builder.build()
    }

    private fun updateTimerNotification(categoryId: Long, elapsed: Long, paused: Boolean = false) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(ID_TIMER, buildTimerNotification(elapsed, paused, elapsed))
    }

    private fun notifyAutoStop() {
        val builder = NotificationCompat.Builder(this, CHANNEL_POMO)
            .setContentTitle("计时结束了")
            .setContentText("暂停太久，已自动结算")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(contentIntent())
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        getSystemService(NotificationManager::class.java).notify(2003, builder.build())
    }

    private fun notifyPomoDone(breakMinutes: Int) {
        val builder = NotificationCompat.Builder(this, CHANNEL_POMO)
            .setContentTitle("这一轮完成了")
            .setContentText("已经自动记下来了，休息 $breakMinutes 分钟")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(contentIntent())
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
        getSystemService(NotificationManager::class.java).notify(ID_POMO, builder.build())
    }
}
