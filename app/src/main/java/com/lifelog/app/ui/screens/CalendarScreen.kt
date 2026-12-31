package com.lifelog.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lifelog.app.data.Activity
import com.lifelog.app.data.LogEntry
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.EmptyState
import com.lifelog.app.ui.components.LifeCard
import com.lifelog.app.ui.components.RoundIconButton
import com.lifelog.app.ui.components.TopBar
import com.lifelog.app.ui.components.colorOf
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.ui.theme.LifeLogMotion
import com.lifelog.app.util.activeMsInRange
import com.lifelog.app.util.dayRange
import com.lifelog.app.util.formatClock
import com.lifelog.app.util.formatDuration
import com.lifelog.app.util.formatFullDay
import com.lifelog.app.util.formatMonthDay
import com.lifelog.app.util.formatRelativeDay
import com.lifelog.app.util.formatTimer
import com.lifelog.app.util.formatWeekdayShort
import com.lifelog.app.util.formatYearMonth
import com.lifelog.app.util.logsInRange
import com.lifelog.app.util.today
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class CalendarDayStat(val totalMs: Long, val dominantColor: Long)

@Composable
fun CalendarScreen(
    ui: AppUiState,
    onAddLogAt: (Long) -> Unit,
    onEditLog: (Long) -> Unit,
    onOpenActiveTimer: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val today = today()
    val now = ui.nowMs
    val active = ui.data.activeTimer
    var displayedYear by rememberSaveable { mutableIntStateOf(today.year) }
    var displayedMonth by rememberSaveable { mutableIntStateOf(today.monthValue) }
    var selectedEpochDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val displayed = YearMonth.of(displayedYear, displayedMonth)
    val currentMonth = YearMonth.from(today)
    val selectedDate = LocalDate.ofEpochDay(selectedEpochDay)
    val startDay = if (ui.settings.weekStartsMonday) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
    val statsByDay: Map<LocalDate, CalendarDayStat> = buildMap {
        val byDay = mutableMapOf<LocalDate, MutableMap<Long, Long>>()
        ui.data.logs.forEach { log ->
            val date = Instant.ofEpochMilli(log.startMs).atZone(zone).toLocalDate()
            val inner = byDay.getOrPut(date) { mutableMapOf() }
            inner[log.activityId] = (inner[log.activityId] ?: 0L) + log.durationMs.coerceAtLeast(0L)
        }
        if (active != null && active.tracksActivity) {
            val date = Instant.ofEpochMilli(active.sessionStartMs).atZone(zone).toLocalDate()
            val inner = byDay.getOrPut(date) { mutableMapOf() }
            inner[active.activityId] = (inner[active.activityId] ?: 0L) + active.elapsedMs(now)
        }
        byDay.forEach { (date, byActivity) ->
            val dominant = byActivity.maxByOrNull { it.value }?.key
            val color = ui.data.activities.firstOrNull { it.id == dominant }?.color ?: 0xFF2A9D8F
            put(date, CalendarDayStat(byActivity.values.sum(), color))
        }
    }
    val selectedRange = dayRange(selectedDate, zone)
    val selectedLogs = logsInRange(ui.data.logs, selectedRange).sortedByDescending { it.startMs }
    val activeOnSelected = active != null && Instant.ofEpochMilli(active.sessionStartMs).atZone(zone).toLocalDate() == selectedDate
    val selectedTotal = selectedLogs.sumOf { it.durationMs.coerceAtLeast(0L) } + if (activeOnSelected && active?.tracksActivity == true) active.elapsedMs(now) else 0L
    val activeActivity = active?.let { timer -> ui.data.activities.firstOrNull { it.id == timer.activityId } }

    fun moveMonth(delta: Int) {
        val target = displayed.plusMonths(delta.toLong())
        if (target > currentMonth) return
        displayedYear = target.year
        displayedMonth = target.monthValue
        val newSelected = when {
            target == currentMonth -> today
            else -> target.atDay(minOf(selectedDate.dayOfMonth, target.lengthOfMonth()))
        }
        selectedEpochDay = newSelected.toEpochDay()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            TopBar(
                title = "日历",
                subtitle = "每一天，都有迹可循",
                actions = { RoundIconButton(icon = Icons.Outlined.Settings, contentDescription = "设置", onClick = onOpenSettings, size = 38.dp) },
            )
        }

        item {
            LifeCard(contentPadding = 16.dp, shape = RoundedCornerShape(28.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        RoundIconButton(icon = Icons.Outlined.ChevronLeft, contentDescription = "上个月", onClick = { moveMonth(-1) }, size = 36.dp, iconSize = 19.dp)
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(formatYearMonth(displayed.atDay(1)), style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary)
                            if (displayed != currentMonth) {
                                Text("点击今天可快速返回", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                            } else {
                                Text("本月", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                            }
                        }
                        RoundIconButton(
                            icon = Icons.Outlined.ChevronRight,
                            contentDescription = "下个月",
                            onClick = { moveMonth(1) },
                            modifier = Modifier.alpha(if (displayed < currentMonth) 1f else 0.3f),
                            size = 36.dp,
                            iconSize = 19.dp,
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        val dayLabels = if (startDay == DayOfWeek.MONDAY) listOf("一", "二", "三", "四", "五", "六", "日") else listOf("日", "一", "二", "三", "四", "五", "六")
                        dayLabels.forEach { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (label == "六" || label == "日") MaterialTheme.colorScheme.secondary else lifeLogColors().textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    AnimatedContent(
                        targetState = displayed,
                        modifier = Modifier.fillMaxWidth(),
                        transitionSpec = {
                            val forward = targetState > initialState
                            val enter = fadeIn(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) +
                                slideInHorizontally(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) { width ->
                                    if (forward) width / 10 else -width / 10
                                }
                            val exit = fadeOut(tween(LifeLogMotion.FAST_MS, easing = LifeLogMotion.Easing)) +
                                slideOutHorizontally(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) { width ->
                                    if (forward) -width / 12 else width / 12
                                }
                            enter togetherWith exit
                        },
                        label = "calendarMonth",
                    ) { month ->
                        CalendarMonthGrid(
                            month = month,
                            startDay = startDay,
                            selectedDate = selectedDate,
                            today = today,
                            statsByDay = statsByDay,
                            onSelectDate = { selectedEpochDay = it.toEpochDay() },
                        )
                    }
                    if (displayed != currentMonth) {
                        Surface(
                            onClick = {
                                displayedYear = today.year
                                displayedMonth = today.monthValue
                                selectedEpochDay = today.toEpochDay()
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text("回到今天", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                        }
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(formatRelativeDay(selectedDate, today), style = MaterialTheme.typography.headlineSmall, color = lifeLogColors().textPrimary)
                    Text(
                        text = "${formatFullDay(selectedDate)}${if (selectedTotal > 0) " · ${formatDuration(selectedTotal)}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = lifeLogColors().textSecondary,
                    )
                }
                Surface(
                    onClick = { onAddLogAt(selectedDate.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Outlined.Add, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(17.dp))
                        Text("补记", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }

        if (activeOnSelected && active != null && activeActivity != null) {
            item {
                Surface(
                    onClick = onOpenActiveTimer,
                    shape = RoundedCornerShape(22.dp),
                    color = colorOf(activeActivity.color).copy(alpha = 0.13f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ActivityGlyph(activeActivity.icon, activeActivity.color, size = 40.dp)
                        Column(Modifier.weight(1f)) {
                            Text(activeActivity.name, style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
                            Text(if (active.paused) "已暂停" else "正在计时", style = MaterialTheme.typography.bodySmall, color = colorOf(activeActivity.color))
                        }
                        Text(
                            text = if (active.mode == com.lifelog.app.data.TimerMode.COUNTDOWN || active.mode == com.lifelog.app.data.TimerMode.POMODORO) formatTimer(active.remainingMs(now) ?: 0L) else formatTimer(active.elapsedMs(now)),
                            style = MaterialTheme.typography.titleMedium,
                            color = lifeLogColors().textPrimary,
                        )
                    }
                }
            }
        }

        val visibleLogs = selectedLogs.filter { log -> ui.data.activities.any { it.id == log.activityId } }
        if (visibleLogs.isEmpty() && !activeOnSelected) {
            item {
                EmptyState(
                    icon = Icons.Outlined.EventNote,
                    title = "这一天还没有记录",
                    body = "哪怕只有十分钟，也值得被记住。",
                    actionLabel = "补记一段时间",
                    onAction = { onAddLogAt(selectedDate.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()) },
                )
            }
        } else {
            items(visibleLogs, key = { it.id }) { log ->
                val activity = ui.data.activities.firstOrNull { it.id == log.activityId }
                if (activity != null) {
                    TimelineLogCard(
                        logStarter = log.startMs,
                        durationMs = log.durationMs,
                        activity = activity,
                        note = log.note,
                        moodKey = log.mood,
                        use24Hour = ui.settings.use24Hour,
                        onClick = { onEditLog(log.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarMonthGrid(
    month: YearMonth,
    startDay: DayOfWeek,
    selectedDate: LocalDate,
    today: LocalDate,
    statsByDay: Map<LocalDate, CalendarDayStat>,
    onSelectDate: (LocalDate) -> Unit,
) {
    val offset = (month.atDay(1).dayOfWeek.value - startDay.value + 7) % 7
    val cells: List<LocalDate?> = List(offset) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                week.forEach { date ->
                    if (date == null) {
                        Spacer(Modifier.weight(1f).height(48.dp))
                    } else {
                        CalendarDayCell(
                            date = date,
                            selected = date == selectedDate,
                            isToday = date == today,
                            stat = statsByDay[date],
                            onClick = { onSelectDate(date) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f).height(48.dp)) }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    selected: Boolean,
    isToday: Boolean,
    stat: CalendarDayStat?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.height(48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                .then(if (isToday && !selected) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    selected -> MaterialTheme.colorScheme.onPrimary
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> lifeLogColors().textPrimary
                },
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(
                    when {
                        stat == null -> Color.Transparent
                        selected -> MaterialTheme.colorScheme.primary
                        else -> colorOf(stat.dominantColor)
                    }
                ),
        )
    }
}
