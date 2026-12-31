package com.lifelog.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lifelog.app.data.Activity
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.LabelPill
import com.lifelog.app.ui.components.LifeCard
import com.lifelog.app.ui.components.ProgressTrack
import com.lifelog.app.ui.components.colorOf
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.ui.theme.isLifeLogDarkTheme
import com.lifelog.app.ui.theme.LifeLogMotion
import com.lifelog.app.util.HourBucket
import com.lifelog.app.util.PeriodRange
import com.lifelog.app.util.activityTotalsIncludingActive
import com.lifelog.app.util.calendarMonthRange
import com.lifelog.app.util.formatDuration
import com.lifelog.app.util.hourOfDayBuckets
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private enum class YearChart(val title: String, val icon: ImageVector) {
    DISTRIBUTION("活动时间分布", Icons.Outlined.PieChart),
    MONTHS("每月合计", Icons.Outlined.BarChart),
    RING("圆环", Icons.Outlined.DonutLarge),
    HOURS("时段", Icons.Outlined.Schedule),
}

private data class YearMonthBucket(
    val month: Int,
    val totalMs: Long,
    val byActivity: Map<Long, Long>,
)

@Composable
internal fun YearInsights(
    ui: AppUiState,
    range: PeriodRange,
    totalMs: Long,
    sessions: Int,
    activeDays: Int,
    sortedTotals: List<Map.Entry<Long, Long>>,
    nowMs: Long,
    onOpenActivityDetail: (Long) -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val active = ui.data.activeTimer
    val year = Instant.ofEpochMilli(range.startMs).atZone(zone).year
    val nowZoned = Instant.ofEpochMilli(nowMs).atZone(zone)
    val currentYear = nowZoned.year

    var chartIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedActivityId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedMonth by rememberSaveable { mutableIntStateOf(nowZoned.monthValue) }
    var selectedHour by rememberSaveable { mutableIntStateOf(nowZoned.hour) }

    val months = (1..12).map { month ->
        val monthRange = calendarMonthRange(year, month, zone)
        val byActivity = activityTotalsIncludingActive(ui.data.logs, active, nowMs, monthRange)
        YearMonthBucket(month, byActivity.values.sum(), byActivity)
    }
    val hours = hourOfDayBuckets(ui.data.logs, active, nowMs, range, zone)
    val activeMonth = selectedMonth.coerceIn(1, 12)
    val activeHour = selectedHour.coerceIn(0, 23)
    val activeActivityId = selectedActivityId?.takeIf { id -> sortedTotals.any { it.key == id } }
        ?: sortedTotals.firstOrNull()?.key
    val chart = YearChart.entries[chartIndex.coerceIn(0, YearChart.entries.lastIndex)]

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        YearSummaryCard(
            year = year,
            isCurrentYear = year == currentYear,
            totalMs = totalMs,
            sessions = sessions,
            activeDays = activeDays,
            activeMonths = months.count { it.totalMs > 0L },
        )
        YearChartCard(
            chart = chart,
            chartIndex = chartIndex,
            months = months,
            hours = hours,
            totalMs = totalMs,
            year = year,
            isCurrentYear = year == currentYear,
            sortedTotals = sortedTotals,
            activities = ui.data.activities,
            selectedActivityId = activeActivityId,
            selectedMonth = activeMonth,
            selectedHour = activeHour,
            use24Hour = ui.settings.use24Hour,
            onChartChange = { chartIndex = it },
            onSelectActivity = { selectedActivityId = it },
            onSelectMonth = { selectedMonth = it },
            onSelectHour = { selectedHour = it },
        )
        YearDetailCard(
            chart = chart,
            months = months,
            hours = hours,
            sortedTotals = sortedTotals,
            totalMs = totalMs,
            year = year,
            selectedActivityId = activeActivityId,
            selectedMonth = activeMonth,
            selectedHour = activeHour,
            use24Hour = ui.settings.use24Hour,
            activities = ui.data.activities,
            onOpenActivityDetail = onOpenActivityDetail,
        )
    }
}

@Composable
private fun YearSummaryCard(
    year: Int,
    isCurrentYear: Boolean,
    totalMs: Long,
    sessions: Int,
    activeDays: Int,
    activeMonths: Int,
) {
    LifeCard(contentPadding = 20.dp, shape = RoundedCornerShape(28.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        if (isCurrentYear) "今年" else "${year}年",
                        style = MaterialTheme.typography.bodySmall,
                        color = lifeLogColors().textSecondary,
                    )
                    Text(
                        formatDuration(totalMs),
                        style = MaterialTheme.typography.headlineMedium,
                        color = lifeLogColors().textPrimary,
                        maxLines = 1,
                    )
                }
                LabelPill(text = "年度总览")
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                YearStat(label = "记录", value = "${sessions} 条", modifier = Modifier.weight(1f))
                YearStatDivider()
                YearStat(label = "活跃天数", value = "${activeDays} 天", modifier = Modifier.weight(1f))
                YearStatDivider()
                YearStat(label = "有记录月份", value = "${activeMonths} 个月", modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun YearStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary, maxLines = 1)
    }
}

@Composable
private fun YearStatDivider() {
    Box(Modifier.width(1.dp).height(28.dp).background(lifeLogColors().cardBorder))
}

@Composable
private fun YearChartCard(
    chart: YearChart,
    chartIndex: Int,
    months: List<YearMonthBucket>,
    hours: List<HourBucket>,
    totalMs: Long,
    year: Int,
    isCurrentYear: Boolean,
    sortedTotals: List<Map.Entry<Long, Long>>,
    activities: List<Activity>,
    selectedActivityId: Long?,
    selectedMonth: Int,
    selectedHour: Int,
    use24Hour: Boolean,
    onChartChange: (Int) -> Unit,
    onSelectActivity: (Long) -> Unit,
    onSelectMonth: (Int) -> Unit,
    onSelectHour: (Int) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    LifeCard(contentPadding = 18.dp) {
        Column(
            modifier = Modifier.chartSwipe(
                chartIndex = chartIndex,
                onSwipeNext = { if (chartIndex < YearChart.entries.lastIndex) onChartChange(chartIndex + 1) },
                onSwipePrevious = { if (chartIndex > 0) onChartChange(chartIndex - 1) },
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button) { menuExpanded = true }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(chart.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            chart.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = lifeLogColors().textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, tint = lifeLogColors().textSecondary, modifier = Modifier.size(19.dp))
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        YearChart.entries.forEachIndexed { index, type ->
                            DropdownMenuItem(
                                text = { Text(type.title) },
                                leadingIcon = { Icon(type.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    onChartChange(index)
                                    menuExpanded = false
                                },
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    YearChart.entries.forEachIndexed { index, type ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .semantics { contentDescription = "切换到${type.title}" }
                                .clickable(role = Role.Button) { onChartChange(index) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (index == chartIndex) 18.dp else 6.dp)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (index == chartIndex) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.23f)
                                    ),
                            )
                        }
                    }
                }
            }
            AnimatedContent(
                targetState = chart,
                modifier = Modifier.fillMaxWidth().height(296.dp),
                transitionSpec = {
                    val enter = fadeIn(tween(LifeLogMotion.FAST_MS, easing = LifeLogMotion.Easing)) +
                        scaleIn(
                            animationSpec = tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing),
                            initialScale = 0.975f,
                        )
                    val exit = fadeOut(tween(100, easing = LifeLogMotion.Easing)) +
                        scaleOut(
                            animationSpec = tween(LifeLogMotion.FAST_MS, easing = LifeLogMotion.Easing),
                            targetScale = 1.01f,
                        )
                    enter togetherWith exit
                },
                label = "yearChart",
            ) { targetChart ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    when (targetChart) {
                        YearChart.DISTRIBUTION -> YearDistributionChart(
                            totals = sortedTotals,
                            activities = activities,
                            totalMs = totalMs,
                            selectedActivityId = selectedActivityId,
                            onSelectActivity = onSelectActivity,
                        )
                        YearChart.MONTHS -> YearMonthBars(
                            months = months,
                            activities = activities,
                            selectedMonth = selectedMonth,
                            year = year,
                            onSelectMonth = onSelectMonth,
                        )
                        YearChart.RING -> YearRingChart(
                            months = months,
                            activities = activities,
                            selectedMonth = selectedMonth,
                            onSelectMonth = onSelectMonth,
                        )
                        YearChart.HOURS -> YearHourClock(
                            hours = hours,
                            totalMs = totalMs,
                            selectedHour = selectedHour,
                            year = year,
                            isCurrentYear = isCurrentYear,
                            use24Hour = use24Hour,
                            activities = activities,
                            onSelectHour = onSelectHour,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Swipes are observed at the Initial pass so a chart's own tap detector cannot
 * swallow a horizontal drag. Taps and vertical scrolling are left alone.
 */
private fun Modifier.chartSwipe(
    chartIndex: Int,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
): Modifier = pointerInput(chartIndex) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var totalX = 0f
        var totalY = 0f
        var dragging = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            totalX += change.positionChange().x
            totalY += change.positionChange().y
            if (!dragging && abs(totalX) > 56.dp.toPx() && abs(totalX) > abs(totalY)) {
                dragging = true
            }
            if (dragging) change.consume()
        }
        if (dragging) {
            if (totalX < 0f) onSwipeNext() else onSwipePrevious()
        }
    }
}

@Composable
private fun YearDetailCard(
    chart: YearChart,
    months: List<YearMonthBucket>,
    hours: List<HourBucket>,
    sortedTotals: List<Map.Entry<Long, Long>>,
    totalMs: Long,
    year: Int,
    selectedActivityId: Long?,
    selectedMonth: Int,
    selectedHour: Int,
    use24Hour: Boolean,
    activities: List<Activity>,
    onOpenActivityDetail: (Long) -> Unit,
) {
    val month = months.getOrNull(selectedMonth - 1)
    val hour = hours.getOrNull(selectedHour)
    val monthEntries = month?.byActivity?.entries?.sortedByDescending { it.value }.orEmpty()
    val hourEntries = hour?.byActivity?.entries?.sortedByDescending { it.value }.orEmpty()
    val entries: List<Map.Entry<Long, Long>> = when (chart) {
        YearChart.DISTRIBUTION -> sortedTotals
        YearChart.MONTHS, YearChart.RING -> monthEntries
        YearChart.HOURS -> hourEntries
    }
    val detailTotal = when (chart) {
        YearChart.DISTRIBUTION -> totalMs
        YearChart.MONTHS, YearChart.RING -> month?.totalMs ?: 0L
        YearChart.HOURS -> hour?.totalMs ?: 0L
    }
    val title = when (chart) {
        YearChart.DISTRIBUTION -> "活动明细"
        YearChart.MONTHS, YearChart.RING -> "${year}年${selectedMonth}月"
        YearChart.HOURS -> formatHourRange(selectedHour, use24Hour)
    }
    val unselectedVeil = if (isLifeLogDarkTheme()) 0.16f else 0.48f
    LifeCard(contentPadding = 18.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    color = lifeLogColors().textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                LabelPill(text = formatDuration(detailTotal))
            }
            if (entries.isEmpty()) {
                Text("这段时间还没有记录", style = MaterialTheme.typography.bodyMedium, color = lifeLogColors().textSecondary)
            } else {
                entries.forEach { entry ->
                    val activity = activities.firstOrNull { it.id == entry.key } ?: return@forEach
                    val share = if (detailTotal > 0L) entry.value.toFloat() / detailTotal.toFloat() else 0f
                    val isSelected = chart == YearChart.DISTRIBUTION && entry.key == selectedActivityId
                    val isUnselected = chart == YearChart.DISTRIBUTION && selectedActivityId != null && !isSelected
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenActivityDetail(activity.id) }
                            .then(
                                if (isUnselected) {
                                    Modifier.drawWithContent {
                                        drawContent()
                                        drawRect(Color.White.copy(alpha = unselectedVeil))
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ActivityGlyph(activity.icon, activity.color, size = 34.dp, iconSize = 18.dp)
                            Text(activity.name, style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatDuration(entry.value), style = MaterialTheme.typography.labelLarge, color = colorOf(activity.color))
                            Text("${(share * 100f).toInt()}%", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary, modifier = Modifier.width(38.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                        ProgressTrack(ratio = share, color = colorOf(activity.color), height = 8.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun YearDistributionChart(
    totals: List<Map.Entry<Long, Long>>,
    activities: List<Activity>,
    totalMs: Long,
    selectedActivityId: Long?,
    onSelectActivity: (Long) -> Unit,
) {
    val softFill = lifeLogColors().softFill
    val selectedEntry = totals.firstOrNull { it.key == selectedActivityId } ?: totals.firstOrNull()
    val selectedActivity = activities.firstOrNull { it.id == selectedEntry?.key }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(236.dp), contentAlignment = Alignment.Center) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = "活动时间分布图，点按扇区切换活动" }
                    .pointerInput(totals, totalMs) {
                        detectTapGestures { offset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val dx = offset.x - center.x
                            val dy = offset.y - center.y
                            val radius = minOf(size.width, size.height) * 0.34f
                            if (hypot(dx, dy) < radius || totalMs <= 0L) return@detectTapGestures
                            val angle = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI) + 90.0 + 360.0) % 360.0
                            var start = 0f
                            totals.forEach { entry ->
                                val sweep = 360f * entry.value.toFloat() / totalMs.toFloat()
                                if (angle >= start && angle < start + sweep) {
                                    onSelectActivity(entry.key)
                                    return@detectTapGestures
                                }
                                start += sweep
                            }
                        }
                    },
            ) {
                val stroke = 22.dp.toPx()
                val inset = stroke / 2f
                val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = softFill,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt),
                )
                if (totalMs > 0L) {
                    var startAngle = -90f
                    totals.forEach { entry ->
                        val sweep = 360f * entry.value.toFloat() / totalMs.toFloat()
                        val gap = if (totals.size > 1) 2f else 0f
                        val activity = activities.firstOrNull { it.id == entry.key }
                        val base = colorOf(activity?.color ?: 0xFF2A9D8F)
                        val selected = entry.key == selectedEntry?.key
                        drawArc(
                            color = base.copy(alpha = if (selected) 1f else 0.35f),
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
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (selectedEntry != null && selectedActivity != null && totalMs > 0L) {
                    Text(selectedActivity.name, style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatDuration(selectedEntry.value), style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary, maxLines = 1)
                    Text("已追踪时间的 ${(selectedEntry.value.toFloat() / totalMs.toFloat() * 100f).toInt()}%", style = MaterialTheme.typography.labelSmall, color = lifeLogColors().textSecondary, maxLines = 1)
                } else {
                    Text("总时长", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                    Text(formatDuration(totalMs), style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun YearMonthBars(
    months: List<YearMonthBucket>,
    activities: List<Activity>,
    selectedMonth: Int,
    year: Int,
    onSelectMonth: (Int) -> Unit,
) {
    val maxMs = months.maxOfOrNull { it.totalMs } ?: 0L
    val selected = months.getOrNull(selectedMonth - 1)
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            LabelPill(text = "${year}年${selectedMonth}月 · ${formatDuration(selected?.totalMs ?: 0L)}")
        }
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            months.forEach { month ->
                val fraction = if (maxMs <= 0L) 0f else (month.totalMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                val dominant = dominantActivity(month.byActivity, activities)
                val barColor = dominant?.let { colorOf(it.color) } ?: MaterialTheme.colorScheme.primary
                val showLabel = month.month == 1 || month.month == 4 || month.month == 7 || month.month == 10 || month.month == selectedMonth
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics { contentDescription = "选择${month.month}月" }
                        .clickable(role = Role.Button) { onSelectMonth(month.month) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.58f)
                                .fillMaxHeight(if (month.totalMs > 0L) fraction.coerceAtLeast(0.035f) else 0.018f)
                                .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                .background(
                                    if (month.month == selectedMonth) barColor
                                    else if (month.totalMs > 0L) barColor.copy(alpha = 0.30f)
                                    else lifeLogColors().softFill
                                ),
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        if (showLabel) "${month.month}月" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (month.month == selectedMonth) MaterialTheme.colorScheme.primary else lifeLogColors().textSecondary,
                        maxLines = 1,
                        modifier = Modifier.height(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun YearRingChart(
    months: List<YearMonthBucket>,
    activities: List<Activity>,
    selectedMonth: Int,
    onSelectMonth: (Int) -> Unit,
) {
    val softFill = lifeLogColors().softFill
    val primary = MaterialTheme.colorScheme.primary
    val maxMs = months.maxOfOrNull { it.totalMs } ?: 0L
    val selected = months.getOrNull(selectedMonth - 1)
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = if (maxWidth < maxHeight) maxWidth else maxHeight
        val outerRadius = side / 2 - 26.dp
        val innerRadius = outerRadius * 0.48f
        val labelRadius = side / 2 - 16.dp
        Box(modifier = Modifier.size(side), contentAlignment = Alignment.Center) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = "圆环图，点按月份切换" }
                    .pointerInput(months, maxMs) {
                    detectTapGestures { offset ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dx = offset.x - center.x
                        val dy = offset.y - center.y
                        if (hypot(dx, dy) < minOf(size.width, size.height) * 0.16f) return@detectTapGestures
                        val angle = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI) + 90.0 + 360.0) % 360.0
                        val index = (angle / 30.0).toInt().coerceIn(0, 11)
                        onSelectMonth(if (index == 0) 12 else index)
                    }
                },
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val innerPx = innerRadius.toPx()
                val outerPx = outerRadius.toPx()
                drawCircle(
                    color = softFill,
                    radius = innerPx,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
                if (maxMs > 0L) {
                    months.forEach { month ->
                        if (month.totalMs <= 0L) return@forEach
                        val fraction = (month.totalMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                        val centerAngle = if (month.month == 12) -90f else -90f + month.month * 30f
                        val startAngle = centerAngle - 14f
                        val sweep = 28f
                        val outer = outerPx
                        val inner = innerPx
                        fun point(angle: Float, radius: Float): Offset {
                            val rad = angle * PI.toFloat() / 180f
                            return Offset(center.x + cos(rad) * radius, center.y + sin(rad) * radius)
                        }
                        val a = point(startAngle, inner)
                        val b = point(startAngle, inner + (outer - inner) * fraction)
                        val c = point(startAngle + sweep, inner + (outer - inner) * fraction)
                        val d = point(startAngle + sweep, inner)
                        val dominant = dominantActivity(month.byActivity, activities)
                        val color = dominant?.let { colorOf(it.color) } ?: primary
                        val path = Path().apply {
                            moveTo(a.x, a.y)
                            lineTo(b.x, b.y)
                            arcTo(
                                Rect(center.x - inner - (outer - inner) * fraction, center.y - inner - (outer - inner) * fraction, center.x + inner + (outer - inner) * fraction, center.y + inner + (outer - inner) * fraction),
                                startAngle,
                                sweep,
                                false,
                            )
                            lineTo(d.x, d.y)
                            arcTo(Rect(center.x - inner, center.y - inner, center.x + inner, center.y + inner), startAngle + sweep, -sweep, false)
                            close()
                        }
                        drawPath(path, color.copy(alpha = if (month.month == selectedMonth) 1f else 0.32f))
                    }
                }
            }
            months.forEach { month ->
                val angle = if (month.month == 12) 0f else month.month * 30f
                val rad = Math.toRadians((angle - 90f).toDouble())
                Text(
                    "${month.month}月",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(
                            x = labelRadius * cos(rad).toFloat(),
                            y = labelRadius * sin(rad).toFloat(),
                        ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (month.month == selectedMonth) MaterialTheme.colorScheme.primary else lifeLogColors().textSecondary,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${selectedMonth}月", style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary)
                Text(formatDuration(selected?.totalMs ?: 0L), style = MaterialTheme.typography.labelSmall, color = lifeLogColors().textSecondary)
            }
        }
    }
}

@Composable
private fun YearHourClock(
    hours: List<HourBucket>,
    totalMs: Long,
    selectedHour: Int,
    year: Int,
    isCurrentYear: Boolean,
    use24Hour: Boolean,
    activities: List<Activity>,
    onSelectHour: (Int) -> Unit,
) {
    val softFill = lifeLogColors().softFill
    val primary = MaterialTheme.colorScheme.primary
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = if (maxWidth < maxHeight) maxWidth else maxHeight
        val display = side - 38.dp
        Box(modifier = Modifier.size(side), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.size(display), contentAlignment = Alignment.Center) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = "时段图，点按小时切换" }
                        .pointerInput(selectedHour, hours) {
                        detectTapGestures { offset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val dx = offset.x - center.x
                            val dy = offset.y - center.y
                            if (hypot(dx, dy) < minOf(size.width, size.height) * 0.18f) return@detectTapGestures
                            val angle = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI) + 90.0 + 360.0) % 360.0
                            onSelectHour((angle / 15.0).toInt().coerceIn(0, 23))
                        }
                    },
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerPx = minOf(size.width, size.height) / 2f - 18.dp.toPx()
                    val innerPx = outerPx * 0.62f
                    val thickness = outerPx - innerPx
                    val radius = (outerPx + innerPx) / 2f
                    val rect = Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius)
                    repeat(24) { hour ->
                        drawArc(
                            color = softFill,
                            startAngle = -90f + hour * 15f + 0.8f,
                            sweepAngle = 13.4f,
                            useCenter = false,
                            topLeft = rect.topLeft,
                            size = rect.size,
                            style = Stroke(width = thickness, cap = StrokeCap.Butt),
                        )
                    }
                    hours.forEachIndexed { hour, bucket ->
                        if (bucket.totalMs <= 0L && hour != selectedHour) return@forEachIndexed
                        val dominant = dominantActivity(bucket.byActivity, activities)
                        drawArc(
                            color = if (hour == selectedHour) (dominant?.let { colorOf(it.color) } ?: primary)
                            else (dominant?.let { colorOf(it.color) } ?: primary).copy(alpha = 0.28f),
                            startAngle = -90f + hour * 15f + 0.8f,
                            sweepAngle = 13.4f,
                            useCenter = false,
                            topLeft = rect.topLeft,
                            size = rect.size,
                            style = Stroke(width = thickness, cap = StrokeCap.Butt),
                        )
                    }
                }
                Text("00", modifier = Modifier.align(Alignment.TopCenter), style = MaterialTheme.typography.labelSmall, color = lifeLogColors().textSecondary)
                Text("06", modifier = Modifier.align(Alignment.CenterEnd), style = MaterialTheme.typography.labelSmall, color = lifeLogColors().textSecondary)
                Text("12", modifier = Modifier.align(Alignment.BottomCenter), style = MaterialTheme.typography.labelSmall, color = lifeLogColors().textSecondary)
                Text("18", modifier = Modifier.align(Alignment.CenterStart), style = MaterialTheme.typography.labelSmall, color = lifeLogColors().textSecondary)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(formatDuration(totalMs), style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary, maxLines = 1)
                    Text(if (isCurrentYear) "今年" else "${year}年", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                    Text(formatHourRange(selectedHour, use24Hour), style = MaterialTheme.typography.labelSmall, color = lifeLogColors().textSecondary, maxLines = 1)
                }
            }
        }
    }
}

private fun dominantActivity(totals: Map<Long, Long>, activities: List<Activity>?): Activity? {
    val top = totals.maxByOrNull { it.value }?.key ?: return null
    return activities?.firstOrNull { it.id == top }
}

private fun formatHourRange(hour: Int, use24Hour: Boolean): String {
    val start = LocalTime.of(hour.coerceIn(0, 23), 0)
    val end = start.plusHours(1)
    val formatter = if (use24Hour) {
        DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
    } else {
        DateTimeFormatter.ofPattern("h a", Locale.ENGLISH)
    }
    return "${start.format(formatter)} – ${end.format(formatter)}"
}
