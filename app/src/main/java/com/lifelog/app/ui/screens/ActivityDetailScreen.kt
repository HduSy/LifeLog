package com.lifelog.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifelog.app.data.ActiveTimer
import com.lifelog.app.data.Activity
import com.lifelog.app.data.GoalKind
import com.lifelog.app.data.GoalPeriod
import com.lifelog.app.data.LogEntry
import com.lifelog.app.data.Mood
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.EmptyState
import com.lifelog.app.ui.components.LabelPill
import com.lifelog.app.ui.components.LifeCard
import com.lifelog.app.ui.components.ProgressTrack
import com.lifelog.app.ui.components.RoundIconButton
import com.lifelog.app.ui.components.SegmentedOptions
import com.lifelog.app.ui.components.colorOf
import com.lifelog.app.ui.components.inkOn
import com.lifelog.app.ui.theme.isLifeLogDarkTheme
import com.lifelog.app.ui.theme.LifeLogMotion
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.util.PeriodRange
import com.lifelog.app.util.activeMsInRange
import com.lifelog.app.util.bestStreak
import com.lifelog.app.util.currentStreak
import com.lifelog.app.util.dateFromMillis
import com.lifelog.app.util.dayRange
import com.lifelog.app.util.formatClock
import com.lifelog.app.util.formatDuration
import com.lifelog.app.util.formatFullDay
import com.lifelog.app.util.formatMonthDay
import com.lifelog.app.util.formatRelativeDay
import com.lifelog.app.util.formatWeekdayShort
import com.lifelog.app.util.logsInRange
import com.lifelog.app.util.periodRange
import com.lifelog.app.util.progressForActivity
import com.lifelog.app.util.today
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private enum class ActivityDetailTab(val label: String) {
    OVERVIEW("概览"), INSIGHTS("洞察"), LOGS("日志")
}

@Composable
fun ActivityDetailScreen(
    ui: AppUiState,
    activityId: Long,
    onBack: () -> Unit,
    onEditActivity: () -> Unit,
    onOpenActions: () -> Unit,
    onEditLog: (Long) -> Unit,
    onAddLog: () -> Unit,
) {
    val activity = ui.data.activities.firstOrNull { it.id == activityId }
    BackHandler(onBack = onBack)
    if (activity == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Outlined.BarChart,
                title = "这个活动不存在了",
                body = "回到上一页再选一个活动吧。",
                actionLabel = "返回",
                onAction = onBack,
            )
        }
        return
    }

    var tabIndex by rememberSaveable(activityId) { mutableIntStateOf(0) }
    val tab = ActivityDetailTab.entries[tabIndex]
    val accent = colorOf(activity.color)
    val category = activity.categoryId?.let { id -> ui.data.categories.firstOrNull { it.id == id }?.name }
    val goalText = if (activity.hasGoal) {
        "${activity.goalPeriod.shortLabel}${if (activity.goalKind == GoalKind.TARGET) "目标" else "上限"} ${formatDuration(activity.goalMinutes * 60_000L)}"
    } else null
    val subtitle = listOfNotNull(category ?: "未分类", goalText).joinToString(" · ")
    val running = ui.data.activeTimer?.activityId == activity.id

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(
                    icon = Icons.Outlined.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                )
                Spacer(Modifier.weight(1f))
                RoundIconButton(
                    icon = Icons.Outlined.Edit,
                    contentDescription = "编辑活动",
                    onClick = onEditActivity,
                    size = 38.dp,
                    iconSize = 18.dp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ActivityGlyph(activity.icon, activity.color, size = 58.dp, iconSize = 29.dp, solid = true)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            activity.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = lifeLogColors().textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (running) LabelPill(text = "计时中", color = accent, background = accent.copy(alpha = 0.13f))
                    }
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = lifeLogColors().textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                RoundIconButton(
                    icon = Icons.Outlined.PlayArrow,
                    contentDescription = "开始计时",
                    onClick = onOpenActions,
                    size = 52.dp,
                    iconSize = 26.dp,
                    background = accent,
                    tint = inkOn(accent),
                )
            }

            Spacer(Modifier.height(16.dp))
            SegmentedOptions(
                options = ActivityDetailTab.entries.map { it.label },
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(12.dp))

        AnimatedContent(
            targetState = tab,
            modifier = Modifier.fillMaxWidth().weight(1f),
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                val enter = fadeIn(tween(LifeLogMotion.FAST_MS, easing = LifeLogMotion.Easing)) +
                    slideInHorizontally(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) { width ->
                        if (forward) width / 14 else -width / 14
                    }
                val exit = fadeOut(tween(100, easing = LifeLogMotion.Easing)) +
                    slideOutHorizontally(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) { width ->
                        if (forward) -width / 18 else width / 18
                    }
                enter togetherWith exit
            },
            label = "activityDetailTab",
        ) { targetTab ->
            when (targetTab) {
                ActivityDetailTab.OVERVIEW -> ActivityOverviewTab(ui = ui, activity = activity, accent = accent)
                ActivityDetailTab.INSIGHTS -> ActivityInsightsTab(ui = ui, activity = activity, accent = accent)
                ActivityDetailTab.LOGS -> ActivityLogsTab(ui = ui, activity = activity, onEditLog = onEditLog, onAddLog = onAddLog)
            }
        }
    }
}

@Composable
private fun ActivityOverviewTab(ui: AppUiState, activity: Activity, accent: Color) {
    val now = ui.nowMs
    val zone = ZoneId.systemDefault()
    val logs = ui.data.logs
    val active = ui.data.activeTimer
    val today = today(zone)
    val goal = progressForActivity(activity, logs, now, ui.settings.weekStartsMonday, active, zone)
    val goalAccent = if (goal?.kind == GoalKind.LIMIT && goal.rawRatio > 1f) MaterialTheme.colorScheme.error else accent
    val days = (6 downTo 0).map { offset ->
        val date = today.minusDays(offset.toLong())
        val range = dayRange(date, zone)
        ActivityBarData(
            label = formatWeekdayShort(date).removePrefix("周"),
            valueMs = activityMsInRange(activity.id, logs, active, now, range),
            date = date,
        )
    }
    val activeDays = activityActiveDays(activity.id, logs, active, now, zone)
    val total = activityMsInRange(activity.id, logs, active, now, PeriodRange(Long.MIN_VALUE, Long.MAX_VALUE))
    val bestDay = bestActivityDay(activity.id, logs, active, now, zone)
    val sessions = logs.count { it.activityId == activity.id }
    val streak = currentStreak(activity, logs, now, ui.settings.weekStartsMonday, active, zone)
    val best = bestStreak(activity, logs, zone)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (goal != null) {
            item {
                GoalCard(activity = activity, progress = goal, accent = goalAccent, streak = streak, bestStreak = best)
            }
        }

        item {
            LifeCard(contentPadding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("最近 7 天", style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary, modifier = Modifier.weight(1f))
                        LabelPill(text = formatDuration(days.sumOf { it.valueMs }))
                    }
                    if (days.all { it.valueMs <= 0L }) {
                        Text("这 7 天还没有记录到「${activity.name}」。", style = MaterialTheme.typography.bodyMedium, color = lifeLogColors().textSecondary)
                    } else {
                        ActivityBarChart(bars = days, accent = accent, modifier = Modifier.fillMaxWidth(), highlightDate = today)
                    }
                }
            }
        }

        item {
            LifeCard(contentPadding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("一致性", style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary)
                            Text("最近 16 周", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                        }
                        LabelPill(text = "活跃 $activeDays 天")
                    }
                    ActivityHeatmap(ui = ui, activity = activity, accent = accent)
                }
            }
        }

        item {
            LifeCard(contentPadding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("累计", style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary, modifier = Modifier.weight(1f))
                        LabelPill(text = "$sessions 条记录")
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        DetailStat("总计", formatDuration(total), Modifier.weight(1f))
                        DetailDivider()
                        DetailStat("日均", if (activeDays > 0) formatDuration(total / activeDays) else "0分钟", Modifier.weight(1f))
                        DetailDivider()
                        DetailStat("单日最长", formatDuration(bestDay), Modifier.weight(1f))
                    }
                    if (activity.goalPeriod != GoalPeriod.NONE && activity.goalKind == GoalKind.TARGET) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (streak > 0) LabelPill(text = "连续 $streak 天", color = accent, background = accent.copy(alpha = 0.13f))
                            if (best > 0) LabelPill(text = "最长 $best 天", color = lifeLogColors().textSecondary, background = lifeLogColors().softFill)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityInsightsTab(ui: AppUiState, activity: Activity, accent: Color) {
    val now = ui.nowMs
    val zone = ZoneId.systemDefault()
    val logs = ui.data.logs.filter { it.activityId == activity.id }
    val active = ui.data.activeTimer?.takeIf { it.activityId == activity.id }
    val logsForActivity = ui.data.logs
    val nowDate = today(zone)
    val firstDay = if (ui.settings.weekStartsMonday) DayOfWeek.MONDAY else DayOfWeek.SUNDAY

    val weekly = (7 downTo 0).map { offset ->
        val weekStart = nowDate.with(TemporalAdjusters.previousOrSame(firstDay)).minusWeeks(offset.toLong())
        val range = PeriodRange(
            weekStart.atStartOfDay(zone).toInstant().toEpochMilli(),
            weekStart.plusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        ActivityBarData(
            label = weekStart.format(DateTimeFormatter.ofPattern("M/d", Locale.US)),
            valueMs = activityMsInRange(activity.id, logsForActivity, active, now, range),
            date = weekStart,
        )
    }

    val weekday = listOf("一", "二", "三", "四", "五", "六", "日").mapIndexed { index, label ->
        val weekdayValue = DayOfWeek.of(index + 1)
        val total = logs.filter { log -> dateFromMillis(log.startMs, zone).dayOfWeek == weekdayValue }.sumOf { it.durationMs.coerceAtLeast(0L) } +
            if (active != null && active.tracksActivity && dateFromMillis(active.sessionStartMs, zone).dayOfWeek == weekdayValue) active.elapsedMs(now) else 0L
        ActivityBarData(label, total, nowDate)
    }

    val buckets = listOf("凌晨" to 0..5, "上午" to 6..11, "下午" to 12..17, "晚上" to 18..23)
    val timeOfDay = buckets.map { (label, hours) ->
        var total = 0L
        logs.forEach { log ->
            val hour = Instant.ofEpochMilli(log.startMs).atZone(zone).hour
            if (hour in hours) total += log.durationMs.coerceAtLeast(0L)
        }
        if (active != null && active.tracksActivity) {
            val hour = Instant.ofEpochMilli(active.sessionStartMs).atZone(zone).hour
            if (hour in hours) total += active.elapsedMs(now)
        }
        ActivityBarData(label, total, nowDate)
    }

    val moodTotals = Mood.entries.map { mood -> mood to logs.count { it.mood == mood.key } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            LifeCard(contentPadding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("最近 8 周", style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary, modifier = Modifier.weight(1f))
                        LabelPill(text = "共 ${formatDuration(weekly.sumOf { it.valueMs })}")
                    }
                    ActivityBarChart(bars = weekly, accent = accent, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            LifeCard(contentPadding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("一周里的节奏", style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary)
                    ActivityBarChart(bars = weekday, accent = accent, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            LifeCard(contentPadding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("一天的什么时候", style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary)
                    ActivityBarChart(bars = timeOfDay, accent = accent, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            LifeCard(contentPadding = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("心情", style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary, modifier = Modifier.weight(1f))
                        if (moodTotals.sumOf { it.second } > 0) LabelPill(text = "${moodTotals.sumOf { it.second }} 次")
                    }
                    if (moodTotals.all { it.second == 0 }) {
                        Text("还没有记录心情。在计时页点「心情」就可以记下来。", style = MaterialTheme.typography.bodyMedium, color = lifeLogColors().textSecondary)
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            moodTotals.forEach { (mood, count) ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(mood.emoji, style = MaterialTheme.typography.titleLarge, fontSize = 24.sp)
                                    Text(mood.label, style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary, maxLines = 1)
                                    Text("$count 次", style = MaterialTheme.typography.labelMedium, color = if (count > 0) accent else lifeLogColors().textSecondary)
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
private fun ActivityLogsTab(ui: AppUiState, activity: Activity, onEditLog: (Long) -> Unit, onAddLog: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val logs = ui.data.logs.filter { it.activityId == activity.id }.sortedByDescending { it.startMs }
    val groups = logs.groupBy { dateFromMillis(it.startMs, zone) }
    if (logs.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(20.dp)) {
            EmptyState(
                icon = Icons.Outlined.Add,
                title = "还没有「${activity.name}」的记录",
                body = "开始一次计时，或者补记一段已经过去的时间。",
                actionLabel = "补记一笔",
                onAction = onAddLog,
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("全部记录", style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary, modifier = Modifier.weight(1f))
                Surface(onClick = onAddLog, shape = CircleShape, color = lifeLogColors().softFill) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.Add, null, tint = lifeLogColors().textSecondary, modifier = Modifier.size(15.dp))
                        Text("补记", style = MaterialTheme.typography.labelMedium, color = lifeLogColors().textSecondary)
                    }
                }
            }
        }
        groups.forEach { (date, entries) ->
            item(key = "day-$date") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(formatRelativeDay(date), style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary, modifier = Modifier.weight(1f))
                    Text(formatDuration(entries.sumOf { it.durationMs.coerceAtLeast(0L) }), style = MaterialTheme.typography.labelLarge, color = colorOf(activity.color))
                }
            }
            items(entries, key = { it.id }) { log ->
                LifeCard(modifier = Modifier.animateItem(), onClick = { onEditLog(log.id) }, contentPadding = 14.dp, shape = RoundedCornerShape(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = buildString {
                                    append(formatClock(log.startMs, ui.settings.use24Hour))
                                    append(" – ")
                                    append(formatClock(log.endMs.coerceAtLeast(log.startMs + log.durationMs), ui.settings.use24Hour))
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = lifeLogColors().textPrimary,
                            )
                            if (log.note.isNotBlank() || log.mood.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Mood.fromKey(log.mood)?.let { mood ->
                                        LabelPill(text = "${mood.emoji} ${mood.label}", color = lifeLogColors().textSecondary, background = lifeLogColors().softFill)
                                    }
                                    if (log.note.isNotBlank()) {
                                        Text(log.note, style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        Text(formatDuration(log.durationMs), style = MaterialTheme.typography.labelLarge, color = colorOf(activity.color))
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalCard(activity: Activity, progress: com.lifelog.app.util.GoalProgress, accent: Color, streak: Int, bestStreak: Int) {
    val periodLabel = when (activity.goalPeriod) {
        GoalPeriod.DAILY -> "每天目标"
        GoalPeriod.WEEKLY -> "每周目标"
        GoalPeriod.MONTHLY -> "每月目标"
        GoalPeriod.NONE -> "目标"
    }
    val targetText = formatDuration(progress.targetMs)
    val status = when {
        progress.kind == GoalKind.TARGET && progress.achieved -> "已达成"
        progress.kind == GoalKind.LIMIT && progress.achieved -> "还在上限内"
        progress.kind == GoalKind.LIMIT -> "已超出 ${formatDuration((-progress.remainingMs).coerceAtLeast(0L))}"
        else -> "距离目标还差 ${formatDuration(progress.remainingMs.coerceAtLeast(0L))}"
    }
    LifeCard(contentPadding = 18.dp, shape = RoundedCornerShape(28.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(periodLabel, style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary)
                    Text("$targetText · $status", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                }
                GoalRing(ratio = progress.ratio, accent = accent, size = 66.dp)
            }
            ProgressTrack(ratio = if (activity.goalKind == GoalKind.LIMIT) progress.ratio else progress.ratio, color = accent, height = 8.dp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabelPill(
                    text = when (activity.goalKind) {
                        GoalKind.TARGET -> "目标"
                        GoalKind.LIMIT -> "上限"
                    },
                    color = lifeLogColors().textSecondary,
                    background = lifeLogColors().softFill,
                )
                if (activity.goalPeriod == GoalPeriod.DAILY && activity.goalKind == GoalKind.TARGET) {
                    if (streak > 0) LabelPill(text = "连续 $streak 天", color = accent, background = accent.copy(alpha = 0.13f))
                    if (bestStreak > streak) LabelPill(text = "最长 $bestStreak 天", color = lifeLogColors().textSecondary, background = lifeLogColors().softFill)
                }
            }
        }
    }
}

@Composable
private fun GoalRing(ratio: Float, accent: Color, size: androidx.compose.ui.unit.Dp) {
    val track = lifeLogColors().softFill
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 8.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (ratio > 0f) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * ratio.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Text("${(ratio.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = accent)
    }
}

@Composable
private fun DetailStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
    }
}

@Composable
private fun DetailDivider() {
    Box(Modifier.width(1.dp).height(34.dp).background(lifeLogColors().cardBorder))
}

private data class ActivityBarData(val label: String, val valueMs: Long, val date: LocalDate)

@Composable
private fun ActivityBarChart(
    bars: List<ActivityBarData>,
    accent: Color,
    modifier: Modifier = Modifier,
    highlightDate: LocalDate? = null,
) {
    val max = bars.maxOfOrNull { it.valueMs } ?: 0L
    Row(
        modifier = modifier.height(148.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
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
                            .fillMaxWidth(0.55f)
                            .fillMaxHeight(if (bar.valueMs > 0L) fraction.coerceAtLeast(0.05f) else 0.02f)
                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                            .background(
                                if (highlightDate != null && bar.date == highlightDate) accent
                                else accent.copy(alpha = if (bar.valueMs > 0L) 0.32f else 0.09f)
                            ),
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    text = bar.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (highlightDate != null && bar.date == highlightDate) accent else lifeLogColors().textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ActivityHeatmap(ui: AppUiState, activity: Activity, accent: Color) {
    val zone = ZoneId.systemDefault()
    val now = ui.nowMs
    val active = ui.data.activeTimer
    val today = today(zone)
    val firstDay = if (ui.settings.weekStartsMonday) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
    val weekStart = today.with(TemporalAdjusters.previousOrSame(firstDay))
    val startDate = weekStart.minusWeeks(15)
    val days = (0 until 112).map { offset ->
        val date = startDate.plusDays(offset.toLong())
        val range = dayRange(date, zone)
        date to activityMsInRange(activity.id, ui.data.logs, active, now, range)
    }.toMap()
    val max = days.values.maxOrNull() ?: 0L
    val targetMs = if (activity.goalPeriod == GoalPeriod.DAILY && activity.hasGoal) activity.goalMinutes * 60_000L else 0L

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            (0 until 4).forEach { part ->
                Box(modifier = Modifier.weight(1f)) {
                    Text(
                        "${startDate.plusWeeks(part * 4L).monthValue}月",
                        style = MaterialTheme.typography.labelSmall,
                        color = lifeLogColors().textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            (0 until 7).forEach { weekday ->
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                    (0 until 16).forEach { week ->
                        val date = startDate.plusDays((week * 7 + weekday).toLong())
                        val value = days[date] ?: 0L
                        val future = date > today
                        val ratio = when {
                            future -> 0f
                            targetMs > 0L -> (value.toFloat() / targetMs.toFloat()).coerceIn(0f, 1f)
                            max > 0L -> (value.toFloat() / max.toFloat()).coerceIn(0f, 1f)
                            else -> 0f
                        }
                        val color = when {
                            future -> lifeLogColors().softFill.copy(alpha = 0.3f)
                            value <= 0L -> lifeLogColors().softFill.copy(alpha = 0.55f)
                            else -> accent.copy(alpha = 0.2f + 0.8f * ratio)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(color),
                        )
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("少", style = MaterialTheme.typography.labelSmall, color = lifeLogColors().textSecondary)
            (1..4).forEach { step ->
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(accent.copy(alpha = 0.2f + step * 0.2f)))
            }
            Text("多", style = MaterialTheme.typography.labelSmall, color = lifeLogColors().textSecondary)
        }
    }
}

private fun activityMsInRange(
    activityId: Long,
    logs: List<LogEntry>,
    active: ActiveTimer?,
    nowMs: Long,
    range: PeriodRange,
): Long {
    val base = logsInRange(logs, range).filter { it.activityId == activityId }.sumOf { it.durationMs.coerceAtLeast(0L) }
    val live = if (active != null && active.activityId == activityId) activeMsInRange(active, nowMs, range) else 0L
    return base + live
}

private fun activityActiveDays(activityId: Long, logs: List<LogEntry>, active: ActiveTimer?, nowMs: Long, zone: ZoneId): Int {
    val dates = mutableSetOf<LocalDate>()
    logs.filter { it.activityId == activityId }.forEach { dates.add(dateFromMillis(it.startMs, zone)) }
    if (active != null && active.activityId == activityId && active.tracksActivity) {
        dates.add(dateFromMillis(active.sessionStartMs, zone))
    }
    if (dates.isEmpty()) return 0
    return dates.size
}

private fun bestActivityDay(activityId: Long, logs: List<LogEntry>, active: ActiveTimer?, nowMs: Long, zone: ZoneId): Long {
    val byDay = mutableMapOf<LocalDate, Long>()
    logs.filter { it.activityId == activityId }.forEach { log ->
        val date = dateFromMillis(log.startMs, zone)
        byDay[date] = (byDay[date] ?: 0L) + log.durationMs.coerceAtLeast(0L)
    }
    if (active != null && active.activityId == activityId && active.tracksActivity) {
        val date = dateFromMillis(active.sessionStartMs, zone)
        val range = dayRange(date, zone)
        byDay[date] = (byDay[date] ?: 0L) + activeMsInRange(active, nowMs, range)
    }
    return byDay.values.maxOrNull() ?: 0L
}
