package com.lifelog.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.outlined.Settings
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
import com.lifelog.app.data.NavStyleOption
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
import com.lifelog.app.ui.theme.LifeLogMotion
import com.lifelog.app.ui.theme.lifeLogColors

private sealed interface RootDestination {
    data class Tab(val tab: AppTab) : RootDestination
    data class Detail(val activityId: Long) : RootDestination
    data object Manager : RootDestination
}

private sealed interface RootContent {
    data object Splash : RootContent
    data class Timer(val overlay: Overlay.Timer) : RootContent
    data object Main : RootContent
}

private fun RootDestination.movesForwardFrom(previous: RootDestination): Boolean = when {
    this is RootDestination.Tab && previous is RootDestination.Tab -> this.tab.ordinal >= previous.tab.ordinal
    this is RootDestination.Tab -> false
    else -> true
}

@Composable
fun LifeLogRoot(vm: AppViewModel = viewModel()) {
    val ui by vm.uiState.collectAsState()
    val currentTab by vm.tab.collectAsState()
    val overlay by vm.overlay.collectAsState()
    val activityDetailId by vm.activityDetailId.collectAsState()
    val activityManagerOpen by vm.activityManagerOpen.collectAsState()
    val destination: RootDestination = activityDetailId?.let { RootDestination.Detail(it) }
        ?: if (activityManagerOpen) RootDestination.Manager else RootDestination.Tab(currentTab)
    val rootContent: RootContent = when {
        !ui.ready -> RootContent.Splash
        overlay is Overlay.Timer -> RootContent.Timer(overlay as Overlay.Timer)
        else -> RootContent.Main
    }

    LifeLogTheme(themeMode = ui.settings.themeMode) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            AnimatedContent(
                targetState = rootContent,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val involvesTimer = targetState is RootContent.Timer || initialState is RootContent.Timer
                    if (involvesTimer) {
                        val enter = fadeIn(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) +
                            scaleIn(
                                animationSpec = tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing),
                                initialScale = 0.985f,
                            )
                        val exit = fadeOut(tween(LifeLogMotion.FAST_MS, easing = LifeLogMotion.Easing)) +
                            scaleOut(
                                animationSpec = tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing),
                                targetScale = 1.01f,
                            )
                        enter togetherWith exit
                    } else {
                        fadeIn(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) togetherWith
                            fadeOut(tween(LifeLogMotion.FAST_MS, easing = LifeLogMotion.Easing))
                    }
                },
                label = "rootContent",
            ) { content ->
                when (content) {
                    RootContent.Splash -> SplashScreen()
                    is RootContent.Timer -> {
                        val timerOverlay = content.overlay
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
                    }
                    RootContent.Main -> {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (activityDetailId == null && !activityManagerOpen) {
                            LifeBottomBar(
                                selected = currentTab,
                                navStyle = ui.settings.navStyle,
                                onSelect = vm::selectTab,
                                onOpenSettings = vm::openSettings,
                            )
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .statusBarsPadding()
                            .then(if (activityDetailId != null || activityManagerOpen) Modifier.navigationBarsPadding() else Modifier),
                    ) {
                        AnimatedContent(
                            targetState = destination,
                            modifier = Modifier.fillMaxSize(),
                            transitionSpec = {
                                val forward = targetState.movesForwardFrom(initialState)
                                val enter = fadeIn(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) +
                                    slideInHorizontally(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) { width ->
                                        if (forward) width / 12 else -width / 12
                                    }
                                val exit = fadeOut(tween(LifeLogMotion.FAST_MS, easing = LifeLogMotion.Easing)) +
                                    slideOutHorizontally(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) { width ->
                                        if (forward) -width / 16 else width / 16
                                    }
                                enter togetherWith exit
                            },
                            label = "mainDestination",
                        ) { dest ->
                            when (dest) {
                                is RootDestination.Detail -> {
                                    val detailId = dest.activityId
                                    ActivityDetailScreen(
                                        ui = ui,
                                        activityId = detailId,
                                        onBack = vm::closeActivityDetail,
                                        onEditActivity = { vm.openActivityEditor(detailId) },
                                        onOpenActions = { vm.openActivityActions(detailId) },
                                        onEditLog = { id -> vm.openLogEditor(logId = id) },
                                        onAddLog = { vm.openLogEditor(activityId = detailId) },
                                    )
                                }
                                RootDestination.Manager -> ActivityManagerScreen(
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
                                is RootDestination.Tab -> when (dest.tab) {
                                    AppTab.TODAY -> TodayScreen(
                                        ui = ui,
                                        onOpenActivityActions = vm::openActivityActions,
                                        onOpenActiveTimer = { vm.openTimer() },
                                        onPause = vm::pauseTimer,
                                        onResume = vm::resumeTimer,
                                        onFinish = vm::finishTimer,
                                        onAddLog = { vm.openLogEditor() },
                                        onEditLog = { id -> vm.openLogEditor(logId = id) },
                                        onOpenActivities = vm::openActivityManager,
                                    )
                                    AppTab.ACTIVITIES -> ActivitiesScreen(
                                        ui = ui,
                                        onNewActivity = { vm.openActivityEditor() },
                                        onOpenActivityActions = vm::openActivityActions,
                                        onOpenActiveTimer = { vm.openTimer() },
                                    )
                                    AppTab.INSIGHTS -> InsightsScreen(
                                        ui = ui,
                                        onOpenActivityActions = vm::openActivityActions,
                                        onOpenActivityDetail = vm::openActivityDetail,
                                    )
                                    AppTab.CALENDAR -> CalendarScreen(
                                        ui = ui,
                                        onAddLogAt = { startMs -> vm.openLogEditor(presetStartMs = startMs) },
                                        onEditLog = { id -> vm.openLogEditor(logId = id) },
                                        onOpenActiveTimer = { vm.openTimer() },
                                    )
                                }
                            }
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
private fun LifeBottomBar(
    selected: AppTab,
    navStyle: NavStyleOption,
    onSelect: (AppTab) -> Unit,
    onOpenSettings: () -> Unit,
) {
    when (navStyle) {
        NavStyleOption.FLOATING -> Box(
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
                BottomBarItems(
                    selected = selected,
                    onSelect = onSelect,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.padding(6.dp),
                )
            }
        }
        NavStyleOption.FIXED -> Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, lifeLogColors().cardBorder),
            shadowElevation = 0.dp,
            tonalElevation = 1.dp,
        ) {
            BottomBarItems(
                selected = selected,
                onSelect = onSelect,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.navigationBarsPadding().padding(horizontal = 18.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun BottomBarItems(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
                    .clickable(role = Role.Tab) { onSelect(tab) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(tabIcon(tab), contentDescription = tab.label, tint = content, modifier = Modifier.size(23.dp))
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(23.dp))
                .clickable(role = Role.Button) { onOpenSettings() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Settings,
                contentDescription = "设置",
                tint = lifeLogColors().textSecondary,
                modifier = Modifier.size(23.dp),
            )
        }
    }
}

private fun tabIcon(tab: AppTab): ImageVector = when (tab) {
    AppTab.TODAY -> Icons.Outlined.Today
    AppTab.ACTIVITIES -> Icons.Outlined.Category
    AppTab.INSIGHTS -> Icons.Outlined.BarChart
    AppTab.CALENDAR -> Icons.Outlined.CalendarMonth
}
