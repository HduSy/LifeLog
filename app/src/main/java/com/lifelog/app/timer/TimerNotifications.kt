package com.lifelog.app.timer

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.lifelog.app.MainActivity
import com.lifelog.app.R
import com.lifelog.app.data.ActiveTimer
import com.lifelog.app.data.TimerMode
import com.lifelog.app.util.formatDuration
import com.lifelog.app.util.formatTimer

object TimerNotifications {
    const val CHANNEL_ONGOING = "timer_ongoing"
    const val CHANNEL_DONE = "timer_done"
    const val ONGOING_ID = 1001
    const val DONE_ID = 1002
    private const val REQUEST_OPEN = 41
    private const val REQUEST_PAUSE_RESUME = 42
    private const val REQUEST_FINISH = 43

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TIMER, true)
        }
        return PendingIntent.getActivity(
            context, REQUEST_OPEN, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun serviceIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, TimerService::class.java).setAction(action)
        return PendingIntent.getForegroundService(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun buildPlaceholder(context: Context): Notification =
        NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("正在同步计时…")
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    fun buildOngoing(context: Context, timer: ActiveTimer, activityName: String, activityColor: Long, nowMs: Long): Notification {
        val elapsed = timer.elapsedMs(nowMs)
        val text = when {
            timer.mode == TimerMode.COUNTDOWN -> {
                val remaining = timer.remainingMs(nowMs) ?: 0L
                if (timer.paused) "已暂停 · 还剩 ${formatTimer(remaining)}"
                else "倒计时 · 还剩 ${formatTimer(remaining)}"
            }
            timer.mode == TimerMode.POMODORO -> {
                val remaining = timer.remainingMs(nowMs) ?: 0L
                val phase = if (timer.pomodoroBreak) "休息" else "专注 ${timer.pomodoroRound}/${timer.pomodoroRounds}"
                if (timer.paused) "已暂停 · $phase · 还剩 ${formatTimer(remaining)}"
                else "番茄钟 · $phase · 还剩 ${formatTimer(remaining)}"
            }
            timer.paused -> "已暂停 · ${formatTimer(elapsed)}"
            else -> "秒表 · ${formatTimer(elapsed)}"
        }
        val pauseResume = if (timer.paused) {
            NotificationCompat.Action(R.drawable.ic_notification_play, "继续", serviceIntent(context, TimerService.ACTION_RESUME, REQUEST_PAUSE_RESUME))
        } else {
            NotificationCompat.Action(R.drawable.ic_notification_pause, "暂停", serviceIntent(context, TimerService.ACTION_PAUSE, REQUEST_PAUSE_RESUME))
        }
        return NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(activityName)
            .setContentText(text)
            .setColor(activityColor.toInt())
            .setContentIntent(openAppIntent(context))
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(pauseResume)
            .addAction(NotificationCompat.Action(R.drawable.ic_notification_stop, "完成", serviceIntent(context, TimerService.ACTION_FINISH, REQUEST_FINISH)))
            .build()
    }

    fun notifyDone(context: Context, activityName: String, durationMs: Long) {
        notifyEvent(context, "倒计时完成", "$activityName · 已记入 ${formatDuration(durationMs)}")
    }

    fun notifyEvent(context: Context, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context, 44, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(DONE_ID, notification)
    }
}
