package com.lifelog.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.lifelog.app.data.LifeLogRepository
import com.lifelog.app.timer.TimerNotifications

class LifeLogApp : Application() {

    lateinit var repository: LifeLogRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = LifeLogRepository(this)
        ensureNotificationChannels(this)
    }

    companion object {
        fun ensureNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val timer = NotificationChannel(
                TimerNotifications.CHANNEL_ONGOING,
                context.getString(R.string.timer_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.timer_channel_description)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            val done = NotificationChannel(
                TimerNotifications.CHANNEL_DONE,
                context.getString(R.string.timer_channel_done_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.timer_channel_done_description)
                enableVibration(true)
            }
            manager.createNotificationChannel(timer)
            manager.createNotificationChannel(done)
        }
    }
}
