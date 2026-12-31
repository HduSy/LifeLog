package com.lifelog.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lifelog.app.data.Activity
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.EmptyState
import com.lifelog.app.ui.components.RoundIconButton
import com.lifelog.app.ui.components.TopBar
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.util.formatGoalMinutes
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private val ManagerRowHeight = 72.dp
private val ManagerRowGap = 10.dp

@Composable
fun ActivityManagerScreen(
    ui: AppUiState,
    onBack: () -> Unit,
    onNewActivity: () -> Unit,
    onEditActivity: (Long) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onOpenAllActivities: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val active = ui.data.activities.filter { !it.archived }.sortedBy { it.sortOrder }
    val activeIds = active.map { it.id }.toSet()
    val activityById = active.associateBy { it.id }
    val categoriesById = ui.data.categories.associateBy { it.id }
    val lazyListState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current

    var orderedIds by remember { mutableStateOf(active.map { it.id }) }
    var wasDragging by remember { mutableStateOf(false) }
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        orderedIds = orderedIds.toMutableList().apply {
            add(to.index, removeAt(from.index))
        }
    }
    val currentOrder by rememberUpdatedState(orderedIds)

    LaunchedEffect(activeIds) {
        val kept = orderedIds.filter { it in activeIds }
        val additions = active.map { it.id }.filter { it !in kept }
        orderedIds = kept + additions
    }

    LaunchedEffect(reorderableState.isAnyItemDragging) {
        if (wasDragging && !reorderableState.isAnyItemDragging) {
            onReorder(currentOrder)
        }
        wasDragging = reorderableState.isAnyItemDragging
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TopBar(
            title = "活动管理",
            subtitle = "拖拽右侧手柄排序",
            onBack = onBack,
            actions = {
                Surface(
                    onClick = onOpenAllActivities,
                    shape = CircleShape,
                    color = lifeLogColors().softFill,
                ) {
                    Text(
                        "全部活动",
                        style = MaterialTheme.typography.labelLarge,
                        color = lifeLogColors().textSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
                RoundIconButton(
                    icon = Icons.Outlined.Add,
                    contentDescription = "新建活动",
                    onClick = onNewActivity,
                    size = 38.dp,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    background = MaterialTheme.colorScheme.primary,
                    iconSize = 21.dp,
                )
            },
        )

        if (active.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.DragHandle,
                    title = "还没有可排序的活动",
                    body = "新建活动后，就可以在这里拖拽调整首页显示顺序。",
                    actionLabel = "新建活动",
                    onAction = onNewActivity,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                state = lazyListState,
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ManagerRowGap),
            ) {
                items(orderedIds.mapNotNull { activityById[it] }, key = { it.id }) { activity ->
                    ReorderableItem(reorderableState, key = activity.id) { isDragging ->
                        val elevation by animateDpAsState(
                            targetValue = if (isDragging) 14.dp else 0.dp,
                            animationSpec = tween(durationMillis = 180),
                            label = "managerRowElevation",
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isDragging) 1.015f else 1f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                            label = "managerRowScale",
                        )
                        val containerColor by animateColorAsState(
                            targetValue = if (isDragging) MaterialTheme.colorScheme.primaryContainer else lifeLogColors().card,
                            animationSpec = tween(durationMillis = 160),
                            label = "managerRowColor",
                        )
                        val borderColor by animateColorAsState(
                            targetValue = if (isDragging) MaterialTheme.colorScheme.primary else lifeLogColors().cardBorder,
                            animationSpec = tween(durationMillis = 160),
                            label = "managerRowBorder",
                        )
                        val categoryName = categoriesById[activity.categoryId]?.name ?: "未分类"
                        val goalText = if (activity.hasGoal) {
                            "${activity.goalPeriod.shortLabel} ${formatGoalMinutes(activity.goalMinutes)}"
                        } else {
                            null
                        }
                        val subtitle = if (goalText == null) categoryName else "${categoryName} · ${goalText}"

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(ManagerRowHeight)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                },
                            shape = RoundedCornerShape(22.dp),
                            color = containerColor,
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = elevation,
                            tonalElevation = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ActivityGlyph(activity.icon, activity.color, size = 42.dp, iconSize = 22.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(activity.name, style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                RoundIconButton(
                                    icon = Icons.Outlined.Edit,
                                    contentDescription = "编辑活动",
                                    onClick = { onEditActivity(activity.id) },
                                    size = 36.dp,
                                    iconSize = 18.dp,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(lifeLogColors().softFill)
                                        .semantics { contentDescription = "拖动排序：${activity.name}" }
                                        .draggableHandle(
                                            onDragStarted = {
                                                if (ui.settings.haptics) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.DragHandle, contentDescription = null, tint = lifeLogColors().textSecondary, modifier = Modifier.size(21.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
