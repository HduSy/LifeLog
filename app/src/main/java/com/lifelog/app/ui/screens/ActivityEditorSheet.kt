package com.lifelog.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lifelog.app.data.Activity
import com.lifelog.app.data.Category
import com.lifelog.app.data.GoalKind
import com.lifelog.app.data.GoalPeriod
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.LifeSwitch
import com.lifelog.app.ui.components.RoundIconButton
import com.lifelog.app.ui.components.SegmentedOptions
import com.lifelog.app.ui.components.colorOf
import com.lifelog.app.ui.iconLabel
import com.lifelog.app.ui.theme.ActivityPalette
import com.lifelog.app.ui.theme.SyncDialogSystemBars
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.util.formatDuration

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActivityEditorSheet(
    ui: AppUiState,
    activityId: Long?,
    onDismiss: () -> Unit,
    onSave: (Activity) -> Unit,
    onDelete: (Long) -> Unit,
    onCreateCategory: (String, Long, (Long) -> Unit) -> Unit,
) {
    val existing = ui.data.activities.firstOrNull { it.id == activityId }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var selectedIcon by rememberSaveable(existing?.id) { mutableStateOf(existing?.icon ?: "menu_book") }
    var selectedColor by rememberSaveable(existing?.id) { mutableLongStateOf(existing?.color ?: ActivityPalette.first()) }
    var categoryId by rememberSaveable(existing?.id) { mutableStateOf(existing?.categoryId ?: ui.data.categories.firstOrNull()?.id) }
    var goalPeriod by rememberSaveable(existing?.id) { mutableStateOf(existing?.goalPeriod ?: GoalPeriod.NONE) }
    var goalKind by rememberSaveable(existing?.id) { mutableStateOf(existing?.goalKind ?: GoalKind.TARGET) }
    var goalMinutes by rememberSaveable(existing?.id) { mutableIntStateOf(existing?.goalMinutes ?: 30) }
    var goalMinutesText by rememberSaveable(existing?.id) { mutableStateOf((existing?.goalMinutes?.takeIf { it > 0 } ?: 30).toString()) }
    var archived by rememberSaveable(existing?.id) { mutableStateOf(existing?.archived ?: false) }
    var showIconPicker by rememberSaveable { mutableStateOf(false) }
    var showNewCategory by rememberSaveable { mutableStateOf(false) }
    var newCategoryName by rememberSaveable { mutableStateOf("") }
    var newCategoryColor by rememberSaveable { mutableLongStateOf(ActivityPalette[2]) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val validGoal = goalPeriod == GoalPeriod.NONE || goalMinutes > 0
    val valid = name.isNotBlank() && validGoal
    val save = {
        if (valid) {
            onSave(
                Activity(
                    id = existing?.id ?: 0L,
                    name = name.trim(),
                    icon = selectedIcon,
                    color = selectedColor,
                    categoryId = categoryId,
                    goalPeriod = goalPeriod,
                    goalKind = goalKind,
                    goalMinutes = if (goalPeriod == GoalPeriod.NONE) 0 else goalMinutes.coerceAtLeast(0),
                    archived = archived,
                    sortOrder = existing?.sortOrder ?: ((ui.data.activities.maxOfOrNull { it.sortOrder } ?: -1) + 1),
                )
            )
        }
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
                .fillMaxHeight(0.95f)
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
                    contentDescription = "保存活动",
                    onClick = save,
                    background = if (valid) MaterialTheme.colorScheme.primary else lifeLogColors().softFill,
                    tint = if (valid) MaterialTheme.colorScheme.onPrimary else lifeLogColors().textSecondary,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (existing == null) "新建活动" else "编辑活动", style = MaterialTheme.typography.headlineMedium, color = lifeLogColors().textPrimary)
                Text("给它一个名字、一个颜色，还有你愿意投入的时间。", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel("名称")
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 32) name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("例如：阅读、跑步、写日记", color = lifeLogColors().textSecondary, style = MaterialTheme.typography.bodyLarge) },
                    shape = RoundedCornerShape(18.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors = editorFieldColors(),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldLabel("图标")
                Surface(
                    onClick = { showIconPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = lifeLogColors().softFill,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ActivityGlyph(selectedIcon, selectedColor, size = 46.dp)
                        Column(Modifier.weight(1f)) {
                            Text(iconLabel(selectedIcon), style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
                            Text("点击更换图标", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                        }
                        Icon(Icons.Outlined.ChevronRight, null, tint = lifeLogColors().textSecondary)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FieldLabel("颜色")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ActivityPalette.forEach { value ->
                        val selected = value == selectedColor
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .then(if (selected) Modifier.border(2.dp, colorOf(value), CircleShape) else Modifier)
                                .clickable { selectedColor = value },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 26.dp else 30.dp)
                                    .clip(CircleShape)
                                    .background(colorOf(value)),
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                FieldLabel("分类")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ui.data.categories.forEach { category ->
                        CategoryChoice(
                            category = category,
                            selected = categoryId == category.id,
                            onClick = { categoryId = category.id },
                        )
                    }
                    Surface(
                        onClick = { showNewCategory = true },
                        shape = CircleShape,
                        color = lifeLogColors().softFill,
                        border = BorderStroke(1.dp, lifeLogColors().cardBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Outlined.Add, null, tint = lifeLogColors().textSecondary, modifier = Modifier.size(15.dp))
                            Text("新分类", style = MaterialTheme.typography.labelLarge, color = lifeLogColors().textSecondary)
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Flag, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                    FieldLabel("目标")
                }
                SegmentedOptions(
                    options = listOf("不设", "每日", "每周", "每月"),
                    selectedIndex = when (goalPeriod) {
                        GoalPeriod.NONE -> 0
                        GoalPeriod.DAILY -> 1
                        GoalPeriod.WEEKLY -> 2
                        GoalPeriod.MONTHLY -> 3
                    },
                    onSelect = { index ->
                        goalPeriod = when (index) {
                            0 -> GoalPeriod.NONE
                            1 -> GoalPeriod.DAILY
                            2 -> GoalPeriod.WEEKLY
                            else -> GoalPeriod.MONTHLY
                        }
                    },
                )
                if (goalPeriod != GoalPeriod.NONE) {
                    Spacer(Modifier.height(2.dp))
                    SegmentedOptions(
                        options = GoalKind.entries.map { it.label },
                        selectedIndex = GoalKind.entries.indexOf(goalKind),
                        onSelect = { goalKind = GoalKind.entries[it] },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedTextField(
                            value = goalMinutesText,
                            onValueChange = { value ->
                                val digits = value.filter { it.isDigit() }.take(4)
                                goalMinutesText = digits
                                goalMinutes = digits.toIntOrNull() ?: 0
                            },
                            modifier = Modifier.width(150.dp),
                            singleLine = true,
                            label = { Text("时长") },
                            suffix = { Text("分钟") },
                            isError = !validGoal,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(18.dp),
                            colors = editorFieldColors(),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = when (goalPeriod) {
                                    GoalPeriod.DAILY -> "每天的时间目标或上限"
                                    GoalPeriod.WEEKLY -> "每周累计的时间目标或上限"
                                    else -> "每月累计的时间目标或上限"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = lifeLogColors().textSecondary,
                            )
                            Text(
                                text = if (goalMinutes > 0) formatDuration(goalMinutes * 60_000L) else "请输入时长",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (validGoal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 15, 30, 60, 120, 480).forEach { minutes ->
                            Surface(
                                onClick = {
                                    goalMinutes = minutes
                                    goalMinutesText = minutes.toString()
                                },
                                shape = CircleShape,
                                color = if (goalMinutes == minutes) MaterialTheme.colorScheme.primaryContainer else lifeLogColors().softFill,
                            ) {
                                Text(
                                    text = if (minutes >= 60) "${minutes / 60}小时" + if (minutes % 60 > 0) "${minutes % 60}分" else "" else "${minutes}分钟",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (goalMinutes == minutes) MaterialTheme.colorScheme.primary else lifeLogColors().textSecondary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (existing != null) {
                Surface(shape = RoundedCornerShape(18.dp), color = lifeLogColors().softFill, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.Archive, null, tint = lifeLogColors().textSecondary, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text("归档活动", style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
                            Text("归档后不再出现在今日，历史记录仍会保留。", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                        }
                        LifeSwitch(checked = archived, onCheckedChange = { archived = it })
                    }
                }
            }

            Button(
                onClick = save,
                enabled = valid,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = lifeLogColors().softFill,
                    disabledContentColor = lifeLogColors().textSecondary,
                ),
            ) {
                Text(if (existing == null) "创建活动" else "保存修改", style = MaterialTheme.typography.labelLarge)
            }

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
                    Text("删除活动", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showIconPicker) {
        IconPickerSheet(
            selectedKey = selectedIcon,
            onSelect = {
                selectedIcon = it
                showIconPicker = false
            },
            onDismiss = { showIconPicker = false },
        )
    }

    if (showNewCategory) {
        AlertDialog(
            onDismissRequest = { showNewCategory = false },
            title = { Text("新建分类", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    OutlinedTextField(
                        value = newCategoryName,
                        onValueChange = { if (it.length <= 20) newCategoryName = it },
                        singleLine = true,
                        placeholder = { Text("分类名称") },
                        shape = RoundedCornerShape(16.dp),
                        colors = editorFieldColors(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ActivityPalette.forEach { value ->
                            val selected = value == newCategoryColor
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .then(if (selected) Modifier.border(2.dp, colorOf(value), CircleShape) else Modifier)
                                    .clickable { newCategoryColor = value },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(if (selected) 24.dp else 28.dp).clip(CircleShape).background(colorOf(value)))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateCategory(newCategoryName.trim(), newCategoryColor) { id ->
                            categoryId = id
                            newCategoryName = ""
                            showNewCategory = false
                        }
                    },
                    enabled = newCategoryName.isNotBlank(),
                ) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showNewCategory = false }) { Text("取消") } },
            shape = RoundedCornerShape(26.dp),
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除这个活动？", style = MaterialTheme.typography.titleLarge) },
            text = { Text("如果它已经有过时间记录，就只能归档，历史会完整保留。", style = MaterialTheme.typography.bodyMedium) },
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
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
}

@Composable
private fun CategoryChoice(category: Category, selected: Boolean, onClick: () -> Unit) {
    val color = colorOf(category.color)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) color.copy(alpha = 0.18f) else lifeLogColors().softFill,
        border = BorderStroke(1.dp, if (selected) color.copy(alpha = 0.55f) else Color.Transparent),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (selected) Icon(Icons.Outlined.Check, null, tint = color, modifier = Modifier.size(14.dp))
            Text(category.name, style = MaterialTheme.typography.labelLarge, color = lifeLogColors().textPrimary)
        }
    }
}

@Composable
private fun editorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = Color.Transparent,
    focusedContainerColor = lifeLogColors().softFill,
    unfocusedContainerColor = lifeLogColors().softFill,
    cursorColor = MaterialTheme.colorScheme.primary,
    errorBorderColor = MaterialTheme.colorScheme.error,
    errorContainerColor = lifeLogColors().softFill,
)
