package com.lifelog.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.lifelog.app.data.GoalKind
import com.lifelog.app.data.TimerMode
import com.lifelog.app.ui.AppUiState
import com.lifelog.app.ui.components.ActivityGlyph
import com.lifelog.app.ui.components.inkOn
import com.lifelog.app.ui.theme.Ink
import com.lifelog.app.ui.theme.isLifeLogDarkTheme
import com.lifelog.app.util.formatDuration
import com.lifelog.app.util.formatTimer

private val TimerDarkTop = Color(0xFF15241D)
private val TimerDarkBottom = Color(0xFF0A0F0D)
private val TimerLightTop = Color(0xFFFCF8F1)
private val TimerLightBottom = Color(0xFFF0E6D6)
private val TimerCream = Color(0xFFF4EFE5)

@Composable
fun TimerScreen(
    ui: AppUiState,
    selectedActivityId: Long?,
    onBack: () -> Unit,
    onStart: (Long, TimerMode, Int) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val timer = ui.data.activeTimer
    val activity = ui.data.activities.firstOrNull { it.id == (timer?.activityId ?: selectedActivityId) }
    var mode by rememberSaveable { mutableStateOf(TimerMode.STOPWATCH) }
    var countdownMinutes by rememberSaveable { mutableIntStateOf(25) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val darkTheme = isLifeLogDarkTheme()

    KeepScreenOn(enabled = ui.settings.keepScreenOn && timer != null)

    // The timer follows LifeLog's light/dark theme instead of being permanently dark.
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
                Button(onClick = onBack, shape = CircleShape) { Text("返回") }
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

        val now = ui.nowMs
        val elapsed = timer?.elapsedMs(now) ?: 0L
        val remaining = timer?.remainingMs(now)
        val ringRatio: Float = when {
            timer == null -> 1f
            timer.mode == TimerMode.COUNTDOWN -> if (timer.targetMs != null && timer.targetMs > 0) (elapsed.toFloat() / timer.targetMs.toFloat()).coerceIn(0f, 1f) else 0f
            else -> ((elapsed % 60_000L).toFloat() / 60_000f).coerceIn(0f, 1f)
        }
        val primaryText = when {
            timer == null -> if (mode == TimerMode.COUNTDOWN) formatTimer(countdownMinutes * 60_000L) else "00:00"
            timer.mode == TimerMode.COUNTDOWN -> formatTimer(remaining ?: 0L)
            else -> formatTimer(elapsed)
        }
        val statusLine = when {
            timer == null -> if (mode == TimerMode.COUNTDOWN) "倒计时 ${countdownMinutes} 分钟" else "准备好了就开始"
            timer.mode == TimerMode.COUNTDOWN -> "${if (timer.paused) "已暂停" else "倒计时"} · 共 ${formatDuration(timer.targetMs ?: 0L)}"
            timer.paused -> "已暂停 · 已记录 ${formatDuration(elapsed)}"
            else -> "已专注 ${formatDuration(elapsed)}"
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TimerRoundButton(
                    icon = Icons.Outlined.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                    background = roundButtonBackground,
                    tint = foreground,
                )
                ActivityGlyph(activity.icon, activity.color, size = 38.dp, iconSize = 20.dp, solid = false)
                Column(Modifier.weight(1f)) {
                    Text(activity.name, style = MaterialTheme.typography.titleLarge, color = foreground, maxLines = 1)
                    Text(
                        text = if (activity.hasGoal) "${activity.goalPeriod.shortLabel}${if (activity.goalKind == GoalKind.TARGET) "目标" else "上限"} ${formatDuration(activity.goalMinutes * 60_000L)}" else "专注计时",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondary,
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            Box(modifier = Modifier.align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
                TimerRing(
                    ratio = ringRatio,
                    accent = accent,
                    track = ringTrack,
                    size = 286.dp,
                    stroke = 10.dp,
                    dim = timer?.paused == true,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = when {
                            timer == null -> "准备开始"
                            timer.mode == TimerMode.COUNTDOWN -> if (timer.paused) "倒计时 · 已暂停" else "倒计时"
                            else -> if (timer.paused) "正计时 · 已暂停" else "正计时"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = accent.copy(alpha = 0.95f),
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        text = primaryText,
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 58.sp, lineHeight = 62.sp),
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
            Spacer(Modifier.weight(1f))

            if (timer == null) {
                IdleControls(
                    mode = mode,
                    onModeChange = { mode = it },
                    countdownMinutes = countdownMinutes,
                    onCountdownMinutesChange = { countdownMinutes = it },
                    accent = accent,
                    onAccent = onAccent,
                    controlSurface = controlSurface,
                    roundButtonBackground = roundButtonBackground,
                    foreground = foreground,
                    secondary = secondary,
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onStart(activity.id, mode, countdownMinutes)
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                ) {
                    Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("开始计时", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(20.dp))
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = onFinish,
                        modifier = Modifier.height(56.dp),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, outlineColor),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = foreground,
                            containerColor = if (darkTheme) Color.White.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Icon(Icons.Outlined.Check, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("结束", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = if (timer.paused) onResume else onPause,
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                    ) {
                        Icon(if (timer.paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, null, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (timer.paused) "继续" else "暂停", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun IdleControls(
    mode: TimerMode,
    onModeChange: (TimerMode) -> Unit,
    countdownMinutes: Int,
    onCountdownMinutesChange: (Int) -> Unit,
    accent: Color,
    onAccent: Color,
    controlSurface: Color,
    roundButtonBackground: Color,
    foreground: Color,
    secondary: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(controlSurface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TimerMode.entries.forEach { option ->
                val selected = option == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (selected) accent else Color.Transparent)
                        .clickable(interactionSource = null, indication = null) { onModeChange(option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) onAccent else foreground.copy(alpha = 0.62f),
                    )
                }
            }
        }
        if (mode == TimerMode.COUNTDOWN) {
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
                    Text("倒计时长度", style = MaterialTheme.typography.bodySmall, color = secondary)
                }
                TimerRoundButton(
                    icon = Icons.Outlined.Add,
                    contentDescription = "增加五分钟",
                    onClick = { onCountdownMinutesChange((countdownMinutes + 5).coerceAtMost(180)) },
                    background = roundButtonBackground,
                    tint = foreground,
                )
            }
        } else {
            Text("不设终点，专注当下。", style = MaterialTheme.typography.bodySmall, color = secondary)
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
        }
        // A small dot at the end of the arc gives the ring a refined, watch-like finish.
        val angle = Math.toRadians((-90f + 360f * ratio.coerceIn(0f, 1f)).toDouble())
        val radius = (this.size.width - strokePx) / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val dot = Offset(center.x + radius * kotlin.math.cos(angle).toFloat(), center.y + radius * kotlin.math.sin(angle).toFloat())
        if (ratio > 0f) drawCircle(color = accent, radius = strokePx * 0.28f, center = dot)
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
