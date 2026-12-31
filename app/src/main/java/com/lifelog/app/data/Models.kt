package com.lifelog.app.data

import androidx.annotation.Keep

/** User-selectable app theme. */
enum class ThemeModeOption(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色");

    companion object {
        fun fromName(value: String?): ThemeModeOption =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

/** How the bottom navigation bar sits on screen. */
enum class NavStyleOption(val label: String) {
    FLOATING("悬浮"),
    FIXED("固定在底部");

    companion object {
        fun fromName(value: String?): NavStyleOption =
            entries.firstOrNull { it.name == value } ?: FLOATING
    }
}

data class AppSettings(
    val themeMode: ThemeModeOption = ThemeModeOption.SYSTEM,
    val use24Hour: Boolean = true,
    val weekStartsMonday: Boolean = true,
    val haptics: Boolean = true,
    val keepScreenOn: Boolean = false,
    val navStyle: NavStyleOption = NavStyleOption.FLOATING,
)

enum class GoalPeriod(val label: String, val shortLabel: String) {
    NONE("不设目标", ""),
    DAILY("每日", "每天"),
    WEEKLY("每周", "每周"),
    MONTHLY("每月", "每月"),
}

enum class GoalKind(val label: String) {
    TARGET("达成目标"),
    LIMIT("不超过上限"),
}

data class Category(
    val id: Long = 0,
    val name: String,
    val color: Long,
    val sortOrder: Int = 0,
)

data class Activity(
    val id: Long = 0,
    val name: String,
    val icon: String,
    val color: Long,
    val categoryId: Long?,
    val goalPeriod: GoalPeriod = GoalPeriod.NONE,
    val goalKind: GoalKind = GoalKind.TARGET,
    val goalMinutes: Int = 0,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
) {
    val hasGoal: Boolean get() = goalPeriod != GoalPeriod.NONE && goalMinutes > 0
}

data class LogEntry(
    val id: Long = 0,
    val activityId: Long,
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long = (endMs - startMs).coerceAtLeast(0),
    val note: String = "",
    val mood: String = "",
)

enum class TimerMode(val label: String) {
    STOPWATCH("秒表"),
    COUNTDOWN("倒计时"),
    POMODORO("番茄钟"),
}

/** How a session felt. Stored as a stable key so backups and database rows stay portable. */
enum class Mood(val key: String, val label: String, val emoji: String) {
    HAPPY("happy", "开心", "😊"),
    CALM("calm", "平静", "😌"),
    OKAY("okay", "一般", "😐"),
    TIRED("tired", "疲惫", "😪"),
    ANXIOUS("anxious", "焦虑", "😣");

    companion object {
        fun fromKey(key: String?): Mood? = entries.firstOrNull { it.key == key }
    }
}

/** Result of a Pomodoro phase transition performed by the timer service. */
enum class PomodoroAdvance {
    NONE,
    BREAK_STARTED,
    FOCUS_STARTED,
    SESSION_FINISHED,
}

/**
 * A single persisted timer. [durationMs] is wall time minus paused spans.
 * [sessionStartMs] anchors the resulting log to the day it was started.
 */
data class ActiveTimer(
    val activityId: Long,
    val mode: TimerMode = TimerMode.STOPWATCH,
    val startedAtMs: Long = 0L,
    val accumulatedMs: Long = 0L,
    val paused: Boolean = false,
    val targetMs: Long? = null,
    val countdownMinutes: Int = 25,
    val sessionStartMs: Long = startedAtMs,
    val mood: String = "",
    val pomodoroRound: Int = 1,
    val pomodoroRounds: Int = 4,
    val pomodoroBreak: Boolean = false,
    val pomodoroFocusMs: Long = 25 * 60_000L,
    val pomodoroBreakMs: Long = 5 * 60_000L,
) {
    fun elapsedMs(nowMs: Long): Long {
        val running = if (!paused && startedAtMs > 0L) (nowMs - startedAtMs).coerceAtLeast(0L) else 0L
        return accumulatedMs + running
    }

    fun remainingMs(nowMs: Long): Long? = targetMs?.let { (it - elapsedMs(nowMs)).coerceAtLeast(0L) }

    fun isFinished(nowMs: Long): Boolean = targetMs != null && elapsedMs(nowMs) >= targetMs

    val isPomodoroBreak: Boolean get() = mode == TimerMode.POMODORO && pomodoroBreak

    /** Breaks do not count toward an activity's tracked time or goals. */
    val tracksActivity: Boolean get() = !isPomodoroBreak
}

data class LifeLogData(
    val categories: List<Category> = emptyList(),
    val activities: List<Activity> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    val activeTimer: ActiveTimer? = null,
)
