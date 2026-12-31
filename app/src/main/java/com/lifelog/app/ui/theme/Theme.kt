package com.lifelog.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.ViewParent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.lifelog.app.R
import com.lifelog.app.data.ThemeModeOption

val Forest = Color(0xFF1F4D3A)
val ForestSoft = Color(0xFFDDEBE1)
val SuccessGreen = Color(0xFF4A9D68)
val SuccessGreenSoft = Color(0xFFDDEDE0)
val OnSuccessGreenSoft = Color(0xFF173F2A)
val Coral = Color(0xFFD9654A)
val Amber = Color(0xFFC28A2E)
val Sky = Color(0xFF467B9E)
val Plum = Color(0xFF805887)
val Sand = Color(0xFFEAE2D3)
val Ink = Color(0xFF1B2520)
val WarmPaper = Color(0xFFFCFAF6)
val WarmBackground = Color(0xFFF6F3ED)

val ActivityPalette: List<Long> = listOf(
    0xFF2A9D8F, 0xFFE76F51, 0xFF457B9D, 0xFFE9B44C, 0xFF8A5A9E,
    0xFF6C7A5C, 0xFFD65A7A, 0xFF3A8DDE, 0xFFB07C3F, 0xFF4D6F8A,
    0xFF7A9E5C, 0xFFC05A4A,
)

val ChartPalette: List<Color> = listOf(
    Color(0xFF2A9D8F), Color(0xFFE76F51), Color(0xFF457B9D), Color(0xFFE9B44C),
    Color(0xFF8A5A9E), Color(0xFF6C7A5C), Color(0xFFD65A7A), Color(0xFF3A8DDE),
    Color(0xFFB07C3F), Color(0xFF7A9E5C), Color(0xFFC05A4A), Color(0xFF4D6F8A),
)

private val LightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color(0xFFFBF8F1),
    primaryContainer = ForestSoft,
    onPrimaryContainer = Color(0xFF153629),
    secondary = Coral,
    onSecondary = Color(0xFFFFF8F1),
    secondaryContainer = Color(0xFFF8DDD4),
    onSecondaryContainer = Color(0xFF4B1C12),
    tertiary = Amber,
    onTertiary = Color(0xFFFFF8E8),
    tertiaryContainer = Color(0xFFF4E6C8),
    onTertiaryContainer = Color(0xFF3F2D08),
    background = WarmBackground,
    onBackground = Ink,
    surface = WarmPaper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFECE7DE),
    onSurfaceVariant = Color(0xFF5A655E),
    outline = Color(0xFFC7C0B4),
    outlineVariant = Color(0xFFE4DED3),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF7F2),
    surfaceContainer = Color(0xFFF4F0E8),
    surfaceContainerHigh = Color(0xFFECE7DE),
    surfaceContainerHighest = Color(0xFFE7E1D7),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DD0B6),
    onPrimary = Color(0xFF063422),
    primaryContainer = Color(0xFF24503B),
    onPrimaryContainer = Color(0xFFCCEAD9),
    secondary = Color(0xFFF3A28D),
    onSecondary = Color(0xFF4A1E14),
    secondaryContainer = Color(0xFF5F2C21),
    onSecondaryContainer = Color(0xFFFFDAD1),
    tertiary = Color(0xFFE5C17A),
    onTertiary = Color(0xFF452F08),
    tertiaryContainer = Color(0xFF5E451A),
    onTertiaryContainer = Color(0xFFFFE2A8),
    background = Color(0xFF111713),
    onBackground = Color(0xFFE7ECE8),
    surface = Color(0xFF151C18),
    onSurface = Color(0xFFE7ECE8),
    surfaceVariant = Color(0xFF3F4942),
    onSurfaceVariant = Color(0xFFBEC8C1),
    outline = Color(0xFF89938C),
    outlineVariant = Color(0xFF3F4942),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    surfaceContainerLowest = Color(0xFF0C110F),
    surfaceContainerLow = Color(0xFF151C18),
    surfaceContainer = Color(0xFF1A221D),
    surfaceContainerHigh = Color(0xFF232C26),
    surfaceContainerHighest = Color(0xFF2D3732),
)

private val DisplayFamily = FontFamily(Font(R.font.quicksand_semibold, FontWeight.SemiBold))
private val BodyFamily = FontFamily(Font(R.font.rubik_regular, FontWeight.Normal))

private val LifeLogTypography = Typography(
    displayLarge = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 54.sp, lineHeight = 58.sp, letterSpacing = (-1.2).sp),
    displayMedium = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.8).sp),
    displaySmall = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.3).sp),
    headlineMedium = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 25.sp, lineHeight = 30.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 27.sp),
    titleLarge = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = BodyFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = DisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.3.sp),
)

private val LifeLogShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

data class LifeLogExtraColors(
    val background: Color,
    val card: Color,
    val cardBorder: Color,
    val softFill: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
)

private val LocalExtraColors = staticCompositionLocalOf {
    LifeLogExtraColors(
        WarmBackground,
        WarmPaper,
        Color(0xFFE4DED3),
        Sand,
        Ink,
        Color(0xFF5A655E),
        Forest,
        Color(0xFFFBF8F1),
        SuccessGreen,
        SuccessGreenSoft,
        OnSuccessGreenSoft,
    )
}

private val LocalLifeLogDark = staticCompositionLocalOf { false }

@Composable
fun LifeLogTheme(themeMode: ThemeModeOption, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeModeOption.SYSTEM -> isSystemInDarkTheme()
        ThemeModeOption.LIGHT -> false
        ThemeModeOption.DARK -> true
    }
    val colors = if (dark) DarkColors else LightColors
    val extras = if (dark) {
        LifeLogExtraColors(
            background = colors.background,
            card = colors.surfaceContainer,
            cardBorder = colors.outlineVariant,
            softFill = colors.surfaceContainerHigh,
            textPrimary = colors.onBackground,
            textSecondary = colors.onSurfaceVariant,
            accent = colors.primary,
            onAccent = colors.onPrimary,
            success = Color(0xFF7CC99B),
            successContainer = Color(0xFF1B3B2B),
            onSuccessContainer = Color(0xFFD9F0E3),
        )
    } else {
        LifeLogExtraColors(
            background = colors.background,
            card = colors.surface,
            cardBorder = colors.outlineVariant,
            softFill = colors.surfaceContainerHigh,
            textPrimary = colors.onBackground,
            textSecondary = colors.onSurfaceVariant,
            accent = colors.primary,
            onAccent = colors.onPrimary,
            success = SuccessGreen,
            successContainer = SuccessGreenSoft,
            onSuccessContainer = OnSuccessGreenSoft,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(LocalExtraColors provides extras, LocalLifeLogDark provides dark) {
        MaterialTheme(
            colorScheme = colors,
            typography = LifeLogTypography,
            shapes = LifeLogShapes,
            content = content,
        )
    }
}

@Composable
fun lifeLogColors(): LifeLogExtraColors = LocalExtraColors.current

@Composable
fun isLifeLogDarkTheme(): Boolean = LocalLifeLogDark.current

/**
 * ModalBottomSheet lives in its own dialog window. The activity's status-bar
 * flags do not reach that window, so each sheet syncs its own icons with the
 * app theme while it is visible.
 */
@Composable
fun SyncDialogSystemBars() {
    val dark = LocalLifeLogDark.current
    val view = LocalView.current
    val window = remember(view) {
        var parent: ViewParent? = view.parent
        while (parent != null && parent !is DialogWindowProvider) parent = parent.parent
        (parent as? DialogWindowProvider)?.window
    }
    if (!view.isInEditMode) {
        SideEffect {
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
