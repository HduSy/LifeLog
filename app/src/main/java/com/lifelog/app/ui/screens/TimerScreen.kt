package com.lifelog.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.lifelog.app.data.GoalKind
import com.lifelog.app.data.Mood
import com.lifelog.app.data.TimerMode
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.SegmentedOptions
import com.lifelog.app.ui.theme.Ink
import com.lifelog.app.ui.theme.LifeLogMotion
import com.lifelog.app.ui.theme.SyncDialogSystemBars
import com.lifelog.app.ui.theme.isLifeLogDarkTheme
import com.lifelog.app.ui.theme.lifeLogColors
import com.lifelog.app.ui.components.inkOn
import com.lifelog.app.util.formatDuration
import com.lifelog.app.util.formatTimer
import com.lifelog.app.util.progressForActivity

private val TimerDarkTop = Color(0xFF15241D)
private val TimerDarkBottom = Color(0xFF0A0F0D)
private val TimerLightTop = Color(0xFFFCF8F1)
private val TimerLightBottom = Color(0xFFF0E6D6)
private val TimerCream = Color(0xFFF4EFE5)
private val AbandonRed = Color(0xFFD9534F)
private val FocusSideButton = Color(0xFF1C1C1E)
private val FocusCenterButton = Color(0xFF2C2C2E)
private val FocusSideTint = Color(0xFFC7C7CC)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    ui: AppUiState,
    selectedActivityId: Long?,
    initialMode: TimerMode? = null,
    onBack: () -> Unit,
    onStart: (Long, TimerMode, Int, String) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    onSetMood: (String) -> Unit,
) {
    val context = LocalContext.current
    val timer = ui.data.activeTimer
    val activity = ui.data.activities.firstOrNull { it.id == (timer?.activityId ?: selectedActivityId) }
    var mode by rememberSaveable(activity?.id, initialMode) { mutableStateOf(initialMode ?: TimerMode.STOPWATCH) }
    var countdownMinutes by rememberSaveable { mutableIntStateOf(25) }
    var pendingMood by rememberSaveable { mutableStateOf("") }
    var focusMode by rememberSaveable(activity?.id) { mutableStateOf(false) }
    var showMoodSheet by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val darkTheme = isLifeLogDarkTheme()
    // Keep the bottom bar at the same height even while focus mode hides the navigation bar.
    val navigationBarBottom = with(LocalDensity.current) {
        WindowInsets.navigationBarsIgnoringVisibility.getBottom(this).toDp()
    }

    KeepScreenOn(enabled = (ui.settings.keepScreenOn && timer != null) || focusMode)
    BackHandler(enabled = focusMode) { focusMode = false }
    FocusSystemBars(enabled = focusMode)

    val background = if (darkTheme) {
        Brush.verticalGradient(listOf(TimerDarkTop, TimerDarkBottom))
    } else {
        Brush.verticalGradient(listOf(TimerLightTop, TimerLightBottom))
    }
    val foreground = if (darkTheme) TimerCream else Ink

    Box(modifier = Modifier.fillMaxSize().background(background)) {
        if (activity == null) {
            Column(
                modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("找不到这个活动", style = MaterialTheme.typography.headlineMedium, color = foreground)
                Spacer(Modifier.height(16.dp))
                androidx.compose.material3.Button(onClick = onBack, shape = CircleShape) { Text("返回") }
            }
            return@Box
        }

        val baseColor = Color(activity.color)
        val accent = if (darkTheme) lerp(baseColor, Color.White, 0.16f) else baseColor
        val onAccent = inkOn(accent)
        val secondary = if (darkTheme) TimerCream.copy(alpha = 0.58f) else Ink.copy(alpha = 0.56f)
        val controlSurface = if (darkTheme) Color.White.copy(alpha = 0.07f) else MaterialTheme.colorScheme.surfaceContainerHigh
        val roundButtonBackground = if (darkTheme) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerHigh
        val ringTrack = if (darkTheme) Color.White.copy(alpha = 0.08f) else accent.copy(alpha = 0.16f)
        val outlineColor = if (darkTheme) TimerCream.copy(alpha = 0.22f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        val displayMode = timer?.mode ?: mode
        val displayedMood = if (timer != null) timer.mood else pendingMood
        val now = ui.nowMs
        val elapsed = timer?.elapsedMs(now) ?: 0L
        val remaining = timer?.remainingMs(now)
        val currentTarget = timer?.targetMs ?: if (displayMode == TimerMode.COUNTDOWN || displayMode == TimerMode.POMODORO) countdownMinutes * 60_000L else null
        val ringRatio: Float = when {
            timer == null -> 0f
            timer.mode == TimerMode.STOPWATCH -> ((elapsed % 60_000L).toFloat() / 60_000f).coerceIn(0f, 1f)
            else -> if ((currentTarget ?: 0L) > 0L) (elapsed.toFloat() / currentTarget!!.toFloat()).coerceIn(0f, 1f) else 0f
        }
        val animatedRingRatio by animateFloatAsState(
            targetValue = ringRatio,
            animationSpec = tween(LifeLogMotion.RING_MS, easing = LinearEasing),
            label = "timerRing",
        )
        val primaryText = when {
            timer == null -> if (displayMode == TimerMode.STOPWATCH) "00:00" else formatTimer(countdownMinutes * 60_000L)
            timer.mode == TimerMode.STOPWATCH -> formatTimer(elapsed)
            else -> formatTimer(remaining ?: 0L)
        }
        val modeLabel = when {
            displayMode == TimerMode.POMODORO && timer != null -> if (timer.pomodoroBreak) "休息 · ${timer.pomodoroRound}/${timer.pomodoroRounds}" else "专注 · ${timer.pomodoroRound}/${timer.pomodoroRounds}"
            else -> displayMode.label
        }
        val statusLine = when {
            timer == null -> when (displayMode) {
                TimerMode.STOPWATCH -> "不设终点，专注当下。"
                TimerMode.COUNTDOWN -> "倒计时 ${countdownMinutes} 分钟"
                TimerMode.POMODORO -> "${countdownMinutes} 分钟专注 · 5 分钟休息"
            }
            timer.mode == TimerMode.POMODORO && timer.pomodoroBreak -> if (timer.paused) "已暂停 · 休息一下" else "休息一下，下一轮马上开始"
            timer.paused -> "已暂停 · 已计时 ${formatDuration(elapsed)}"
            timer.mode == TimerMode.COUNTDOWN -> "倒计时 · 共 ${formatDuration(timer.targetMs ?: 0L)}"
            timer.mode == TimerMode.POMODORO -> "专注中 · 第 ${timer.pomodoroRound} 个番茄"
            else -> "已计时 ${formatDuration(elapsed)}"
        }
        val scrollState = rememberScrollState()

        if (showDiscardConfirm && timer != null) {
            AbandonTimerDialog(
                onDismiss = { showDiscardConfirm = false },
                onConfirm = {
                    showDiscardConfirm = false
                    onDiscard()
                },
            )
        }

        // Focus mode is intentionally a different, near-empty screen: pure black,
        // no header, no goal card, no chrome, and the system bars hidden.
        if (focusMode && timer != null) {
            FocusTimerContent(
                activity = activity,
                primaryText = primaryText,
                ringRatio = animatedRingRatio,
                accent = accent,
                paused = timer.paused,
            )
            // Reuse the normal bottom bar geometry; only its colors change in focus mode.
            TimerBottomBar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = navigationBarBottom)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                timer = timer,
                paused = timer.paused,
                accent = accent,
                onAccent = onAccent,
                foreground = foreground,
                darkTheme = darkTheme,
                outlineColor = outlineColor,
                onStart = {},
                onPause = onPause,
                onResume = onResume,
                onFinish = onFinish,
                onDiscard = { showDiscardConfirm = true },
                focusStyle = true,
            )
            return@Box
        }

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            TimerHeader(
                activity = activity,
                foreground = foreground,
                secondary = secondary,
                accent = accent,
                focusMode = focusMode,
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val viewportHeight = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .heightIn(min = viewportHeight)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Spacer(Modifier.height(8.dp))
                    Box(contentAlignment = Alignment.Center) {
                        TimerRing(
                            ratio = animatedRingRatio,
                            accent = accent,
                            track = ringTrack,
                            size = 286.dp,
                            stroke = 10.dp,
                            dim = timer?.paused == true,
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = modeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = accent.copy(alpha = 0.95f),
                                letterSpacing = 1.2.sp,
                            )
                            Text(
                                text = primaryText,
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 56.sp, lineHeight = 60.sp),
                                color = foreground,
                                maxLines = 1,
                            )
                            Text(
                                text = statusLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = secondary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))

                    if (!focusMode) {
                        AnimatedVisibility(
                            visible = timer == null,
                            enter = fadeIn(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) +
                                expandVertically(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)),
                            exit = fadeOut(tween(LifeLogMotion.FAST_MS, easing = LifeLogMotion.Easing)) +
                                shrinkVertically(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)),
                        ) {
                            Column {
                                ModeSetup(
                                    mode = mode,
                                    onModeChange = { mode = it },
                                    countdownMinutes = countdownMinutes,
                                    onCountdownMinutesChange = { countdownMinutes = it },
                                    accent = accent,
                                    foreground = foreground,
                                    secondary = secondary,
                                    roundButtonBackground = roundButtonBackground,
                                    activeTimer = false,
                                )
                                Spacer(Modifier.height(16.dp))
                            }
                        }

                        if (activity.hasGoal) {
                            TimerGoalCard(
                                ui = ui,
                                activity = activity,
                                active = timer,
                                accent = accent,
                                foreground = foreground,
                                secondary = secondary,
                                outlineColor = outlineColor,
                            )
                            Spacer(Modifier.height(14.dp))
                        }

                        AnimatedVisibility(
                            visible = timer != null,
                            enter = fadeIn(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) +
                                expandVertically(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)),
                            exit = fadeOut(tween(LifeLogMotion.FAST_MS, easing = LifeLogMotion.Easing)) +
                                shrinkVertically(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)),
                        ) {
                            QuickActionsRow(
                                mood = Mood.fromKey(displayedMood),
                                onMoodClick = { showMoodSheet = true },
                                onFocusClick = { focusMode = true },
                                controlSurface = controlSurface,
                                foreground = foreground,
                                accent = accent,
                            )
                        }
                    }
                    Spacer(Modifier.height(150.dp))
                }
            }
        }

        TimerBottomBar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = navigationBarBottom)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            timer = timer,
            paused = timer?.paused == true,
            accent = accent,
            onAccent = onAccent,
            foreground = foreground,
            darkTheme = darkTheme,
            outlineColor = outlineColor,
            onStart = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                onStart(activity.id, mode, countdownMinutes, pendingMood)
            },
            onPause = onPause,
            onResume = onResume,
            onFinish = onFinish,
            onDiscard = { showDiscardConfirm = true },
        )

        if (showMoodSheet) {
            MoodPickerSheet(
                selected = Mood.fromKey(displayedMood),
                onSelect = { key ->
                    if (timer != null) onSetMood(key) else pendingMood = key
                    showMoodSheet = false
                },
                onDismiss = { showMoodSheet = false },
            )
        }

    }
}

@Composable
private fun AbandonTimerDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.84f),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 24.dp,
        ) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp)) {
                SyncDialogSystemBars()
                Text(
                    "放弃计时器？",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = lifeLogColors().textPrimary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "到目前为止追踪的时间将不会被保存。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = lifeLogColors().textSecondary,
                )
                Spacer(Modifier.height(26.dp))
                Surface(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    color = lifeLogColors().softFill,
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
                        Text("取消", style = MaterialTheme.typography.titleMedium, color = lifeLogColors().textPrimary)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Surface(
                    onClick = onConfirm,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    color = AbandonRed,
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
                        Text("放弃", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusTimerContent(
    activity: com.lifelog.app.data.Activity,
    primaryText: String,
    ringRatio: Float,
    accent: Color,
    paused: Boolean,
) {
    val ringAccent = lerp(accent, Color.Black, 0.18f)
    val ringTrack = ringAccent.copy(alpha = 0.32f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .semantics { contentDescription = "专注模式" },
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1.72f))
            Box(contentAlignment = Alignment.Center) {
                TimerRing(
                    ratio = ringRatio,
                    accent = ringAccent,
                    track = ringTrack,
                    size = 296.dp,
                    stroke = 12.dp,
                    dim = paused,
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    Text(
                        text = primaryText,
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, lineHeight = 70.sp),
                        color = TimerCream,
                        maxLines = 1,
                    )
                    Surface(
                        shape = CircleShape,
                        color = ringAccent.copy(alpha = 0.26f),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 5.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ActivityGlyph(activity.icon, activity.color, size = 30.dp, iconSize = 16.dp, solid = true)
                            Text(activity.name, style = MaterialTheme.typography.labelLarge, color = TimerCream, maxLines = 1)
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            // Reserve the space the shared bottom bar occupies so the ring stays above it.
            Spacer(Modifier.height(114.dp))
        }
    }
}

@Composable
private fun FocusSystemBars(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled) {
        val window = view.context.findActivity()?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            if (enabled) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            window?.let { WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.systemBars()) }
        }
    }
}

@Composable
private fun TimerHeader(
    activity: com.lifelog.app.data.Activity,
    foreground: Color,
    secondary: Color,
    accent: Color,
    focusMode: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (focusMode) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Spa, null, tint = accent, modifier = Modifier.size(21.dp))
                Column {
                    Text("专注模式", style = MaterialTheme.typography.titleLarge, color = foreground)
                    Text(activity.name, style = MaterialTheme.typography.bodySmall, color = secondary, maxLines = 1)
                }
            }
        } else {
            ActivityGlyph(activity.icon, activity.color, size = 40.dp, iconSize = 21.dp, solid = false)
            Column(Modifier.weight(1f)) {
                Text(activity.name, style = MaterialTheme.typography.titleLarge, color = foreground, maxLines = 1)
                Text(
                    text = if (activity.hasGoal) "${activity.goalPeriod.shortLabel}${if (activity.goalKind == GoalKind.TARGET) "目标" else "上限"} ${formatDuration(activity.goalMinutes * 60_000L)}" else "专注计时",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ModeSetup(
    mode: TimerMode,
    onModeChange: (TimerMode) -> Unit,
    countdownMinutes: Int,
    onCountdownMinutesChange: (Int) -> Unit,
    accent: Color,
    foreground: Color,
    secondary: Color,
    roundButtonBackground: Color,
    activeTimer: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        SegmentedOptions(
            options = TimerMode.entries.map { it.label },
            selectedIndex = TimerMode.entries.indexOf(mode),
            onSelect = { onModeChange(TimerMode.entries[it]) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (mode == TimerMode.COUNTDOWN || mode == TimerMode.POMODORO) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TimerRoundButton(
                    icon = Icons.Outlined.Remove,
                    contentDescription = "减少五分钟",
                    onClick = { onCountdownMinutesChange((countdownMinutes - 5).coerceAtLeast(5)) },
                    background = roundButtonBackground,
                    tint = foreground,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$countdownMinutes 分钟", style = MaterialTheme.typography.titleLarge, color = foreground)
                    Text(
                        if (mode == TimerMode.POMODORO) "专注时长 · 5 分钟休息 · 4 个番茄" else "倒计时长度",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondary,
                    )
                }
                TimerRoundButton(
                    icon = Icons.Outlined.Add,
                    contentDescription = "增加五分钟",
                    onClick = { onCountdownMinutesChange((countdownMinutes + 5).coerceAtMost(if (mode == TimerMode.POMODORO) 120 else 180)) },
                    background = roundButtonBackground,
                    tint = foreground,
                )
            }
        }
    }
}

@Composable
private fun TimerGoalCard(
    ui: AppUiState,
    activity: com.lifelog.app.data.Activity,
    active: com.lifelog.app.data.ActiveTimer?,
    accent: Color,
    foreground: Color,
    secondary: Color,
    outlineColor: Color,
) {
    val progress = progressForActivity(activity, ui.data.logs, ui.nowMs, ui.settings.weekStartsMonday, active) ?: return
    val overLimit = progress.overLimit
    val overTarget = progress.overTarget
    val highlight = when {
        overLimit -> MaterialTheme.colorScheme.error
        overTarget -> lifeLogColors().success
        else -> accent
    }
    val cardColor = when {
        overLimit -> MaterialTheme.colorScheme.errorContainer
        overTarget -> lifeLogColors().successContainer
        else -> lifeLogColors().card
    }
    val textColor = when {
        overLimit -> MaterialTheme.colorScheme.onErrorContainer
        overTarget -> lifeLogColors().onSuccessContainer
        else -> foreground
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = cardColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, outlineColor),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "${activity.goalPeriod.shortLabel}${if (activity.goalKind == GoalKind.TARGET) "目标" else "上限"} ${formatDuration(progress.targetMs)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = textColor,
                    )
                    Text(
                        when {
                            progress.overTarget -> progress.targetOverStatus
                            progress.kind == GoalKind.TARGET && progress.achieved -> "已达成"
                            progress.kind == GoalKind.TARGET -> "距离目标还差 ${formatDuration(progress.remainingMs.coerceAtLeast(0L))}"
                            else -> progress.limitStatus
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overTarget || overLimit) highlight else secondary,
                    )
                }
                Text(
                    "${(progress.percentRatio * 100f).toInt()}%",
                    style = MaterialTheme.typography.headlineSmall,
                    color = highlight,
                )
            }
            com.lifelog.app.ui.components.ProgressTrack(
                ratio = progress.displayRatio,
                color = highlight,
                height = 7.dp,
            )
            val live = if (active != null) com.lifelog.app.util.activeMsInRange(active, ui.nowMs, progress.range) else 0L
            val saved = (progress.progressMs - live).coerceAtLeast(0L)
            Text(
                "已保存 ${formatDuration(saved)}" + if (active != null && active.tracksActivity) " · 本次 ${formatDuration(active.elapsedMs(ui.nowMs))}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
            )
        }
    }
}

@Composable
private fun QuickActionsRow(
    mood: Mood?,
    onMoodClick: () -> Unit,
    onFocusClick: () -> Unit,
    controlSurface: Color,
    foreground: Color,
    accent: Color,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            onClick = onMoodClick,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(24.dp),
            color = if (mood != null) accent.copy(alpha = 0.14f) else controlSurface,
        ) {
            Column(
                modifier = Modifier.padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                if (mood != null) {
                    Text(mood.emoji, fontSize = 26.sp)
                } else {
                    Icon(Icons.Outlined.Mood, null, tint = foreground, modifier = Modifier.size(25.dp))
                }
                Text(if (mood != null) "心情 · ${mood.label}" else "心情", style = MaterialTheme.typography.labelMedium, color = foreground, maxLines = 1)
            }
        }
        Surface(
            onClick = onFocusClick,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(24.dp),
            color = controlSurface,
        ) {
            Column(
                modifier = Modifier.padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(Icons.Outlined.Spa, null, tint = foreground, modifier = Modifier.size(25.dp))
                Text("专注", style = MaterialTheme.typography.labelMedium, color = foreground, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoodPickerSheet(selected: Mood?, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SyncDialogSystemBars()
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("此刻的心情", style = MaterialTheme.typography.headlineMedium, color = lifeLogColors().textPrimary)
                Text("这次计时结束时，会和记录一起保存。", style = MaterialTheme.typography.bodySmall, color = lifeLogColors().textSecondary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Mood.entries.forEach { mood ->
                    val isSelected = mood == selected
                    Surface(
                        onClick = { onSelect(mood.key) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else lifeLogColors().softFill,
                        border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 13.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(mood.emoji, fontSize = 27.sp)
                            Text(mood.label, style = MaterialTheme.typography.labelMedium, color = lifeLogColors().textPrimary, maxLines = 1)
                        }
                    }
                }
            }
            if (selected != null) {
                TextButton(onClick = { onSelect("") }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("不记录心情", color = lifeLogColors().textSecondary)
                }
            }
        }
    }
}

@Composable
private fun TimerBottomBar(
    modifier: Modifier,
    timer: com.lifelog.app.data.ActiveTimer?,
    paused: Boolean,
    accent: Color,
    onAccent: Color,
    foreground: Color,
    darkTheme: Boolean,
    outlineColor: Color,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    focusStyle: Boolean = false,
) {
    AnimatedContent(
        targetState = timer != null,
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
        transitionSpec = {
            val enter = fadeIn(tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing)) +
                scaleIn(
                    animationSpec = tween(LifeLogMotion.STANDARD_MS, easing = LifeLogMotion.Easing),
                    initialScale = 0.96f,
                )
            val exit = fadeOut(tween(LifeLogMotion.FAST_MS, easing = LifeLogMotion.Easing)) +
                scaleOut(
                    animationSpec = tween(LifeLogMotion.FAST_MS, easing = LifeLogMotion.Easing),
                    targetScale = 0.97f,
                )
            enter togetherWith exit
        },
        label = "timerBottomBar",
    ) { running ->
        TimerBottomBarContent(
            modifier = Modifier,
            timer = if (running) timer else null,
            paused = paused,
            accent = accent,
            onAccent = onAccent,
            foreground = foreground,
            darkTheme = darkTheme,
            outlineColor = outlineColor,
            onStart = onStart,
            onPause = onPause,
            onResume = onResume,
            onFinish = onFinish,
            onDiscard = onDiscard,
            focusStyle = focusStyle,
        )
    }
}

@Composable
private fun TimerBottomBarContent(
    modifier: Modifier,
    timer: com.lifelog.app.data.ActiveTimer?,
    paused: Boolean,
    accent: Color,
    onAccent: Color,
    foreground: Color,
    darkTheme: Boolean,
    outlineColor: Color,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    focusStyle: Boolean = false,
) {
    if (timer == null) {
        Surface(
            onClick = onStart,
            modifier = modifier.fillMaxWidth().height(58.dp),
            shape = CircleShape,
            color = accent,
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Outlined.PlayArrow, null, tint = onAccent, modifier = Modifier.size(23.dp))
                Spacer(Modifier.width(7.dp))
                Text("开始计时", style = MaterialTheme.typography.labelLarge, color = onAccent)
            }
        }
        return
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(34.dp),
        color = if (focusStyle) Color.Transparent else MaterialTheme.colorScheme.surface,
        border = if (focusStyle) null else androidx.compose.foundation.BorderStroke(1.dp, outlineColor.copy(alpha = 0.6f)),
        shadowElevation = if (focusStyle) 0.dp else 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TimerActionButton(
                icon = Icons.Outlined.DeleteOutline,
                contentDescription = "放弃",
                onClick = onDiscard,
                size = 50.dp,
                background = when {
                    focusStyle -> FocusSideButton
                    darkTheme -> Color(0xFF3E2522)
                    else -> Color(0xFFF7DBD4)
                },
                tint = when {
                    focusStyle -> FocusSideTint
                    darkTheme -> Color(0xFFF0A69A)
                    else -> Color(0xFFC15745)
                },
            )
            TimerActionButton(
                icon = if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                contentDescription = if (paused) "继续" else "暂停",
                onClick = if (paused) onResume else onPause,
                size = 64.dp,
                background = if (focusStyle) FocusCenterButton else accent,
                tint = if (focusStyle) Color.White else onAccent,
            )
            TimerActionButton(
                icon = Icons.Outlined.Check,
                contentDescription = "完成",
                onClick = onFinish,
                size = 50.dp,
                background = when {
                    focusStyle -> FocusSideButton
                    darkTheme -> Color(0xFF203C2E)
                    else -> Color(0xFFDCECE2)
                },
                tint = when {
                    focusStyle -> FocusSideTint
                    darkTheme -> Color(0xFFB9DFC8)
                    else -> Color(0xFF1F4D3A)
                },
            )
        }
    }
}

@Composable
private fun TimerActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    size: Dp,
    background: Color,
    tint: Color,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(size),
        shape = CircleShape,
        color = background,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(if (size > 55.dp) 27.dp else 22.dp))
        }
    }
}

@Composable
private fun TimerRing(ratio: Float, accent: Color, track: Color, size: Dp, stroke: Dp, dim: Boolean) {
    Canvas(modifier = Modifier.size(size)) {
        val strokePx = stroke.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
        drawArc(
            color = track,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        if (ratio > 0f) {
            drawArc(
                color = accent.copy(alpha = if (dim) 0.5f else 1f),
                startAngle = -90f,
                sweepAngle = 360f * ratio.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            val angle = Math.toRadians((-90f + 360f * ratio.coerceIn(0f, 1f)).toDouble())
            val radius = (this.size.width - strokePx) / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val dot = Offset(center.x + radius * kotlin.math.cos(angle).toFloat(), center.y + radius * kotlin.math.sin(angle).toFloat())
            drawCircle(color = accent, radius = strokePx * 0.28f, center = dot)
        }
    }
}

@Composable
private fun TimerRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    background: Color,
    tint: Color,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(42.dp),
        shape = CircleShape,
        color = background,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled) {
        val window = view.context.findActivity()?.window
        if (enabled && window != null) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            if (window != null) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
