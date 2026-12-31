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

data class AppSettings(
    val themeMode: ThemeModeOption = ThemeModeOption.SYSTEM,
    val use24Hour: Boolean = true,
    val weekStartsMonday: Boolean = true,
    val haptics: Boolean = true,
    val keepScreenOn: Boolean = false,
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
)

enum class TimerMode(val label: String) {
    STOPWATCH("正计时"),
    COUNTDOWN("倒计时"),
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
) {
    fun elapsedMs(nowMs: Long): Long {
        val running = if (!paused && startedAtMs > 0L) (nowMs - startedAtMs).coerceAtLeast(0L) else 0L
        return accumulatedMs + running
    }

    fun remainingMs(nowMs: Long): Long? = targetMs?.let { (it - elapsedMs(nowMs)).coerceAtLeast(0L) }

    fun isFinished(nowMs: Long): Boolean = targetMs != null && elapsedMs(nowMs) >= targetMs
}

data class LifeLogData(
    val categories: List<Category> = emptyList(),
    val activities: List<Activity> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    val activeTimer: ActiveTimer? = null,
)
