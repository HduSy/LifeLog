package com.lifelog.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifelog.app.BuildConfig
import com.lifelog.app.data.AppSettings
import com.lifelog.app.data.NavStyleOption
import com.lifelog.app.data.ThemeModeOption
import com.lifelog.app.ui.components.LifeSwitch
import com.lifelog.app.ui.components.SegmentedOptions
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.ui.theme.SyncDialogSystemBars
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onExportJson: ((String) -> Unit) -> Unit,
    onImportJson: (String, (Boolean) -> Unit) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var showImportConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val json = pendingExport
        if (uri != null && json != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output -> output.write(json.toByteArray(Charsets.UTF_8)) }
            }.isSuccess
            Toast.makeText(context, if (ok) "备份已导出" else "导出失败", Toast.LENGTH_SHORT).show()
        }
        pendingExport = null
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (text == null) {
                Toast.makeText(context, "无法读取这个文件", Toast.LENGTH_SHORT).show()
            } else {
                pendingImport = text
                showImportConfirm = true
            }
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
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("设置", style = MaterialTheme.typography.headlineMedium, color = lifeLogColors().textPrimary)
                Text("把 LifeLog 调整成更适合你的样子。", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
            }

            SettingsSection("外观") {
                Text("主题", style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
                SegmentedOptions(
                    options = ThemeModeOption.entries.map { it.label },
                    selectedIndex = ThemeModeOption.entries.indexOf(settings.themeMode),
                    onSelect = { index -> onUpdateSettings { it.copy(themeMode = ThemeModeOption.entries[index]) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("导航样式", style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
                SegmentedOptions(
                    options = NavStyleOption.entries.map { it.label },
                    selectedIndex = NavStyleOption.entries.indexOf(settings.navStyle),
                    onSelect = { index -> onUpdateSettings { it.copy(navStyle = NavStyleOption.entries[index]) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "悬浮：底部圆角导航条；固定在底部：通栏贴底导航。",
                    style = MaterialTheme.typography.bodySmall,
                    color = lifeLogColors().textSecondary,
                )
                ToggleRow(
                    title = "24 小时制",
                    subtitle = "关闭后使用上午／下午显示时间",
                    checked = settings.use24Hour,
                    onCheckedChange = { value -> onUpdateSettings { it.copy(use24Hour = value) } },
                )
            }

            SettingsSection("计时与记录") {
                ToggleRow(
                    title = "周一作为一周的开始",
                    subtitle = "影响每周目标、洞察和日历的排列",
                    checked = settings.weekStartsMonday,
                    onCheckedChange = { value -> onUpdateSettings { it.copy(weekStartsMonday = value) } },
                )
                ToggleRow(
                    title = "计时时保持屏幕常亮",
                    subtitle = "只在计时页面生效，离开后自动恢复",
                    checked = settings.keepScreenOn,
                    onCheckedChange = { value -> onUpdateSettings { it.copy(keepScreenOn = value) } },
                )
            }

            SettingsSection("你的数据") {
                Text(
                    "所有记录只保存在这台手机上。你可以把数据导出为一个 JSON 文件，换手机时再导入。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = lifeLogColors().textSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onExportJson { json ->
                                pendingExport = json
                                val fileName = "lifelog-backup-${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))}.json"
                                exportLauncher.launch(fileName)
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    ) {
                        Icon(Icons.Outlined.FileDownload, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("导出备份", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, lifeLogColors().cardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = lifeLogColors().textPrimary),
                    ) {
                        Icon(Icons.Outlined.FileUpload, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("导入备份", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Surface(shape = RoundedCornerShape(22.dp), color = lifeLogColors().softFill, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp)) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Timer, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(21.dp))
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("LifeLog ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
                        Text("个人时间记录 · 不需要账号 · 不联网", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
                    }
                }
            }
        }
    }

    if (showImportConfirm) {
        AlertDialog(
            onDismissRequest = {
                showImportConfirm = false
                pendingImport = null
            },
            title = { Text("恢复备份？", style = MaterialTheme.typography.titleLarge) },
            text = { Text("导入会覆盖这台手机上现有的全部活动、目标和时间记录，且无法撤销。建议先导出一份当前备份。", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    val raw = pendingImport
                    showImportConfirm = false
                    pendingImport = null
                    if (raw != null) onImportJson(raw) { }
                }) { Text("覆盖并恢复", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showImportConfirm = false
                    pendingImport = null
                }) { Text("取消") }
            },
            shape = RoundedCornerShape(26.dp),
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.2.sp)
        Surface(shape = RoundedCornerShape(24.dp), color = lifeLogColors().card, border = BorderStroke(1.dp, lifeLogColors().cardBorder), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) { content() }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = lifeLogColors().textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
        }
        LifeSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
