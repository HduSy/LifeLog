package com.lifelog.app

import com.lifelog.app.data.ActiveTimer
import com.lifelog.app.data.Activity
import com.lifelog.app.data.GoalKind
import com.lifelog.app.data.GoalPeriod
import com.lifelog.app.data.LogEntry
import com.lifelog.app.data.TimerMode
import com.lifelog.app.util.currentStreak
import com.lifelog.app.util.calendarMonthRange
import com.lifelog.app.util.calendarYearRange
import com.lifelog.app.util.dayRange
import com.lifelog.app.util.formatDuration
import com.lifelog.app.util.formatGoalMinutes
import com.lifelog.app.util.formatTimer
import com.lifelog.app.util.hourOfDayBuckets
import com.lifelog.app.util.PeriodRange
import com.lifelog.app.util.periodRange
import com.lifelog.app.util.progressForActivity
import com.lifelog.app.util.totalForActivity
import com.lifelog.app.util.totalMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class StatsTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun ms(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun log(id: Long, activityId: Long, start: Long, minutes: Int): LogEntry =
        LogEntry(id = id, activityId = activityId, startMs = start, endMs = start + minutes * 60_000L, durationMs = minutes * 60_000L, note = "")

    @Test
    fun dayRange_usesLocalMidnight() {
        val range = dayRange(LocalDate.of(2026, 12, 31), zone)
        assertEquals(ms(2026, 12, 31), range.startMs)
        assertEquals(ms(2027, 1, 1), range.endMs)
    }

    @Test
    fun weeklyRange_respectsMondayAndSundayStarts() {
        val thursday = ms(2026, 12, 31, 12, 0)
        val monday = periodRange(GoalPeriod.WEEKLY, thursday, weekStartsMonday = true, zone = zone)!!
        val sunday = periodRange(GoalPeriod.WEEKLY, thursday, weekStartsMonday = false, zone = zone)!!
        assertEquals(ms(2026, 12, 28), monday.startMs)
        assertEquals(ms(2027, 1, 4), monday.endMs)
        assertEquals(ms(2026, 12, 27), sunday.startMs)
        assertEquals(ms(2027, 1, 3), sunday.endMs)
    }

    @Test
    fun calendarRanges_coverWholeYearAndMonth() {
        val year = calendarYearRange(ms(2026, 12, 31, 12), zone)
        assertEquals(ms(2026, 1, 1), year.startMs)
        assertEquals(ms(2027, 1, 1), year.endMs)

        val december = calendarMonthRange(2026, 12, zone)
        assertEquals(ms(2026, 12, 1), december.startMs)
        assertEquals(ms(2027, 1, 1), december.endMs)
    }

    @Test
    fun hourBuckets_splitSessionsAcrossHoursAndMidnight() {
        val range = PeriodRange(ms(2026, 12, 31), ms(2027, 1, 2))
        val late = log(1, 4, ms(2026, 12, 31, 23, 30), 60)
        val buckets = hourOfDayBuckets(listOf(late), null, 0L, range, zone)

        assertEquals(30 * 60_000L, buckets[23].totalMs)
        assertEquals(30 * 60_000L, buckets[0].totalMs)
        assertEquals(30 * 60_000L, buckets[23].byActivity.getValue(4L))
        assertEquals(0L, buckets[1].totalMs)
    }

    @Test
    fun hourBuckets_includeRunningTimerAndIgnorePomodoroBreaks() {
        val start = ms(2026, 12, 31, 10, 30)
        val range = calendarYearRange(start, zone)
        val running = ActiveTimer(activityId = 1, startedAtMs = start, sessionStartMs = start)
        val buckets = hourOfDayBuckets(emptyList(), running, start + 45 * 60_000L, range, zone)

        assertEquals(30 * 60_000L, buckets[10].totalMs)
        assertEquals(15 * 60_000L, buckets[11].totalMs)
        assertEquals(45 * 60_000L, buckets[10].byActivity.getValue(1L) + buckets[11].byActivity.getValue(1L))

        val breakTimer = running.copy(mode = TimerMode.POMODORO, pomodoroBreak = true)
        val breakBuckets = hourOfDayBuckets(emptyList(), breakTimer, start + 45 * 60_000L, range, zone)
        assertEquals(0L, breakBuckets.sumOf { it.totalMs })
    }

    @Test
    fun logs_countOnTheirStartDay_andRespectExplicitDuration() {
        val start = ms(2026, 12, 31, 23, 30)
        val spanning = LogEntry(1, 7, start, start + 60 * 60_000L, durationMs = 20 * 60_000L)
        val today = dayRange(LocalDate.of(2026, 12, 31), zone)
        val tomorrow = dayRange(LocalDate.of(2027, 1, 1), zone)
        assertEquals(20 * 60_000L, totalMs(listOf(spanning), today))
        assertEquals(0L, totalMs(listOf(spanning), tomorrow))
    }

    @Test
    fun targetGoal_reportsRemainingAndCompletion() {
        val activity = Activity(id = 1, name = "阅读", icon = "menu_book", color = 0, categoryId = null,
            goalPeriod = GoalPeriod.DAILY, goalKind = GoalKind.TARGET, goalMinutes = 30)
        val now = ms(2026, 12, 31, 20, 0)
        val progress = progressForActivity(activity, listOf(log(1, 1, ms(2026, 12, 31, 9, 0), 20)), now, true, zone = zone)!!
        assertEquals(30 * 60_000L, progress.targetMs)
        assertEquals(20 * 60_000L, progress.progressMs)
        assertEquals(10 * 60_000L, progress.remainingMs)
        assertFalse(progress.achieved)
        assertFalse(progress.overTarget)
        assertEquals(20f / 30f, progress.percentRatio, 0.0001f)

        val reached = progressForActivity(activity, listOf(log(1, 1, ms(2026, 12, 31, 9, 0), 45)), now, true, zone = zone)!!
        assertTrue(reached.achieved)
        assertTrue(reached.overTarget)
        assertEquals(1f, reached.ratio)
        assertEquals(1f, reached.displayRatio)
        assertEquals(0.5f, reached.percentRatio)
        assertEquals("超额 15分钟", reached.targetOverStatus)

        val exact = progressForActivity(activity, listOf(log(1, 1, ms(2026, 12, 31, 9, 0), 30)), now, true, zone = zone)!!
        assertTrue(exact.achieved)
        assertFalse(exact.overTarget)
        assertEquals(1f, exact.percentRatio)
    }

    @Test
    fun limitGoal_isStillAchievedWhileUnderLimit_andFlagsOvershoot() {
        val activity = Activity(id = 1, name = "刷手机", icon = "phone_iphone", color = 0, categoryId = null,
            goalPeriod = GoalPeriod.DAILY, goalKind = GoalKind.LIMIT, goalMinutes = 60)
        val now = ms(2026, 12, 31, 20, 0)
        val under = progressForActivity(activity, listOf(log(1, 1, ms(2026, 12, 31, 9, 0), 30)), now, true, zone = zone)!!
        assertTrue(under.achieved)
        assertEquals(30 * 60_000L, under.remainingMs)

        val over = progressForActivity(activity, listOf(log(1, 1, ms(2026, 12, 31, 9, 0), 90)), now, true, zone = zone)!!
        assertFalse(over.achieved)
        assertTrue(over.rawRatio > 1f)
        assertEquals(-30 * 60_000L, over.remainingMs)
    }

    @Test
    fun limitGoal_displaysRemainingBalance() {
        val activity = Activity(id = 1, name = "炉石", icon = "circle", color = 0, categoryId = null,
            goalPeriod = GoalPeriod.DAILY, goalKind = GoalKind.LIMIT, goalMinutes = 60)
        val now = ms(2026, 12, 31, 20, 0)

        val empty = progressForActivity(activity, emptyList(), now, true, zone = zone)!!
        assertEquals(1f, empty.balanceRatio)
        assertEquals(1f, empty.displayRatio)
        assertEquals(1f, empty.percentRatio)
        assertEquals("余额 1小时", empty.limitStatus)

        val half = progressForActivity(activity, listOf(log(1, 1, ms(2026, 12, 31, 9, 0), 30)), now, true, zone = zone)!!
        assertEquals(0.5f, half.balanceRatio)
        assertEquals(0.5f, half.displayRatio)
        assertEquals(0.5f, half.percentRatio)
        assertEquals("余额 30分钟", half.limitStatus)

        val exact = progressForActivity(activity, listOf(log(1, 1, ms(2026, 12, 31, 9, 0), 60)), now, true, zone = zone)!!
        assertEquals(0f, exact.displayRatio)
        assertEquals(0f, exact.percentRatio)
        assertEquals("余额 0分钟", exact.limitStatus)

        val over = progressForActivity(activity, listOf(log(1, 1, ms(2026, 12, 31, 9, 0), 90)), now, true, zone = zone)!!
        assertTrue(over.overLimit)
        assertEquals(1f, over.displayRatio)
        assertEquals(0.5f, over.percentRatio)
        assertEquals("已超出 30分钟", over.limitStatus)

        fun percentAtUsedMinutes(used: Int): Float = progressForActivity(
            activity,
            listOf(log(1, 1, ms(2026, 12, 31, 9, 0), used)),
            now,
            true,
            zone = zone,
        )!!.percentRatio

        assertEquals(0.3f, percentAtUsedMinutes(78))
        assertEquals(1f, percentAtUsedMinutes(120))
        assertEquals(2f, percentAtUsedMinutes(180))
    }

    @Test
    fun runningTimer_countsTowardItsSessionDay() {
        val activity = Activity(id = 1, name = "写作", icon = "edit", color = 0, categoryId = null,
            goalPeriod = GoalPeriod.DAILY, goalKind = GoalKind.TARGET, goalMinutes = 60)
        val start = ms(2026, 12, 31, 9, 0)
        val now = start + 25 * 60_000L
        val timer = ActiveTimer(activityId = 1, mode = TimerMode.STOPWATCH, startedAtMs = start, sessionStartMs = start)
        val progress = progressForActivity(activity, emptyList(), now, true, timer, zone)!!
        assertEquals(25 * 60_000L, progress.progressMs)
        assertEquals(35 * 60_000L, progress.remainingMs)
    }

    @Test
    fun pomodoroBreak_doesNotCountAsActivityTime() {
        val activity = Activity(id = 1, name = "阅读", icon = "menu_book", color = 0, categoryId = null,
            goalPeriod = GoalPeriod.DAILY, goalKind = GoalKind.TARGET, goalMinutes = 30)
        val start = ms(2026, 12, 31, 9, 0)
        val timer = ActiveTimer(
            activityId = 1,
            mode = TimerMode.POMODORO,
            startedAtMs = start,
            sessionStartMs = start,
            targetMs = 5 * 60_000L,
            pomodoroBreak = true,
        )
        val progress = progressForActivity(activity, emptyList(), start + 3 * 60_000L, true, timer, zone)!!
        assertEquals(0L, progress.progressMs)
    }

    @Test
    fun stoppedLogKeepsExactDurationAcrossWeekBoundary() {
        val logs = listOf(
            log(1, 1, ms(2026, 12, 27, 10), 40), // Sunday before the Monday-start week
            log(2, 1, ms(2026, 12, 28, 10), 30),
            log(3, 1, ms(2026, 12, 31, 10), 20),
        )
        val week = periodRange(GoalPeriod.WEEKLY, ms(2026, 12, 31, 12), true, zone)!!
        assertEquals(50 * 60_000L, totalForActivity(logs, 1, week))
    }

    @Test
    fun currentStreak_allowsTodayToBeInProgress_andCountsConsecutiveDays() {
        val activity = Activity(id = 1, name = "冥想", icon = "self_improvement", color = 0, categoryId = null,
            goalPeriod = GoalPeriod.DAILY, goalKind = GoalKind.TARGET, goalMinutes = 10)
        val now = ms(2026, 12, 31, 8, 0)
        val logs = listOf(
            log(1, 1, ms(2026, 12, 29, 9), 15),
            log(2, 1, ms(2026, 12, 30, 9), 15),
            log(3, 1, ms(2026, 12, 28, 9), 5), // below target, breaks the run
        )
        assertEquals(2, currentStreak(activity, logs, now, true, zone = zone))
    }

    @Test
    fun formatters_coverMinutesHoursAndTimerStyle() {
        assertEquals("0分钟", formatDuration(0))
        assertEquals("45秒", formatDuration(45_000))
        assertEquals("1小时5分钟", formatDuration(65 * 60_000L))
        assertEquals("2小时", formatDuration(120 * 60_000L))
        assertEquals("01:05", formatTimer(65_000))
        assertEquals("1:00:00", formatTimer(3_600_000))
        assertEquals("2.5小时", formatGoalMinutes(150))
        assertEquals("45分钟", formatGoalMinutes(45))
        assertEquals("2小时15分", formatGoalMinutes(135))
    }
}
