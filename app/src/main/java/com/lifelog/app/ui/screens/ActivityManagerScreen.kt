package com.lifelog.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lifelog.app.data.Activity
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.EmptyState
import com.lifelog.app.ui.components.LifeCard
import com.lifelog.app.ui.components.RoundIconButton
import com.lifelog.app.ui.components.TopBar
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.util.formatGoalMinutes
import kotlinx.coroutines.delay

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
    val categoriesById = ui.data.categories.associateBy { it.id }
    val activityById = active.associateBy { it.id }

    val orderedIds = remember {
        mutableStateListOf<Long>().apply { addAll(active.map { it.id }) }
    }
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val rowStridePx = with(density) { (ManagerRowHeight + ManagerRowGap).toPx() }
    val handlePositions = remember { mutableMapOf<Long, Offset>() }

    var draggingId by remember { mutableStateOf<Long?>(null) }
    var pointerRootY by remember { mutableFloatStateOf(0f) }
    var listTop by remember { mutableFloatStateOf(0f) }
    var listHeight by remember { mutableFloatStateOf(0f) }

    fun placeDragged(id: Long, persist: Boolean) {
        if (listTop == 0f || listHeight == 0f || rowStridePx <= 0f) return
        val contentY = pointerRootY - listTop + scrollState.value
        val target = (contentY / rowStridePx).toInt().coerceIn(0, orderedIds.lastIndex.coerceAtLeast(0))
        val current = orderedIds.indexOf(id)
        if (current >= 0 && target != current) {
            orderedIds.removeAt(current)
            orderedIds.add(target.coerceAtMost(orderedIds.size), id)
        }
        if (persist) onReorder(orderedIds.toList())
    }

    LaunchedEffect(activeIds) {
        val current = orderedIds.toList()
        val kept = current.filter { it in activeIds }
        val additions = active.map { it.id }.filter { it !in kept }
        val next = kept + additions
        if (next != current) {
            orderedIds.clear()
            orderedIds.addAll(next)
        }
    }

    LaunchedEffect(draggingId, pointerRootY, scrollState.value) {
        val id = draggingId ?: return@LaunchedEffect
        placeDragged(id, persist = false)
    }

    LaunchedEffect(draggingId) {
        if (draggingId == null) return@LaunchedEffect
        val edge = with(density) { 84.dp.toPx() }
        val step = with(density) { 18.dp.toPx() }
        while (draggingId != null) {
            val y = pointerRootY
            val top = listTop
            val bottom = listTop + listHeight
            val delta = when {
                y < top + edge -> -step
                y > bottom - edge -> step
                else -> 0f
            }
            if (delta != 0f) scrollState.scrollBy(delta)
            delay(16L)
        }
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onGloballyPositioned { coordinates ->
                        listTop = coordinates.positionInRoot().y
                        listHeight = coordinates.size.height.toFloat()
                    },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(ManagerRowGap),
                ) {
                    orderedIds.mapNotNull { activityById[it] }.forEach { activity ->
                        key(activity.id) {
                            val dragging = draggingId == activity.id
                            val categoryName = categoriesById[activity.categoryId]?.name ?: "未分类"
                            val goalText = if (activity.hasGoal) {
                                "${activity.goalPeriod.shortLabel} ${formatGoalMinutes(activity.goalMinutes)}"
                            } else {
                                null
                            }
                            val subtitle = if (goalText == null) categoryName else "${categoryName} · ${goalText}"

                            LifeCard(
                                modifier = Modifier.fillMaxWidth().height(ManagerRowHeight),
                                color = if (dragging) MaterialTheme.colorScheme.primaryContainer else lifeLogColors().card,
                                contentPadding = 12.dp,
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                            ) {
                                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ActivityGlyph(activity.icon, activity.color, size = 42.dp, iconSize = 22.dp)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(activity.name, style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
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
                                            .onGloballyPositioned { coordinates ->
                                                handlePositions[activity.id] = coordinates.positionInRoot()
                                            }
                                            .pointerInput(activity.id) {
                                                detectDragGestures(
                                                    onDragStart = { offset ->
                                                        handlePositions[activity.id]?.let { position ->
                                                            pointerRootY = position.y + offset.y
                                                            draggingId = activity.id
                                                        }
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        if (draggingId == activity.id) {
                                                            change.consume()
                                                            pointerRootY += dragAmount.y
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        if (draggingId == activity.id) {
                                                            draggingId = null
                                                            placeDragged(activity.id, persist = true)
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        if (draggingId == activity.id) {
                                                            draggingId = null
                                                            placeDragged(activity.id, persist = true)
                                                        }
                                                    },
                                                )
                                            },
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
}
