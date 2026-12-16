package com.timegrain.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import com.timegrain.R

/** 一套调色板 */
data class Palette(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val cardHi: Color,
    val stroke: Color,
    val text: Color,
    val textSub: Color,
    val textDim: Color,
    val cyan: Color,
    val purple: Color,
    val blue: Color,
    val indigo: Color,
    val red: Color,
    val green: Color,
    val orange: Color,
    val yellow: Color,
    /** 睡眠专用色：柔和的雾蓝，比紫色更像夜晚，看着不刺眼 */
    val sleep: Color
)

/** Catppuccin Mocha */
val DarkPalette = Palette(
    isDark = true,
    bg = Color(0xFF11111B),      // Crust
    card = Color(0xFF1E1E2E),    // Base：比 Surface0 更暗更干净
    cardHi = Color(0xFF313244),  // Surface0
    stroke = Color(0x2EE0E0E0),
    text = Color(0xFFCDD6F4),    // Text
    textSub = Color(0xFFA6ADC8), // Subtext0
    textDim = Color(0xFF6C7086), // Overlay0
    cyan = Color(0xFF74C7EC),    // Sapphire
    purple = Color(0xFFCBA6F7),  // Mauve
    blue = Color(0xFF89B4FA),    // Blue
    indigo = Color(0xFFB4BEFE),  // Lavender
    red = Color(0xFFF38BA8),     // Red
    green = Color(0xFFA6E3A1),   // Green
    orange = Color(0xFFFAB387),  // Peach
    yellow = Color(0xFFF9E2AF),  // Yellow
    sleep = Color(0xFF5E8CFF)    // 鲜亮的蓝，醒目但不刺眼
)

/** Catppuccin Latte */
val LightPalette = Palette(
    isDark = false,
    bg = Color(0xFFEFF1F5),      // Base
    card = Color(0xFFFFFFFF),
    cardHi = Color(0xFFCCD0DA),  // Surface0
    stroke = Color(0x1A4C4F69),
    text = Color(0xFF4C4F69),    // Text
    textSub = Color(0xFF6C6F85), // Subtext0
    textDim = Color(0xFF9CA0B0), // Overlay0
    cyan = Color(0xFF209FB5),    // Sapphire
    purple = Color(0xFF8839EF),  // Mauve
    blue = Color(0xFF1E66F5),    // Blue
    indigo = Color(0xFF7287FD),  // Lavender
    red = Color(0xFFD20F39),     // Red
    green = Color(0xFF40A02B),   // Green
    orange = Color(0xFFFE640B),  // Peach
    yellow = Color(0xFFDF8E1D),  // Yellow
    sleep = Color(0xFF2456D8)    // 饱和深蓝，白底上够鲜
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

/** 衬线标题字体：Noto Serif SC 子集（OFL），只含标题/节气/月相用到的字，约 19KB，不随系统缺失而失效 */
val AppSerif = FontFamily(Font(R.font.noto_serif_sc_semi, weight = FontWeight.SemiBold))

/** 主题色访问器，随当前主题切换。只能在 Composable 中读取。 */
object Ink {
    val Bg: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.bg
    val Card: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.card
    val CardHi: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.cardHi
    val Stroke: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.stroke
    val Text: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.text
    val TextSub: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.textSub
    val TextDim: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.textDim
    val Cyan: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.cyan
    val Purple: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.purple
    val Blue: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.blue
    val Indigo: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.indigo
    val Red: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.red
    val Green: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.green
    val Orange: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.orange
    val Yellow: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.yellow
    val Sleep: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.sleep
}

@Composable
fun TimeGrainTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.cyan,
            onPrimary = palette.bg,
            secondary = palette.purple,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.card,
            onSurface = palette.text,
            surfaceVariant = palette.cardHi,
            onSurfaceVariant = palette.textSub,
            error = palette.red
        )
    } else {
        lightColorScheme(
            primary = palette.cyan,
            onPrimary = Color.White,
            secondary = palette.purple,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.card,
            onSurface = palette.text,
            surfaceVariant = palette.cardHi,
            onSurfaceVariant = palette.textSub,
            error = palette.red
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            try {
                val window = (view.context as Activity).window
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            } catch (t: Throwable) {
                // 忽略非 Activity 环境
            }
        }
    }

    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
