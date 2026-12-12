package com.vortex.pumpkhoj.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.vortex.pumpkhoj.data.Settings
import com.vortex.pumpkhoj.data.ThemeMode

@Immutable
data class AppPalette(
    val id: String,
    val name: String,
    val tagline: String,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
)

val Palettes = listOf(
    AppPalette("mint", "Eco Mint", "Fresh, calm and clean", Color(0xFF00A884), Color(0xFF0EA5E9), Color(0xFFF59E0B)),
    AppPalette("ocean", "Deep Ocean", "Confident and focused", Color(0xFF2563EB), Color(0xFF06B6D4), Color(0xFFF97316)),
    AppPalette("saffron", "Saffron Sunrise", "Warm and energetic", Color(0xFFEA580C), Color(0xFFEAB308), Color(0xFF0EA5E9)),
    AppPalette("grape", "Grape Night", "Bold and playful", Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFF14B8A6)),
    AppPalette("coral", "Coral Reef", "Lively and friendly", Color(0xFFE11D48), Color(0xFFFB923C), Color(0xFF6366F1)),
    AppPalette("forest", "Forest Trail", "Earthy and grounded", Color(0xFF15803D), Color(0xFF84CC16), Color(0xFFCA8A04)),
    AppPalette("graphite", "Graphite", "Minimal and premium", Color(0xFF334155), Color(0xFF64748B), Color(0xFF0EA5E9)),
    AppPalette("lime", "Cyber Lime", "Electric and modern", Color(0xFF4D7C0F), Color(0xFF06B6D4), Color(0xFFA855F7)),
)

fun palette(id: String) = Palettes.firstOrNull { it.id == id } ?: Palettes.first()

/** Brand gradient and flags exposed to the UI beyond MaterialTheme. */
@Immutable
data class Brand(val start: Color, val end: Color, val isDark: Boolean) {
    val gradient: Brush get() = Brush.linearGradient(listOf(start, end))
    val horizontal: Brush get() = Brush.horizontalGradient(listOf(start, end))
}

val LocalBrand = staticCompositionLocalOf { Brand(Palettes[0].primary, Palettes[0].secondary, false) }

private val Ink = Color(0xFF0B1220)
private val Night = Color(0xFF0C1110)

fun lightSchemeFor(p: AppPalette): ColorScheme = lightColorScheme(
    primary = p.primary,
    onPrimary = Color.White,
    primaryContainer = lerp(p.primary, Color.White, 0.84f),
    onPrimaryContainer = lerp(p.primary, Ink, 0.6f),
    secondary = p.secondary,
    onSecondary = Color.White,
    secondaryContainer = lerp(p.secondary, Color.White, 0.84f),
    onSecondaryContainer = lerp(p.secondary, Ink, 0.6f),
    tertiary = p.tertiary,
    onTertiary = Color.White,
    tertiaryContainer = lerp(p.tertiary, Color.White, 0.82f),
    onTertiaryContainer = lerp(p.tertiary, Ink, 0.6f),
    background = lerp(p.primary, Color.White, 0.965f),
    onBackground = Ink,
    surface = lerp(p.primary, Color.White, 0.985f),
    onSurface = Ink,
    surfaceVariant = lerp(p.primary, Color.White, 0.91f),
    onSurfaceVariant = Color(0xFF4B5563),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = lerp(p.primary, Color.White, 0.975f),
    surfaceContainer = lerp(p.primary, Color.White, 0.955f),
    surfaceContainerHigh = lerp(p.primary, Color.White, 0.93f),
    surfaceContainerHighest = lerp(p.primary, Color.White, 0.9f),
    outline = lerp(p.primary, Color(0xFF9CA3AF), 0.8f),
    outlineVariant = lerp(p.primary, Color(0xFFE5E7EB), 0.88f),
    error = Color(0xFFDC2626),
)

fun darkSchemeFor(p: AppPalette, amoled: Boolean): ColorScheme {
    val bg = if (amoled) Color.Black else lerp(p.primary, Night, 0.93f)
    val surf = if (amoled) Color.Black else lerp(p.primary, Night, 0.9f)
    val pr = lerp(p.primary, Color.White, 0.28f)
    return darkColorScheme(
        primary = pr,
        onPrimary = lerp(p.primary, Color.Black, 0.75f),
        primaryContainer = lerp(p.primary, Color.Black, 0.55f),
        onPrimaryContainer = lerp(p.primary, Color.White, 0.82f),
        secondary = lerp(p.secondary, Color.White, 0.28f),
        onSecondary = lerp(p.secondary, Color.Black, 0.75f),
        secondaryContainer = lerp(p.secondary, Color.Black, 0.58f),
        onSecondaryContainer = lerp(p.secondary, Color.White, 0.82f),
        tertiary = lerp(p.tertiary, Color.White, 0.28f),
        onTertiary = lerp(p.tertiary, Color.Black, 0.75f),
        tertiaryContainer = lerp(p.tertiary, Color.Black, 0.58f),
        onTertiaryContainer = lerp(p.tertiary, Color.White, 0.82f),
        background = bg,
        onBackground = Color(0xFFE8EDEB),
        surface = surf,
        onSurface = Color(0xFFE8EDEB),
        surfaceVariant = lerp(p.primary, Night, 0.8f),
        onSurfaceVariant = Color(0xFFA8B3B0),
        surfaceContainerLowest = if (amoled) Color.Black else lerp(p.primary, Night, 0.95f),
        surfaceContainerLow = lerp(p.primary, if (amoled) Color(0xFF080808) else Night, 0.9f),
        surfaceContainer = lerp(p.primary, if (amoled) Color(0xFF0E0E0E) else Color(0xFF131A19), 0.88f),
        surfaceContainerHigh = lerp(p.primary, if (amoled) Color(0xFF151515) else Color(0xFF1A2120), 0.86f),
        surfaceContainerHighest = lerp(p.primary, if (amoled) Color(0xFF1C1C1C) else Color(0xFF222A29), 0.84f),
        outline = lerp(p.primary, Color(0xFF6B7280), 0.8f),
        outlineVariant = lerp(p.primary, Color(0xFF2A3331), 0.85f),
        error = Color(0xFFF87171),
    )
}

@Composable
fun isAppDark(settings: Settings): Boolean = when (settings.mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun PumpKhojTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = isAppDark(settings)
    val p = palette(settings.paletteId)
    val ctx = LocalContext.current
    val dynamic = settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var scheme = when {
        dynamic && dark -> dynamicDarkColorScheme(ctx)
        dynamic -> dynamicLightColorScheme(ctx)
        dark -> darkSchemeFor(p, settings.amoled)
        else -> lightSchemeFor(p)
    }
    if (dynamic && dark && settings.amoled) {
        scheme = scheme.copy(background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black)
    }
    val brand = if (dynamic) Brand(scheme.primary, scheme.tertiary, dark)
    else Brand(if (dark) lerp(p.primary, Color.Black, 0.1f) else p.primary, if (dark) lerp(p.secondary, Color.Black, 0.2f) else p.secondary, dark)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val ctl = WindowCompat.getInsetsController(window, view)
            ctl.isAppearanceLightStatusBars = !dark
            ctl.isAppearanceLightNavigationBars = !dark
            window.decorView.setBackgroundColor(scheme.background.toArgb())
        }
    }
    CompositionLocalProvider(LocalBrand provides brand) {
        ProvideUiScale {
            val textScale = LocalSspScale.current
            val typography = androidx.compose.runtime.remember(textScale) { AppTypography.scaled(textScale) }
            MaterialTheme(colorScheme = scheme, typography = typography, content = content)
        }
    }
}
