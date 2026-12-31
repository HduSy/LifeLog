package com.lifelog.app.util

import com.lifelog.app.data.ActiveTimer
import com.lifelog.app.data.Activity
import com.lifelog.app.data.GoalKind
import com.lifelog.app.data.GoalPeriod
import com.lifelog.app.data.LogEntry
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToLong

data class PeriodRange(val startMs: Long, val endMs: Long)

data class DayTotal(val date: LocalDate, val totalMs: Long, val sessions: Int)

data class HourBucket(val totalMs: Long, val byActivity: Map<Long, Long>)

data class GoalProgress(
    val range: PeriodRange,
    val targetMs: Long,
    val progressMs: Long,
    val kind: GoalKind,
) {
    val ratio: Float get() = if (targetMs <= 0L) 0f else (progressMs.toFloat() / targetMs).coerceIn(0f, 1f)
    val rawRatio: Float get() = if (targetMs <= 0L) 0f else progressMs.toFloat() / targetMs
    val achieved: Boolean get() = when (kind) {
        GoalKind.TARGET -> progressMs >= targetMs
        GoalKind.LIMIT -> progressMs <= targetMs
    }
    val remainingMs: Long get() = targetMs - progressMs

    /** Upper-limit goals are shown as a remaining budget rather than completion progress. */
    val isLimit: Boolean get() = kind == GoalKind.LIMIT
    val overLimit: Boolean get() = isLimit && rawRatio > 1f
    val overTarget: Boolean get() = kind == GoalKind.TARGET && rawRatio > 1f
    val overshootMs: Long get() = (progressMs - targetMs).coerceAtLeast(0L)
    val overshootRatio: Float get() = if (targetMs <= 0L) 0f else overshootMs.toFloat() / targetMs
    val balanceMs: Long get() = (targetMs - progressMs).coerceAtLeast(0L)
    val balanceRatio: Float get() = if (targetMs <= 0L) 0f else (balanceMs.toFloat() / targetMs).coerceIn(0f, 1f)
    /** The bar drains with the balance for limits, then fills in warning color once exceeded. */
    val displayRatio: Float get() = when {
        overLimit -> 1f
        isLimit -> balanceRatio
        else -> ratio
    }
    /** Percentage label: normal progress/balance, or overshoot / target once exceeded. */
    val percentRatio: Float get() = if (overTarget || overLimit) overshootRatio else displayRatio
    val limitStatus: String get() = if (overLimit) {
        "已超出 ${formatDuration(overshootMs)}"
    } else {
        "余额 ${formatDuration(balanceMs)}"
    }
    val targetOverStatus: String get() = "超额 ${formatDuration(overshootMs)}"
}

fun periodRange(period: GoalPeriod, nowMs: Long, weekStartsMonday: Boolean, zone: ZoneId = ZoneId.systemDefault()): PeriodRange? {
    val date = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    return when (period) {
        GoalPeriod.NONE -> null
        GoalPeriod.DAILY -> {
            val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
            PeriodRange(start, date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
        }
        GoalPeriod.WEEKLY -> {
            val first = if (weekStartsMonday) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
            val startDate = date.with(TemporalAdjusters.previousOrSame(first))
            val start = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
            PeriodRange(start, startDate.plusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli())
        }
        GoalPeriod.MONTHLY -> {
            val startDate = date.withDayOfMonth(1)
            val start = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
            PeriodRange(start, startDate.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli())
        }
    }
}

fun calendarYearRange(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): PeriodRange {
    val date = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    val startDate = LocalDate.of(date.year, 1, 1)
    return PeriodRange(
        startDate.atStartOfDay(zone).toInstant().toEpochMilli(),
        startDate.plusYears(1).atStartOfDay(zone).toInstant().toEpochMilli(),
    )
}

fun calendarMonthRange(year: Int, month: Int, zone: ZoneId = ZoneId.systemDefault()): PeriodRange {
    val startDate = LocalDate.of(year, month, 1)
    return PeriodRange(
        startDate.atStartOfDay(zone).toInstant().toEpochMilli(),
        startDate.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli(),
    )
}

fun dayRange(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): PeriodRange {
    val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return PeriodRange(start, end)
}

/** Logs are assigned to the local day they started on. */
fun logsInRange(logs: List<LogEntry>, range: PeriodRange): List<LogEntry> =
    logs.filter { it.startMs >= range.startMs && it.startMs < range.endMs }

fun totalMs(logs: List<LogEntry>, range: PeriodRange): Long =
    logsInRange(logs, range).sumOf { it.durationMs.coerceAtLeast(0L) }

fun totalForActivity(logs: List<LogEntry>, activityId: Long, range: PeriodRange): Long =
    logsInRange(logs, range).filter { it.activityId == activityId }.sumOf { it.durationMs.coerceAtLeast(0L) }

fun sessionsCount(logs: List<LogEntry>, range: PeriodRange): Int = logsInRange(logs, range).size

/** A running timer contributes its elapsed time to the day the session started. */
fun activeMsInRange(timer: ActiveTimer?, nowMs: Long, range: PeriodRange): Long {
    if (timer == null || !timer.tracksActivity || timer.sessionStartMs < range.startMs || timer.sessionStartMs >= range.endMs) return 0L
    return timer.elapsedMs(nowMs)
}

fun progressForActivity(
    activity: Activity,
    logs: List<LogEntry>,
    nowMs: Long,
    weekStartsMonday: Boolean,
    activeTimer: ActiveTimer? = null,
    zone: ZoneId = ZoneId.systemDefault(),
): GoalProgress? {
    if (!activity.hasGoal) return null
    val range = periodRange(activity.goalPeriod, nowMs, weekStartsMonday, zone) ?: return null
    val base = totalForActivity(logs, activity.id, range)
    val live = if (activeTimer != null && activeTimer.activityId == activity.id) activeMsInRange(activeTimer, nowMs, range) else 0L
    return GoalProgress(
        range = range,
        targetMs = activity.goalMinutes * 60_000L,
        progressMs = base + live,
        kind = activity.goalKind,
    )
}

fun dailyTotals(logs: List<LogEntry>, startDate: LocalDate, days: Int, zone: ZoneId = ZoneId.systemDefault()): List<DayTotal> {
    return (0 until days).map { offset ->
        val date = startDate.plusDays(offset.toLong())
        val range = dayRange(date, zone)
        val entries = logsInRange(logs, range)
        DayTotal(date, entries.sumOf { it.durationMs.coerceAtLeast(0L) }, entries.size)
    }
}

fun activityTotals(logs: List<LogEntry>, range: PeriodRange): Map<Long, Long> {
    return logsInRange(logs, range)
        .groupBy { it.activityId }
        .mapValues { (_, entries) -> entries.sumOf { it.durationMs.coerceAtLeast(0L) } }
}

/** Activity totals for a range, including a running timer that started inside it. */
fun activityTotalsIncludingActive(
    logs: List<LogEntry>,
    activeTimer: ActiveTimer?,
    nowMs: Long,
    range: PeriodRange,
): Map<Long, Long> {
    val totals = activityTotals(logs, range).toMutableMap()
    if (activeTimer != null) {
        val live = activeMsInRange(activeTimer, nowMs, range)
        if (live > 0L) totals.merge(activeTimer.activityId, live, Long::plus)
    }
    return totals
}

/**
 * Splits each session into local hour-of-day buckets. A session crossing an
 * hour boundary contributes its real duration to each hour it touched.
 */
fun hourOfDayBuckets(
    logs: List<LogEntry>,
    activeTimer: ActiveTimer?,
    nowMs: Long,
    range: PeriodRange,
    zone: ZoneId = ZoneId.systemDefault(),
): List<HourBucket> {
    val buckets = Array(24) { mutableMapOf<Long, Long>() }

    fun add(activityId: Long, startMs: Long, endMs: Long) {
        var cursor = maxOf(startMs, range.startMs)
        val end = minOf(endMs, range.endMs)
        while (cursor < end) {
            val zoned = Instant.ofEpochMilli(cursor).atZone(zone)
            val nextHour = zoned.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant().toEpochMilli()
            val segmentEnd = minOf(end, nextHour)
            buckets[zoned.hour].merge(activityId, segmentEnd - cursor, Long::plus)
            cursor = segmentEnd
        }
    }

    logsInRange(logs, range).forEach { entry ->
        val duration = entry.durationMs.coerceAtLeast(0L)
        if (duration > 0L) add(entry.activityId, entry.startMs, entry.startMs + duration)
    }
    if (activeTimer != null && activeTimer.tracksActivity) {
        val live = activeMsInRange(activeTimer, nowMs, range)
        if (live > 0L) add(activeTimer.activityId, activeTimer.sessionStartMs, activeTimer.sessionStartMs + live)
    }
    return buckets.map { HourBucket(it.values.sum(), it.toMap()) }
}

fun sumByActivity(logs: List<LogEntry>): Long = logs.sumOf { it.durationMs.coerceAtLeast(0L) }

/** Consecutive completed days on a daily target; today is allowed to still be in progress. */
fun currentStreak(
    activity: Activity,
    logs: List<LogEntry>,
    nowMs: Long,
    weekStartsMonday: Boolean,
    activeTimer: ActiveTimer? = null,
    zone: ZoneId = ZoneId.systemDefault(),
): Int {
    if (activity.goalPeriod != GoalPeriod.DAILY || activity.goalKind != GoalKind.TARGET || !activity.hasGoal) return 0
    val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
    val target = activity.goalMinutes * 60_000L
    var streak = 0
    var date = today
    while (true) {
        val range = dayRange(date, zone)
        var done = totalForActivity(logs, activity.id, range)
        if (activeTimer != null && activeTimer.activityId == activity.id) done += activeMsInRange(activeTimer, nowMs, range)
        val reached = done >= target
        if (!reached) {
            if (date == today) {
                date = date.minusDays(1)
                continue
            }
            break
        }
        streak++
        date = date.minusDays(1)
        if (streak > 3650) break
    }
    return streak
}

fun bestStreak(activity: Activity, logs: List<LogEntry>, zone: ZoneId = ZoneId.systemDefault()): Int {
    if (activity.goalPeriod != GoalPeriod.DAILY || activity.goalKind != GoalKind.TARGET || !activity.hasGoal) return 0
    val target = activity.goalMinutes * 60_000L
    val days = logsInRange(logs, PeriodRange(Long.MIN_VALUE, Long.MAX_VALUE))
        .filter { it.activityId == activity.id }
        .groupBy { Instant.ofEpochMilli(it.startMs).atZone(zone).toLocalDate() }
        .mapValues { (_, entries) -> entries.sumOf { it.durationMs } }
        .filterValues { it >= target }
        .keys
        .sorted()
    var best = 0
    var run = 0
    var previous: LocalDate? = null
    for (date in days) {
        run = if (previous != null && date == previous.plusDays(1)) run + 1 else 1
        if (run > best) best = run
        previous = date
    }
    return best
}

fun today(zone: ZoneId = ZoneId.systemDefault()): LocalDate = LocalDate.now(zone)

fun dateFromMillis(ms: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

fun millisAtStartOfDay(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
    date.atStartOfDay(zone).toInstant().toEpochMilli()

private val clock24 = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
private val clock12 = DateTimeFormatter.ofPattern("h:mm a", Locale.CHINA)
private val monthDay = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
private val fullDay = DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)
private val yearMonth = DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA)
private val weekdayShort = DateTimeFormatter.ofPattern("E", Locale.CHINA)

fun formatClock(ms: Long, use24Hour: Boolean, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(ms).atZone(zone).format(if (use24Hour) clock24 else clock12)

fun formatTimeAt(dateTime: LocalDateTime, use24Hour: Boolean): String =
    dateTime.format(if (use24Hour) clock24 else clock12)

fun formatMonthDay(date: LocalDate): String = date.format(monthDay)

fun formatFullDay(date: LocalDate): String = date.format(fullDay)

fun formatYearMonth(date: LocalDate): String = date.format(yearMonth)

fun formatWeekdayShort(date: LocalDate): String = date.format(weekdayShort)

fun formatRelativeDay(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "今天"
    today.minusDays(1) -> "昨天"
    today.plusDays(1) -> "明天"
    else -> formatMonthDay(date)
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0分钟"
    val seconds = ms / 1000
    if (seconds < 60) return "${seconds}秒"
    val totalMinutes = seconds / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}小时${minutes}分钟"
        hours > 0 -> "${hours}小时"
        else -> "${minutes}分钟"
    }
}

/** Compact goal label for tight cards, e.g. 150 minutes -> "2.5小时". */
fun formatGoalMinutes(minutes: Int): String {
    if (minutes <= 0) return "0分钟"
    if (minutes < 60) return "${minutes}分钟"
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        rest == 0 -> "${hours}小时"
        rest == 30 -> "${hours}.5小时"
        else -> "${hours}小时${rest}分"
    }
}

fun formatDurationCompact(ms: Long): String {
    if (ms <= 0L) return "0m"
    val totalMinutes = ms / 60_000L
    if (totalMinutes < 1) return "<1m"
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}m"
    }
}

/** Stopwatch-style display: mm:ss below one hour, h:mm:ss above. */
fun formatTimer(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000
    val seconds = totalSeconds % 60
    val minutes = (totalSeconds / 60) % 60
    val hours = totalSeconds / 3600
    return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    else String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

fun progressPercent(ratio: Float): Int = (ratio.coerceIn(0f, 1f) * 100f).roundToLong().toInt()

fun averagePerDay(ms: Long, days: Int): Long = if (days <= 0) 0L else ms / days
