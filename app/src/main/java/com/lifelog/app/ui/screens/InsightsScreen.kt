package com.lifelog.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lifelog.app.data.Activity
import com.lifelog.app.data.GoalPeriod
import com.lifelog.app.data.LogEntry
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.GoalBlock
import com.lifelog.app.ui.components.LabelPill
import com.lifelog.app.ui.components.LifeCard
import com.lifelog.app.ui.components.ProgressTrack
import com.lifelog.app.ui.components.RoundIconButton
import com.lifelog.app.ui.components.SectionHeader
import com.lifelog.app.ui.components.SegmentedOptions
import com.lifelog.app.ui.components.TopBar
import com.lifelog.app.ui.components.colorOf
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.util.PeriodRange
import com.lifelog.app.util.activeMsInRange
import com.lifelog.app.util.currentStreak
import com.lifelog.app.util.dayRange
import com.lifelog.app.util.formatDuration
import com.lifelog.app.util.formatFullDay
import com.lifelog.app.util.formatMonthDay
import com.lifelog.app.util.formatWeekdayShort
import com.lifelog.app.util.formatYearMonth
import com.lifelog.app.util.logsInRange
import com.lifelog.app.util.periodRange
import com.lifelog.app.util.calendarYearRange
import com.lifelog.app.util.progressForActivity
import com.lifelog.app.util.today
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

private enum class InsightPeriod(val label: String) {
    DAY("日"), WEEK("周"), MONTH("月"), YEAR("年");
}

private fun InsightPeriod.rangeFor(anchorMs: Long, weekStartsMonday: Boolean, zone: ZoneId): PeriodRange = when (this) {
    InsightPeriod.DAY -> periodRange(GoalPeriod.DAILY, anchorMs, weekStartsMonday, zone)!!
    InsightPeriod.WEEK -> periodRange(GoalPeriod.WEEKLY, anchorMs, weekStartsMonday, zone)!!
    InsightPeriod.MONTH -> periodRange(GoalPeriod.MONTHLY, anchorMs, weekStartsMonday, zone)!!
    InsightPeriod.YEAR -> calendarYearRange(anchorMs, zone)
}

private data class BarDatum(val label: String, val valueMs: Long, val highlight: Boolean)

@Composable
fun InsightsScreen(
    ui: AppUiState,
    onOpenSettings: () -> Unit,
    onOpenActivityActions: (Long) -> Unit,
    onOpenActivityDetail: (Long) -> Unit,
) {
    val now = ui.nowMs
    var periodIndex by rememberSaveable { mutableIntStateOf(1) }
    var anchorMs by rememberSaveable { mutableLongStateOf(now) }
    val period = InsightPeriod.entries[periodIndex]
    val zone = ZoneId.systemDefault()
    val currentRange = period.rangeFor(now, ui.settings.weekStartsMonday, zone)
    val range = period.rangeFor(anchorMs, ui.settings.weekStartsMonday, zone)
    val active = ui.data.activeTimer
    val periodLogs = logsInRange(ui.data.logs, range)
    val total = periodLogs.sumOf { it.durationMs.coerceAtLeast(0L) } + activeMsInRange(active, now, range)
    val sessions = periodLogs.size
    val startDate = java.time.Instant.ofEpochMilli(range.startMs).atZone(zone).toLocalDate()
    val endDate = java.time.Instant.ofEpochMilli(range.endMs).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(startDate, endDate).coerceAtLeast(1L)
    val today = today()
    val canGoNext = range.startMs < currentRange.startMs

    val totalsByActivity: Map<Long, Long> = buildMap {
        periodLogs.groupBy { it.activityId }.forEach { (id, entries) -> put(id, entries.sumOf { it.durationMs.coerceAtLeast(0L) }) }
        if (active != null && active.sessionStartMs >= range.startMs && active.sessionStartMs < range.endMs) {
            put(active.activityId, (get(active.activityId) ?: 0L) + activeMsInRange(active, now, range))
        }
    }
    val sortedTotals = totalsByActivity.entries.sortedByDescending { it.value }

    val bars: List<BarDatum> = when (period) {
        InsightPeriod.DAY -> (6 downTo 0).map { offset ->
            val date = startDate.minusDays(offset.toLong())
            BarDatum(formatWeekdayShort(date).removePrefix("周"), totalForDay(ui.data.logs, active, now, date), date == startDate)
        }
        InsightPeriod.WEEK -> (0L..6L).map { offset ->
            val date = startDate.plusDays(offset)
            BarDatum(formatWeekdayShort(date).removePrefix("周"), totalForDay(ui.data.logs, active, now, date), date == today)
        }
        InsightPeriod.MONTH -> {
            val monthDays = days.toInt()
            (0 until ceil(monthDays / 7.0).toInt()).map { index ->
                val from = startDate.plusDays(index * 7L)
                val to = minOf(startDate.plusDays(index * 7L + 6), endDate.minusDays(1))
                val bucketRange = PeriodRange(
                    from.atStartOfDay(zone).toInstant().toEpochMilli(),
                    to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
                )
                val sum = ui.data.logs.let { logs -> logsInRange(logs, bucketRange).sumOf { it.durationMs.coerceAtLeast(0L) } } +
                    if (active != null) activeMsInRange(active, now, bucketRange) else 0L
                BarDatum("${from.dayOfMonth}-${to.dayOfMonth}", sum, today in from..to && today.monthValue == from.monthValue)
            }
        }
        InsightPeriod.YEAR -> emptyList()
    }
    val chartAverage = if (bars.isEmpty()) 0L else bars.sumOf { it.valueMs } / bars.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            TopBar(
                title = "洞察",
                subtitle = "看见时间真正流向了哪里",
                actions = {
                    RoundIconButton(icon = Icons.Outlined.Settings, contentDescription = "设置", onClick = onOpenSettings, size = 38.dp)
                },
            )
        }
        item {
            SegmentedOptions(
                options = InsightPeriod.entries.map { it.label },
                selectedIndex = periodIndex,
                onSelect = {
                    periodIndex = it
                    anchorMs = System.currentTimeMillis()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                RoundIconButton(
                    icon = Icons.Outlined.ChevronLeft,
                    contentDescription = "上一段时间",
                    onClick = { anchorMs = range.startMs - 1L },
                    size = 38.dp,
                )
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(periodTitle(period, range, currentRange, now, ui.settings.weekStartsMonday), style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary, maxLines = 1)
                    Text(periodSubtitle(period, range, zone), style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary, maxLines = 1)
                }
                RoundIconButton(
                    icon = Icons.Outlined.ChevronRight,
                    contentDescription = "下一段时间",
                    onClick = { if (canGoNext) anchorMs = range.endMs },
                    modifier = Modifier.alpha(if (canGoNext) 1f else 0.3f),
                    size = 38.dp,
                )
            }
        }

        if (period != InsightPeriod.YEAR) {
        item {
            LifeCard(contentPadding = 20.dp, shape = RoundedCornerShape(28.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(contentAlignment = Alignment.Center) {
                        DonutChart(
                            totals = sortedTotals,
                            activities = ui.data.activities,
                            totalMs = total,
                            modifier = Modifier.size(204.dp),
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("总时长", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                            Text(formatDuration(total), style = MaterialTheme.typography.headlineMedium, color = lifeLogColors().textPrimary, textAlign = TextAlign.Center, maxLines = 1)
                            if (sessions > 0 || total > 0) {
                                Text("$sessions 条记录", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                            }
                        }
                    }
                    if (total <= 0L) {
                        Text("这段时间还没有记录", style = MaterialTheme.typography.bodyMedium, color = lifeLogColors().textSecondary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SummaryStat("记录", "$sessions 条", Modifier.weight(1f))
                        StatDivider()
                        SummaryStat(
                            label = if (period == InsightPeriod.DAY) "平均每段" else "日均",
                            value = if (period == InsightPeriod.DAY) formatDuration(if (sessions > 0) total / sessions else 0L) else formatDuration(total / days),
                            modifier = Modifier.weight(1f),
                        )
                        StatDivider()
                        SummaryStat(
                            label = if (period == InsightPeriod.DAY) "活动数" else "活跃天数",
                            value = if (period == InsightPeriod.DAY) "${sortedTotals.size} 项" else "${activeDays(periodLogs, range, zone)} 天",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item {
            LifeCard(contentPadding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(if (period == InsightPeriod.DAY) "近 7 天" else if (period == InsightPeriod.WEEK) "每日时长" else "每周分布", style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary, modifier = Modifier.weight(1f))
                        LabelPill(text = "日均 ${formatDuration(if (period == InsightPeriod.DAY) chartAverage else total / days)}")
                    }
                    BarChart(bars = bars, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        }

        if (period == InsightPeriod.YEAR) {
            item {
                YearInsights(
                    ui = ui,
                    range = range,
                    totalMs = total,
                    sessions = sessions,
                    activeDays = activeDays(periodLogs, range, zone),
                    sortedTotals = sortedTotals,
                    nowMs = now,
                    onOpenActivityDetail = onOpenActivityDetail,
                )
            }
        }

        if (period != InsightPeriod.YEAR && sortedTotals.isNotEmpty()) {
            item {
                SectionHeader(title = "活动分布")
            }
            item {
                LifeCard(contentPadding = 18.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
                        sortedTotals.forEach { (activityId, value) ->
                            val activity = ui.data.activities.firstOrNull { it.id == activityId } ?: return@forEach
                            val share = if (total > 0L) value.toFloat() / total.toFloat() else 0f
                            Column(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpenActivityDetail(activityId) },
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ActivityGlyph(activity.icon, activity.color, size = 34.dp, iconSize = 18.dp)
                                    Text(activity.name, style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(formatDuration(value), style = MaterialTheme.typography.labelLarge, color = colorOf(activity.color))
                                    Text("${(share * 100f).toInt()}%", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary, modifier = Modifier.width(38.dp), textAlign = TextAlign.End)
                                }
                                ProgressTrack(ratio = share, color = colorOf(activity.color), height = 6.dp)
                            }
                        }
                    }
                }
            }
        }

        val goalActivities = ui.data.activities.filter { !it.archived && it.hasGoal }.sortedBy { it.sortOrder }.take(4)
        if (goalActivities.isNotEmpty()) {
            item {
                SectionHeader(title = "当前目标")
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    goalActivities.forEach { activity ->
                        val progress = progressForActivity(activity, ui.data.logs, now, ui.settings.weekStartsMonday, active)
                        if (progress != null) {
                            LifeCard(onClick = { onOpenActivityActions(activity.id) }, contentPadding = 15.dp, shape = RoundedCornerShape(22.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    ActivityGlyph(activity.icon, activity.color, size = 42.dp)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Text(activity.name, style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        GoalBlock(activity = activity, progress = progress)
                                        val streak = currentStreak(activity, ui.data.logs, now, ui.settings.weekStartsMonday, active)
                                        if (streak > 0) {
                                            LabelPill(text = "连续 $streak 天", color = colorOf(activity.color), background = colorOf(activity.color).copy(alpha = 0.13f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary, maxLines = 1)
    }
}

@Composable
private fun StatDivider() {
    Box(Modifier.width(1.dp).height(28.dp).background(lifeLogColors().cardBorder))
}

@Composable
private fun DonutChart(totals: List<Map.Entry<Long, Long>>, activities: List<Activity>, totalMs: Long, modifier: Modifier = Modifier) {
    val track = lifeLogColors().softFill
    val colors = totals.map { (id, _) -> Color(activities.firstOrNull { it.id == id }?.color ?: 0xFF2A9D8F) }
    Canvas(modifier = modifier) {
        val stroke = 22.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(color = track, startAngle = -90f, sweepAngle = 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(width = stroke, cap = StrokeCap.Butt))
        if (totalMs > 0L) {
            var startAngle = -90f
            totals.forEachIndexed { index, entry ->
                val sweep = 360f * entry.value.toFloat() / totalMs.toFloat()
                val gap = if (totals.size > 1) 2f else 0f
                drawArc(
                    color = colors[index],
                    startAngle = startAngle + gap / 2f,
                    sweepAngle = (sweep - gap).coerceAtLeast(0f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt),
                )
                startAngle += sweep
            }
        }
    }
}

@Composable
private fun BarChart(bars: List<BarDatum>, modifier: Modifier = Modifier) {
    val max = bars.maxOfOrNull { it.valueMs } ?: 0L
    Row(
        modifier = modifier.height(142.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        bars.forEach { bar ->
            val fraction = if (max <= 0L) 0f else (bar.valueMs.toFloat() / max.toFloat()).coerceIn(0f, 1f)
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.56f)
                            .fillMaxHeight(if (bar.valueMs > 0L) fraction.coerceAtLeast(0.04f) else 0.018f)
                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                            .background(
                                if (bar.highlight) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.primary.copy(alpha = if (bar.valueMs > 0L) 0.28f else 0.08f)
                            ),
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    text = bar.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bar.highlight) MaterialTheme.colorScheme.primary else lifeLogColors().textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun totalForDay(logs: List<LogEntry>, active: com.lifelog.app.data.ActiveTimer?, now: Long, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long {
    val range = dayRange(date, zone)
    return logsInRange(logs, range).sumOf { it.durationMs.coerceAtLeast(0L) } + activeMsInRange(active, now, range)
}

private fun activeDays(logs: List<LogEntry>, range: PeriodRange, zone: ZoneId): Int {
    return logsInRange(logs, range).map { java.time.Instant.ofEpochMilli(it.startMs).atZone(zone).toLocalDate() }.distinct().size
}

private fun periodTitle(period: InsightPeriod, range: PeriodRange, currentRange: PeriodRange, now: Long, weekStartsMonday: Boolean): String {
    val zone = ZoneId.systemDefault()
    val date = java.time.Instant.ofEpochMilli(range.startMs).atZone(zone).toLocalDate()
    val currentStart = java.time.Instant.ofEpochMilli(currentRange.startMs).atZone(zone).toLocalDate()
    return when (period) {
        InsightPeriod.DAY -> when {
            date == currentStart -> "今天"
            date == currentStart.minusDays(1) -> "昨天"
            else -> formatMonthDay(date)
        }
        InsightPeriod.WEEK -> when {
            range.startMs == currentRange.startMs -> "本周"
            range.endMs == currentRange.startMs -> "上周"
            else -> formatMonthDay(date) + "那周"
        }
        InsightPeriod.MONTH -> when {
            date == currentStart -> "本月"
            date == currentStart.minusMonths(1) -> "上月"
            else -> formatYearMonth(date)
        }
        InsightPeriod.YEAR -> if (date.year == currentStart.year) "今年" else "${date.year}年"
    }
}

private fun periodSubtitle(period: InsightPeriod, range: PeriodRange, zone: ZoneId): String {
    val start = java.time.Instant.ofEpochMilli(range.startMs).atZone(zone).toLocalDate()
    val end = java.time.Instant.ofEpochMilli(range.endMs).atZone(zone).toLocalDate().minusDays(1)
    return when (period) {
        InsightPeriod.DAY -> formatFullDay(start)
        InsightPeriod.WEEK -> "${formatMonthDay(start)} – ${formatMonthDay(end)}"
        InsightPeriod.MONTH -> formatYearMonth(start)
        InsightPeriod.YEAR -> "1月 – 12月"
    }
}
