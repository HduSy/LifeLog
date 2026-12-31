package com.lifelog.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifelog.app.data.Activity
import com.lifelog.app.data.Mood
import com.lifelog.app.data.GoalKind
import com.lifelog.app.data.TimerMode
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.EmptyState
import com.lifelog.app.ui.components.GoalBlock
import com.lifelog.app.ui.components.LabelPill
import com.lifelog.app.ui.components.LifeCard
import com.lifelog.app.ui.components.ProgressTrack
import com.lifelog.app.ui.components.RoundIconButton
import com.lifelog.app.ui.components.SectionHeader
import com.lifelog.app.ui.components.colorOf
import com.lifelog.app.ui.components.inkOn
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.util.activeMsInRange
import com.lifelog.app.util.dayRange
import com.lifelog.app.util.formatClock
import com.lifelog.app.util.formatDuration
import com.lifelog.app.util.formatGoalMinutes
import com.lifelog.app.util.formatTimer
import com.lifelog.app.util.logsInRange
import com.lifelog.app.util.progressForActivity
import com.lifelog.app.util.today
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@Composable
fun TodayScreen(
    ui: AppUiState,
    onOpenActivityActions: (Long) -> Unit,
    onOpenActiveTimer: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onAddLog: () -> Unit,
    onEditLog: (Long) -> Unit,
    onOpenActivities: () -> Unit,
) {
    val data = ui.data
    val now = ui.nowMs
    val today = today()
    val range = dayRange(today)
    val todayLogs = logsInRange(data.logs, range).sortedByDescending { it.startMs }
    val active = data.activeTimer
    val liveMs = activeMsInRange(active, now, range)
    val total = todayLogs.sumOf { it.durationMs.coerceAtLeast(0L) } + liveMs
    val liveActivity = active?.let { timer -> data.activities.firstOrNull { it.id == timer.activityId } }
    val goalActivities = data.activities.filter { !it.archived && it.goalPeriod == com.lifelog.app.data.GoalPeriod.DAILY && it.hasGoal }
    val goals = goalActivities.mapNotNull { activity -> progressForActivity(activity, data.logs, now, ui.settings.weekStartsMonday, active)?.let { activity to it } }
    val targetGoals = goals.filter { it.second.kind == GoalKind.TARGET }
    val limitGoals = goals.filter { it.second.kind == GoalKind.LIMIT }
    val reachedTargets = targetGoals.count { it.second.achieved }
    val quickActivities = data.activities.filter { !it.archived }.sortedBy { it.sortOrder }
    val hour = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour
    val greeting = when (hour) {
        in 5..11 -> "早上好"
        in 12..17 -> "下午好"
        else -> "晚上好"
    }
    val weekday = today.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.CHINA)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "LIFELOG",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 2.2.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(greeting, style = MaterialTheme.typography.headlineLarge, color = lifeLogColors().textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${today.monthValue}月${today.dayOfMonth}日 · $weekday",
                        style = MaterialTheme.typography.bodyMedium,
                        color = lifeLogColors().textSecondary,
                    )
                }
            }
        }

        item {
            TodayHeroCard(
                totalMs = total,
                sessions = todayLogs.size,
                reachedGoals = reachedTargets,
                totalGoals = targetGoals.size,
                hasActive = active != null,
                activePaused = active?.paused == true,
            )
        }

        if (active != null && liveActivity != null) {
            item {
                ActiveTimerCard(
                    activity = liveActivity,
                    elapsedMs = active.elapsedMs(now),
                    remainingMs = active.remainingMs(now),
                    paused = active.paused,
                    mode = active.mode,
                    isBreak = active.isPomodoroBreak,
                    onOpen = onOpenActiveTimer,
                    onPause = onPause,
                    onResume = onResume,
                    onFinish = onFinish,
                )
            }
        }

        item {
            SectionHeader(title = "开始一项活动", actionLabel = "管理", onAction = onOpenActivities)
        }
        if (quickActivities.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Add,
                    title = "先创建一项活动",
                    body = "比如阅读、运动，或者任何你想认真度过的时间。",
                    actionLabel = "去创建",
                    onAction = onOpenActivities,
                )
            }
        } else {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    items(quickActivities, key = { it.id }) { activity ->
                        StartActivityCard(
                            activity = activity,
                            isCurrent = active?.activityId == activity.id,
                            modifier = Modifier.animateItem(),
                            onClick = {
                                if (active?.activityId == activity.id) onOpenActiveTimer() else onOpenActivityActions(activity.id)
                            },
                        )
                    }
                }
            }
        }

        if (goals.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "今日目标",
                    actionLabel = when {
                        targetGoals.isEmpty() -> "上限 ${limitGoals.size} 项"
                        limitGoals.isNotEmpty() -> "$reachedTargets / ${targetGoals.size} 达成"
                        reachedTargets == targetGoals.size -> "全部达成"
                        else -> "$reachedTargets / ${targetGoals.size} 达成"
                    },
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    goals.forEach { (activity, progress) ->
                        LifeCard(onClick = { onOpenActivityActions(activity.id) }, contentPadding = 14.dp, shape = RoundedCornerShape(22.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                ActivityGlyph(activity.icon, activity.color, size = 42.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(activity.name, style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = when {
                                                progress.isLimit -> progress.limitStatus
                                                progress.overTarget -> progress.targetOverStatus
                                                progress.achieved -> "已达成"
                                                else -> formatDuration(progress.progressMs)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = when {
                                                progress.overLimit -> MaterialTheme.colorScheme.error
                                                progress.overTarget -> lifeLogColors().success
                                                progress.achieved -> colorOf(activity.color)
                                                else -> lifeLogColors().textSecondary
                                            },
                                        )
                                    }
                                    ProgressTrack(
                                        ratio = progress.displayRatio,
                                        color = when {
                                            progress.overLimit -> MaterialTheme.colorScheme.error
                                            progress.overTarget -> lifeLogColors().success
                                            else -> colorOf(activity.color)
                                        },
                                        height = 7.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "今日时间线", actionLabel = "手动补记", onAction = onAddLog)
        }
        if (todayLogs.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.EditCalendar,
                    title = "今天还是一张白纸",
                    body = "选一项活动开始计时，或者手动补记已经过去的时间。",
                    actionLabel = "补记一段时间",
                    onAction = onAddLog,
                )
            }
        } else {
            items(todayLogs, key = { it.id }) { log ->
                val activity = data.activities.firstOrNull { it.id == log.activityId }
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
private fun TodayHeroCard(totalMs: Long, sessions: Int, reachedGoals: Int, totalGoals: Int, hasActive: Boolean, activePaused: Boolean) {
    val cream = Color(0xFFFAF7EF)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1F4D3A), Color(0xFF2E6249)))),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 8.dp)
                .size(150.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f)),
        )
        Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Outlined.HourglassBottom, null, tint = cream.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
                    Text("今日已记录", style = MaterialTheme.typography.labelLarge, color = cream.copy(alpha = 0.78f))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hasActive) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(if (activePaused) Color(0xFFE7B25A) else Color(0xFFF4B860)))
                        Text(if (activePaused) "已暂停" else "计时中", style = MaterialTheme.typography.labelMedium, color = if (activePaused) Color(0xFFEBD8B4) else Color(0xFFF4D7A5))
                    } else {
                        Text("$sessions 条记录", style = MaterialTheme.typography.labelMedium, color = cream.copy(alpha = 0.66f))
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = formatDuration(totalMs),
                style = MaterialTheme.typography.displaySmall,
                color = cream,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("时间花在哪里，生活就在哪里。", style = MaterialTheme.typography.bodySmall, color = cream.copy(alpha = 0.66f), modifier = Modifier.weight(1f))
                if (totalGoals > 0) {
                    Text("目标 $reachedGoals/$totalGoals", style = MaterialTheme.typography.labelMedium, color = Color(0xFFF4D7A5))
                }
            }
            Spacer(Modifier.height(8.dp))
            ProgressTrack(
                ratio = if (totalGoals == 0) 0f else reachedGoals.toFloat() / totalGoals,
                color = Color(0xFFF4D7A5),
                track = Color.White.copy(alpha = 0.12f),
                height = 5.dp,
            )
        }
    }
}

@Composable
private fun ActiveTimerCard(
    activity: Activity,
    elapsedMs: Long,
    remainingMs: Long?,
    paused: Boolean,
    mode: TimerMode,
    isBreak: Boolean,
    onOpen: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
) {
    val color = colorOf(activity.color)
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = color.copy(alpha = 0.13f),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActivityGlyph(activity.icon, activity.color, size = 48.dp, solid = true)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(if (paused) Color(0xFFB8872C) else color))
                        Text(
                            when {
                                paused -> "已暂停"
                                isBreak -> "休息中"
                                mode == TimerMode.COUNTDOWN -> "倒计时中"
                                mode == TimerMode.POMODORO -> "番茄钟中"
                                else -> "正在计时"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = color,
                        )
                    }
                    Text(activity.name, style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    text = if (mode == TimerMode.COUNTDOWN || mode == TimerMode.POMODORO) formatTimer(remainingMs ?: 0L) else formatTimer(elapsedMs),
                    style = MaterialTheme.typography.titleLarge,
                    color = lifeLogColors().textPrimary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = onOpen,
                    shape = CircleShape,
                    color = lifeLogColors().card,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Timer, null, tint = color, modifier = Modifier.size(17.dp))
                        Text("查看计时", style = MaterialTheme.typography.labelLarge, color = lifeLogColors().textPrimary)
                    }
                }
                RoundIconButton(
                    icon = if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                    contentDescription = if (paused) "继续" else "暂停",
                    onClick = if (paused) onResume else onPause,
                    background = lifeLogColors().card,
                    tint = color,
                )
                RoundIconButton(
                    icon = Icons.Outlined.Stop,
                    contentDescription = "结束计时",
                    onClick = onFinish,
                    background = color,
                    tint = inkOn(color),
                )
            }
        }
    }
}

@Composable
private fun StartActivityCard(activity: Activity, isCurrent: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = colorOf(activity.color)
    Surface(
        onClick = onClick,
        modifier = modifier.width(138.dp),
        shape = RoundedCornerShape(24.dp),
        color = color.copy(alpha = 0.13f),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ActivityGlyph(activity.icon, activity.color, size = 44.dp, solid = true)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(activity.name, style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = if (activity.hasGoal) "${activity.goalPeriod.shortLabel} · ${formatGoalMinutes(activity.goalMinutes)}" else "开始一段专注",
                    style = MaterialTheme.typography.bodySmall,
                    color = lifeLogColors().textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(if (isCurrent) Icons.Outlined.Timer else Icons.Outlined.PlayArrow, null, tint = color, modifier = Modifier.size(15.dp))
                Text(if (isCurrent) "查看计时" else "开始", style = MaterialTheme.typography.labelMedium, color = color)
            }
        }
    }
}

@Composable
fun TimelineLogCard(
    logStarter: Long,
    durationMs: Long,
    activity: Activity,
    note: String,
    moodKey: String = "",
    use24Hour: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LifeCard(modifier = modifier, onClick = onClick, contentPadding = 13.dp, shape = RoundedCornerShape(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActivityGlyph(activity.icon, activity.color, size = 42.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(activity.name, style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = buildString {
                        Mood.fromKey(moodKey)?.let { append("${it.emoji} ") }
                        append(formatClock(logStarter, use24Hour))
                        if (note.isNotBlank()) append(" · ${note.trim()}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = lifeLogColors().textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatDuration(durationMs), style = MaterialTheme.typography.labelLarge, color = colorOf(activity.color))
                Text("编辑", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
            }
        }
    }
}
