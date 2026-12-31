package com.lifelog.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lifelog.app.data.ThemeModeOption
import com.lifelog.app.ui.screens.ActivitiesScreen
import com.lifelog.app.ui.screens.ActivityManagerScreen
import com.lifelog.app.ui.screens.ActivityActionsSheet
import com.lifelog.app.ui.screens.ActivityDetailScreen
import com.lifelog.app.ui.screens.ActivityEditorSheet
import com.lifelog.app.ui.screens.CalendarScreen
import com.lifelog.app.ui.screens.InsightsScreen
import com.lifelog.app.ui.screens.LogEditorSheet
import com.lifelog.app.ui.screens.SettingsSheet
import com.lifelog.app.ui.screens.TimerScreen
import com.lifelog.app.ui.screens.TodayScreen
import com.lifelog.app.ui.theme.LifeLogTheme
import com.lifelog.app.ui.theme.lifeLogColors

@Composable
fun LifeLogRoot(vm: AppViewModel = viewModel()) {
    val ui by vm.uiState.collectAsState()
    val currentTab by vm.tab.collectAsState()
    val overlay by vm.overlay.collectAsState()
    val activityDetailId by vm.activityDetailId.collectAsState()
    val activityManagerOpen by vm.activityManagerOpen.collectAsState()

    LifeLogTheme(themeMode = ui.settings.themeMode) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!ui.ready) {
                SplashScreen()
            } else if (overlay is Overlay.Timer) {
                val timerOverlay = overlay as Overlay.Timer
                BackHandler { vm.closeOverlay() }
                TimerScreen(
                    ui = ui,
                    selectedActivityId = timerOverlay.activityId,
                    initialMode = timerOverlay.initialMode,
                    onBack = vm::closeOverlay,
                    onStart = vm::startTimer,
                    onPause = vm::pauseTimer,
                    onResume = vm::resumeTimer,
                    onFinish = vm::finishTimer,
                    onDiscard = vm::discardTimer,
                    onSetMood = vm::setTimerMood,
                )
            } else {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (activityDetailId == null && !activityManagerOpen) LifeBottomBar(selected = currentTab, onSelect = vm::selectTab)
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .statusBarsPadding()
                            .then(if (activityDetailId != null || activityManagerOpen) Modifier.navigationBarsPadding() else Modifier),
                    ) {
                        if (activityDetailId != null) {
                            val detailId = activityDetailId!!
                            ActivityDetailScreen(
                                ui = ui,
                                activityId = detailId,
                                onBack = vm::closeActivityDetail,
                                onEditActivity = { vm.openActivityEditor(detailId) },
                                onOpenActions = { vm.openActivityActions(detailId) },
                                onEditLog = { id -> vm.openLogEditor(logId = id) },
                                onAddLog = { vm.openLogEditor(activityId = detailId) },
                            )
                        } else if (activityManagerOpen) {
                            ActivityManagerScreen(
                                ui = ui,
                                onBack = vm::closeActivityManager,
                                onNewActivity = { vm.openActivityEditor() },
                                onEditActivity = { vm.openActivityEditor(it) },
                                onReorder = vm::reorderActivities,
                                onOpenAllActivities = {
                                    vm.closeActivityManager()
                                    vm.selectTab(AppTab.ACTIVITIES)
                                },
                            )
                        } else when (currentTab) {
                            AppTab.TODAY -> TodayScreen(
                                ui = ui,
                                onOpenActivityActions = vm::openActivityActions,
                                onOpenActiveTimer = { vm.openTimer() },
                                onPause = vm::pauseTimer,
                                onResume = vm::resumeTimer,
                                onFinish = vm::finishTimer,
                                onAddLog = { vm.openLogEditor() },
                                onEditLog = { id -> vm.openLogEditor(logId = id) },
                                onOpenSettings = vm::openSettings,
                                onOpenActivities = vm::openActivityManager,
                            )
                            AppTab.ACTIVITIES -> ActivitiesScreen(
                                ui = ui,
                                onNewActivity = { vm.openActivityEditor() },
                                onOpenActivityActions = vm::openActivityActions,
                                onOpenActiveTimer = { vm.openTimer() },
                                onOpenSettings = vm::openSettings,
                            )
                            AppTab.INSIGHTS -> InsightsScreen(
                                ui = ui,
                                onOpenSettings = vm::openSettings,
                                onOpenActivityActions = vm::openActivityActions,
                                onOpenActivityDetail = vm::openActivityDetail,
                            )
                            AppTab.CALENDAR -> CalendarScreen(
                                ui = ui,
                                onAddLogAt = { startMs -> vm.openLogEditor(presetStartMs = startMs) },
                                onEditLog = { id -> vm.openLogEditor(logId = id) },
                                onOpenActiveTimer = { vm.openTimer() },
                                onOpenSettings = vm::openSettings,
                            )
                        }
                    }
                }

                when (val current = overlay) {
                    is Overlay.ActivityEditor -> ActivityEditorSheet(
                        ui = ui,
                        activityId = current.activityId,
                        onDismiss = vm::closeOverlay,
                        onSave = vm::saveActivity,
                        onDelete = vm::deleteActivity,
                        onCreateCategory = vm::createCategory,
                    )
                    is Overlay.LogEditor -> LogEditorSheet(
                        ui = ui,
                        logId = current.logId,
                        presetActivityId = current.activityId,
                        presetStartMs = current.presetStartMs,
                        onDismiss = vm::closeOverlay,
                        onSave = vm::saveLog,
                        onDelete = vm::deleteLog,
                    )
                    Overlay.Settings -> SettingsSheet(
                        settings = ui.settings,
                        onDismiss = vm::closeOverlay,
                        onUpdateSettings = vm::updateSettings,
                        onExportJson = vm::exportBackup,
                        onImportJson = vm::importBackup,
                    )
                    is Overlay.ActivityActions -> {
                        val activityId = current.activityId
                        ActivityActionsSheet(
                            ui = ui,
                            activityId = activityId,
                            onDismiss = vm::closeOverlay,
                            onSelectMode = { mode -> vm.openTimer(activityId, mode) },
                            onNewLog = { vm.openLogEditor(activityId = activityId) },
                            onOpenActivity = { vm.openActivityDetail(activityId) },
                            onEditActivity = { vm.openActivityEditor(activityId) },
                        )
                    }
                    is Overlay.Timer, null -> Unit
                }
            }
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Timer, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(36.dp))
                }
            }
            Text("LifeLog", style = MaterialTheme.typography.headlineMedium, color = lifeLogColors().textPrimary)
            Spacer(Modifier.height(2.dp))
            Text("把时间留给重要的事", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
        }
    }
}

@Composable
private fun LifeBottomBar(selected: AppTab, onSelect: (AppTab) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, lifeLogColors().cardBorder),
            shadowElevation = 10.dp,
            tonalElevation = 1.dp,
        ) {
            Row(modifier = Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                AppTab.entries.forEach { tab ->
                    val isSelected = tab == selected
                    val background = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    val content = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else lifeLogColors().textSecondary
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(23.dp))
                            .background(background)
                            .clickable(interactionSource = null, indication = null, role = Role.Tab) { onSelect(tab) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(tabIcon(tab), contentDescription = tab.label, tint = content, modifier = Modifier.size(23.dp))
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: AppTab): ImageVector = when (tab) {
    AppTab.TODAY -> Icons.Outlined.Today
    AppTab.ACTIVITIES -> Icons.Outlined.Category
    AppTab.INSIGHTS -> Icons.Outlined.BarChart
    AppTab.CALENDAR -> Icons.Outlined.CalendarMonth
}
