package com.lifelog.app.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lifelog.app.data.Activity
import com.lifelog.app.data.LogEntry
import com.lifelog.app.data.Mood
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.RoundIconButton
import com.lifelog.app.ui.components.colorOf
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.ui.theme.SyncDialogSystemBars
import com.lifelog.app.util.formatClock
import com.lifelog.app.util.formatDuration
import com.lifelog.app.util.formatMonthDay
import com.lifelog.app.util.formatWeekdayShort
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LogEditorSheet(
    ui: AppUiState,
    logId: Long?,
    presetActivityId: Long?,
    presetStartMs: Long?,
    onDismiss: () -> Unit,
    onSave: (LogEntry) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val existing = ui.data.logs.firstOrNull { it.id == logId }
    val now = System.currentTimeMillis()
    val defaultStart = presetStartMs ?: (now - 30 * 60_000L)
    val defaultEnd = if (presetStartMs != null) defaultStart + 60 * 60_000L else now
    var activityId by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.activityId ?: presetActivityId ?: ui.data.activities.firstOrNull { !it.archived }?.id)
    }
    var startMs by rememberSaveable(existing?.id) { mutableLongStateOf(existing?.startMs ?: defaultStart) }
    var endMs by rememberSaveable(existing?.id) { mutableLongStateOf(existing?.endMs ?: defaultEnd) }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note ?: "") }
    var mood by rememberSaveable(existing?.id) { mutableStateOf(existing?.mood ?: "") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val activities = ui.data.activities.filter { !it.archived || it.id == existing?.activityId || it.id == activityId }
    val selectedActivity = activities.firstOrNull { it.id == activityId }
    val valid = activityId != null && endMs > startMs && selectedActivity != null
    val duration = (endMs - startMs).coerceAtLeast(0L)

    fun pickDate(ms: Long, onPicked: (Long) -> Unit) {
        val current = Instant.ofEpochMilli(ms).atZone(zone)
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val picked = current.withYear(year).withMonth(month + 1).withDayOfMonth(day)
                onPicked(picked.toInstant().toEpochMilli())
            },
            current.year,
            current.monthValue - 1,
            current.dayOfMonth,
        ).show()
    }

    fun pickTime(ms: Long, onPicked: (Long) -> Unit) {
        val current = Instant.ofEpochMilli(ms).atZone(zone)
        TimePickerDialog(
            context,
            { _, hour, minute ->
                val picked = current.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
                onPicked(picked.toInstant().toEpochMilli())
            },
            current.hour,
            current.minute,
            ui.settings.use24Hour,
        ).show()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SyncDialogSystemBars()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                RoundIconButton(icon = Icons.Outlined.Close, contentDescription = "关闭", onClick = onDismiss)
                Spacer(Modifier.weight(1f))
                RoundIconButton(
                    icon = Icons.Outlined.Check,
                    contentDescription = "保存记录",
                    onClick = {
                        if (valid) {
                            onSave(
                                LogEntry(
                                    id = existing?.id ?: 0L,
                                    activityId = activityId!!,
                                    startMs = startMs,
                                    endMs = endMs,
                                    durationMs = duration,
                                    note = note.trim(),
                                )
                            )
                        }
                    },
                    background = if (valid) MaterialTheme.colorScheme.primary else lifeLogColors().softFill,
                    tint = if (valid) MaterialTheme.colorScheme.onPrimary else lifeLogColors().textSecondary,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (existing == null) "补记时间" else "编辑记录", style = MaterialTheme.typography.headlineMedium, color = lifeLogColors().textPrimary)
                Text("离开屏幕的时间，也值得被认真记下来。", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
            }

            if (activities.isEmpty()) {
                Text("还没有可以记录的活动，请先创建一个活动。", style = MaterialTheme.typography.bodyLarge, color = lifeLogColors().textSecondary)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("活动", style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(activities, key = { it.id }) { activity ->
                            ActivityChoice(
                                activity = activity,
                                selected = activity.id == activityId,
                                onClick = { activityId = activity.id },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("开始", style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
                    DateTimeRow(
                        ms = startMs,
                        use24Hour = ui.settings.use24Hour,
                        onDateClick = { pickDate(startMs) { startMs = it } },
                        onTimeClick = { pickTime(startMs) { startMs = it } },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("结束", style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
                        Text(
                            text = if (duration > 0) "时长 ${formatDuration(duration)}" else "结束需晚于开始",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (duration > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    }
                    DateTimeRow(
                        ms = endMs,
                        use24Hour = ui.settings.use24Hour,
                        onDateClick = { pickDate(endMs) { endMs = it } },
                        onTimeClick = { pickTime(endMs) { endMs = it } },
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 45, 60, 90, 120, 240).forEach { minutes ->
                            Surface(
                                onClick = { endMs = startMs + minutes * 60_000L },
                                shape = CircleShape,
                                color = lifeLogColors().softFill,
                            ) {
                                Text(
                                    text = "+${if (minutes >= 60 && minutes % 60 == 0) "${minutes / 60}小时" else "${minutes}分钟"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = lifeLogColors().textSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 160) note = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("备注（可选）") },
                    placeholder = { Text("做了什么，或者有什么感受") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = lifeLogColors().softFill,
                        unfocusedContainerColor = lifeLogColors().softFill,
                        cursorColor = MaterialTheme.colorScheme.primary,
                    ),
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("心情（可选）", style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Mood.entries.forEach { option ->
                            val selected = mood == option.key
                            Surface(
                                onClick = { mood = if (selected) "" else option.key },
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else lifeLogColors().softFill,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else Color.Transparent),
                            ) {
                                Text(
                                    "${option.emoji} ${option.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else lifeLogColors().textSecondary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        if (valid) {
                            onSave(
                                LogEntry(
                                    id = existing?.id ?: 0L,
                                    activityId = activityId!!,
                                    startMs = startMs,
                                    endMs = endMs,
                                    durationMs = duration,
                                    note = note.trim(),
                                    mood = mood,
                                )
                            )
                        }
                    },
                    enabled = valid,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = lifeLogColors().softFill,
                        disabledContentColor = lifeLogColors().textSecondary,
                    ),
                ) { Text("保存记录", style = MaterialTheme.typography.labelLarge) }

                if (existing != null) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("删除这条记录", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除这条时间记录？", style = MaterialTheme.typography.titleLarge) },
            text = { Text("删除后，对应的时间会从统计和日历里消失。", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(existing.id)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") } },
            shape = RoundedCornerShape(26.dp),
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

@Composable
private fun ActivityChoice(activity: Activity, selected: Boolean, onClick: () -> Unit) {
    val color = colorOf(activity.color)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) color.copy(alpha = 0.17f) else lifeLogColors().softFill,
        border = BorderStroke(1.dp, if (selected) color.copy(alpha = 0.55f) else Color.Transparent),
    ) {
        Row(
            modifier = Modifier.padding(start = 5.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            ActivityGlyph(activity.icon, activity.color, size = 30.dp, iconSize = 16.dp)
            Text(activity.name, style = MaterialTheme.typography.labelLarge, color = lifeLogColors().textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DateTimeRow(ms: Long, use24Hour: Boolean, onDateClick: () -> Unit, onTimeClick: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = onDateClick,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(18.dp),
            color = lifeLogColors().softFill,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Icon(Icons.Outlined.CalendarMonth, null, tint = lifeLogColors().textSecondary, modifier = Modifier.size(19.dp))
                Column(Modifier.weight(1f)) {
                    Text("日期", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                    Text(
                        text = "${formatMonthDay(date)} ${formatWeekdayShort(date)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = lifeLogColors().textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Surface(
            onClick = onTimeClick,
            shape = RoundedCornerShape(18.dp),
            color = lifeLogColors().softFill,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Icon(Icons.Outlined.Schedule, null, tint = lifeLogColors().textSecondary, modifier = Modifier.size(19.dp))
                Column {
                    Text("时间", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                    Text(formatClock(ms, use24Hour), style = MaterialTheme.typography.bodyLarge, color = lifeLogColors().textPrimary)
                }
            }
        }
    }
}
