package com.lifelog.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lifelog.app.data.Activity
import com.lifelog.app.data.Category
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.EmptyState
import com.lifelog.app.ui.components.GoalBlock
import com.lifelog.app.ui.components.LabelPill
import com.lifelog.app.ui.components.LifeCard
import com.lifelog.app.ui.components.RoundIconButton
import com.lifelog.app.ui.components.TopBar
import com.lifelog.app.ui.components.colorOf
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.util.progressForActivity
import com.lifelog.app.util.currentStreak

@Composable
fun ActivitiesScreen(
    ui: AppUiState,
    onNewActivity: () -> Unit,
    onOpenActivityActions: (Long) -> Unit,
    onOpenActiveTimer: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val data = ui.data
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val activeId = data.activeTimer?.activityId
    val archivedCount = data.activities.count { it.archived }
    val groups: List<Pair<Category?, List<Activity>>> = (data.categories.map { category ->
        category to data.activities.filter { it.categoryId == category.id && (showArchived || !it.archived) }.sortedBy { it.sortOrder }
    } + (null to data.activities.filter { it.categoryId == null && (showArchived || !it.archived) }.sortedBy { it.sortOrder }))
        .filter { it.second.isNotEmpty() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                TopBar(
                    title = "活动",
                    subtitle = "把在意的事，变成看得见的时间",
                    actions = {
                        RoundIconButton(icon = Icons.Outlined.Settings, contentDescription = "设置", onClick = onOpenSettings, size = 38.dp)
                        Surface(
                            onClick = onNewActivity,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Outlined.Add, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                                Text("新活动", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    },
                )
            }
        }

        if (archivedCount > 0) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (showArchived) "已显示全部活动" else "已归档 $archivedCount 项",
                        style = MaterialTheme.typography.bodySmall,
                        color = lifeLogColors().textSecondary,
                    )
                    Surface(
                        onClick = { showArchived = !showArchived },
                        shape = CircleShape,
                        color = if (showArchived) MaterialTheme.colorScheme.primaryContainer else lifeLogColors().softFill,
                    ) {
                        Text(
                            text = if (showArchived) "隐藏已归档" else "查看已归档",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (showArchived) MaterialTheme.colorScheme.onPrimaryContainer else lifeLogColors().textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        if (groups.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Add,
                    title = if (showArchived) "还没有活动" else "从一件小事开始",
                    body = "创建一项活动，为它选一个图标，再决定要不要给它定个目标。",
                    actionLabel = "新建活动",
                    onAction = onNewActivity,
                )
            }
        }

        groups.forEach { (category, activities) ->
            item(key = "header-${category?.id ?: 0L}") {
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (category != null) colorOf(category.color) else lifeLogColors().textSecondary),
                    )
                    Text(category?.name ?: "未分类", style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary)
                    Text("${activities.size}", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                }
            }
            activities.chunked(2).forEachIndexed { index, rowActivities ->
                item(key = "row-${category?.id ?: 0L}-$index") {
                    Row(
                        modifier = Modifier.fillMaxWidth().animateItem(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowActivities.forEach { activity ->
                            val progress = progressForActivity(activity, data.logs, ui.nowMs, ui.settings.weekStartsMonday, data.activeTimer)
                            ActivityGridCard(
                                activity = activity,
                                progress = progress,
                                streak = if (activity.goalPeriod == com.lifelog.app.data.GoalPeriod.DAILY) currentStreak(activity, data.logs, ui.nowMs, ui.settings.weekStartsMonday, data.activeTimer) else 0,
                                isActive = activeId == activity.id,
                                onClick = { onOpenActivityActions(activity.id) },
                                onPlay = { if (activeId == activity.id) onOpenActiveTimer() else onOpenActivityActions(activity.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowActivities.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityGridCard(
    activity: Activity,
    progress: com.lifelog.app.util.GoalProgress?,
    streak: Int,
    isActive: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LifeCard(
        modifier = modifier.alpha(if (activity.archived) 0.58f else 1f),
        onClick = onClick,
        contentPadding = 14.dp,
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 148.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    ActivityGlyph(activity.icon, activity.color, size = 44.dp)
                    RoundIconButton(
                        icon = if (isActive) Icons.Outlined.Timer else Icons.Outlined.PlayArrow,
                        contentDescription = if (isActive) "查看计时" else "开始计时",
                        onClick = onPlay,
                        size = 34.dp,
                        iconSize = 17.dp,
                        background = colorOf(activity.color).copy(alpha = 0.16f),
                        tint = colorOf(activity.color),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(activity.name, style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (activity.archived) {
                        LabelPill(text = "已归档", color = lifeLogColors().textSecondary, background = lifeLogColors().softFill)
                    } else if (isActive) {
                        LabelPill(text = "正在计时", color = colorOf(activity.color), background = colorOf(activity.color).copy(alpha = 0.14f))
                    }
                }
            }
            if (progress != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoalBlock(activity = activity, progress = progress)
                    if (streak > 0) {
                        LabelPill(text = "连续 $streak 天", color = colorOf(activity.color), background = colorOf(activity.color).copy(alpha = 0.13f))
                    }
                }
            } else {
                Text("没有设定目标", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
            }
        }
    }
}
