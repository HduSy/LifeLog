package com.lifelog.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lifelog.app.data.Activity
import com.lifelog.app.data.GoalKind
import com.lifelog.app.data.GoalPeriod
import com.lifelog.app.data.TimerMode
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.LabelPill
import com.lifelog.app.ui.components.RoundIconButton
import com.lifelog.app.ui.components.colorOf
import com.lifelog.app.ui.theme.SyncDialogSystemBars
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.util.formatDuration

/** The quick-start sheet shown when an activity is tapped. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityActionsSheet(
    ui: AppUiState,
    activityId: Long,
    onDismiss: () -> Unit,
    onSelectMode: (TimerMode) -> Unit,
    onNewLog: () -> Unit,
    onOpenActivity: () -> Unit,
    onEditActivity: () -> Unit,
) {
    val activity = ui.data.activities.firstOrNull { it.id == activityId }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SyncDialogSystemBars()
        if (activity == null) {
            Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                Text("这个活动不存在了", style = MaterialTheme.typography.titleLarge, color = lifeLogColors().textPrimary)
            }
        } else {
            ActivityActionsContent(
                ui = ui,
                activity = activity,
                onSelectMode = onSelectMode,
                onNewLog = onNewLog,
                onOpenActivity = onOpenActivity,
                onEditActivity = onEditActivity,
            )
        }
    }
}

@Composable
private fun ActivityActionsContent(
    ui: AppUiState,
    activity: Activity,
    onSelectMode: (TimerMode) -> Unit,
    onNewLog: () -> Unit,
    onOpenActivity: () -> Unit,
    onEditActivity: () -> Unit,
) {
    val accent = colorOf(activity.color)
    val category = activity.categoryId?.let { id -> ui.data.categories.firstOrNull { it.id == id }?.name }
    val goal = if (activity.hasGoal) {
        "${activity.goalPeriod.shortLabel}${if (activity.goalKind == GoalKind.TARGET) "目标" else "上限"} ${formatDuration(activity.goalMinutes * 60_000L)}"
    } else null
    val subtitle = listOfNotNull(category ?: "未分类", goal).joinToString(" · ")
    val running = ui.data.activeTimer?.activityId == activity.id

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ActivityGlyph(activity.icon, activity.color, size = 58.dp, iconSize = 28.dp, solid = true)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        activity.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = lifeLogColors().textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
                icon = Icons.Outlined.Edit,
                contentDescription = "编辑活动",
                onClick = onEditActivity,
                size = 38.dp,
                iconSize = 18.dp,
            )
        }

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = lifeLogColors().card,
            border = BorderStroke(1.dp, lifeLogColors().cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                ActionRow(
                    icon = Icons.Outlined.Timer,
                    label = TimerMode.STOPWATCH.label,
                    tint = accent,
                    onClick = { onSelectMode(TimerMode.STOPWATCH) },
                )
                ActionDivider()
                ActionRow(
                    icon = Icons.Outlined.HourglassBottom,
                    label = TimerMode.COUNTDOWN.label,
                    tint = accent,
                    onClick = { onSelectMode(TimerMode.COUNTDOWN) },
                )
                ActionDivider()
                ActionRow(
                    icon = Icons.Outlined.Timelapse,
                    label = TimerMode.POMODORO.label,
                    tint = accent,
                    onClick = { onSelectMode(TimerMode.POMODORO) },
                )
                ActionDivider()
                ActionRow(
                    icon = Icons.Outlined.EditCalendar,
                    label = "新建日志",
                    tint = accent,
                    onClick = onNewLog,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = lifeLogColors().card,
            border = BorderStroke(1.dp, lifeLogColors().cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ActionRow(
                icon = Icons.Outlined.BarChart,
                label = "查看活动",
                tint = accent,
                onClick = onOpenActivity,
            )
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(25.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary)
        }
    }
}

@Composable
private fun ActionDivider() {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 64.dp),
        color = lifeLogColors().cardBorder.copy(alpha = 0.6f),
        content = { Spacer(Modifier.size(1.dp)) },
    )
}
