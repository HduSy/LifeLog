package com.lifelog.app.timer

import android.Manifest
import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.lifelog.app.LifeLogApp
import com.lifelog.app.data.LogEntry
import com.lifelog.app.data.PomodoroAdvance
import com.lifelog.app.data.TimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Keeps the active timer observable while the UI is in the background. */
class TimerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private val repository by lazy { (application as LifeLogApp).repository }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        LifeLogApp.ensureNotificationChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        goForeground(TimerNotifications.buildPlaceholder(this))
        scope.launch {
            repository.initialize()
            val now = System.currentTimeMillis()
            when (action) {
                ACTION_PAUSE -> repository.pauseTimer(now)
                ACTION_RESUME -> repository.resumeTimer(now)
                ACTION_FINISH -> finishFromNotification()
                else -> Unit
            }
            if (repository.data.value.activeTimer == null) {
                stopForegroundCompat()
                stopSelf()
                return@launch
            }
            startTicker()
        }
        return START_STICKY
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                val timer = repository.data.value.activeTimer ?: break
                val now = System.currentTimeMillis()
                if (!timer.paused && timer.isFinished(now)) {
                    val name = repository.data.value.activities.firstOrNull { it.id == timer.activityId }?.name ?: "计时"
                    if (timer.mode == TimerMode.COUNTDOWN) {
                        val saved: LogEntry? = repository.finishTimer(now)
                        if (saved != null) TimerNotifications.notifyDone(this@TimerService, name, saved.durationMs)
                        stopForegroundCompat()
                        stopSelf()
                        return@launch
                    }
                    if (timer.mode == TimerMode.POMODORO) {
                        when (repository.advancePomodoro(now)) {
                            PomodoroAdvance.BREAK_STARTED ->
                                TimerNotifications.notifyEvent(this@TimerService, "专注完成", "$name · 休息 5 分钟，再来一轮。")
                            PomodoroAdvance.FOCUS_STARTED -> {
                                val round = repository.data.value.activeTimer?.pomodoroRound ?: 2
                                TimerNotifications.notifyEvent(this@TimerService, "休息结束", "$name · 开始第 $round 轮专注。")
                            }
                            PomodoroAdvance.SESSION_FINISHED ->
                                TimerNotifications.notifyEvent(this@TimerService, "番茄钟完成", "$name · 今天的番茄钟结束啦。")
                            PomodoroAdvance.NONE -> Unit
                        }
                        if (repository.data.value.activeTimer == null) {
                            stopForegroundCompat()
                            stopSelf()
                            return@launch
                        }
                        continue
                    }
                }
                val activity = repository.data.value.activities.firstOrNull { it.id == timer.activityId }
                val notification = TimerNotifications.buildOngoing(
                    this@TimerService, timer, activity?.name ?: "计时", activity?.color ?: 0xFF1F4D3A, now,
                )
                if (canPostNotifications()) {
                    postOngoing(notification)
                }
                delay(1_000L)
            }
        }
    }

    private suspend fun finishFromNotification() {
        repository.finishTimer(System.currentTimeMillis())
    }

    private fun goForeground(notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(TimerNotifications.ONGOING_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(TimerNotifications.ONGOING_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun postOngoing(notification: android.app.Notification) {
        NotificationManagerCompat.from(this).notify(TimerNotifications.ONGOING_ID, notification)
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        androidx.core.app.NotificationManagerCompat.from(this).cancel(TimerNotifications.ONGOING_ID)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PAUSE = "com.lifelog.app.action.PAUSE_TIMER"
        const val ACTION_RESUME = "com.lifelog.app.action.RESUME_TIMER"
        const val ACTION_FINISH = "com.lifelog.app.action.FINISH_TIMER"
        private const val ACTION_SYNC = "com.lifelog.app.action.SYNC_TIMER"

        fun sync(context: Context) {
            val intent = Intent(context, TimerService::class.java).setAction(ACTION_SYNC)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, TimerService::class.java)) }
        }
    }
}
