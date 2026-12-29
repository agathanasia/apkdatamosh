package dev.glitchlab.theme

import android.os.Build
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import dev.glitchlab.data.AppSettings

val PaletteSeeds = linkedMapOf(
    "acid" to 0xFFC6FF00.toInt(),
    "ultraviolet" to 0xFF7C4DFF.toInt(),
    "terracotta" to 0xFFE2725B.toInt(),
    "cobalt" to 0xFF2962FF.toInt(),
    "mono" to 0xFF9E9E9E.toInt()
)

val PaletteTitles = mapOf(
    "dynamic" to "Dynamic",
    "acid" to "Acid Lime",
    "ultraviolet" to "Ultraviolet",
    "terracotta" to "Terracotta",
    "cobalt" to "Cobalt",
    "mono" to "Monochrome",
    "custom" to "Свой seed"
)

/**
 * Генерация Material-схемы из seed-цвета без внешних зависимостей:
 * HSL-тональные палитры (primary/secondary/tertiary/neutral) с фиксированными
 * тонами светлоты под light/dark — контраст пар on* гарантирован светлотой.
 */
fun seedScheme(seed: Int, dark: Boolean, chromaScale: Float = 1f): ColorScheme {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed, hsl)
    val hue = hsl[0]
    val sat = (hsl[1] * chromaScale).coerceIn(0f, 1f)
    fun tone(t: Float, s: Float = sat, h: Float = hue): Color =
        Color(ColorUtils.HSLToColor(floatArrayOf(h, s.coerceIn(0f, 1f), t / 100f)))
    val hue3 = (hue + 60f) % 360f

    return if (dark) darkColorScheme(
        primary = tone(80f), onPrimary = tone(18f),
        primaryContainer = tone(30f), onPrimaryContainer = tone(90f),
        secondary = tone(80f, sat * 0.45f), onSecondary = tone(18f),
        secondaryContainer = tone(26f, sat * 0.4f), onSecondaryContainer = tone(88f),
        tertiary = tone(82f, sat * 0.7f, hue3), onTertiary = tone(16f),
        tertiaryContainer = tone(28f, sat * 0.6f, hue3), onTertiaryContainer = tone(90f),
        background = tone(7f, sat * 0.08f), onBackground = tone(90f, sat * 0.06f),
        surface = tone(7f, sat * 0.08f), onSurface = tone(90f, sat * 0.06f),
        surfaceVariant = tone(26f, sat * 0.14f), onSurfaceVariant = tone(80f, sat * 0.1f),
        surfaceContainerLowest = tone(4f, sat * 0.08f),
        surfaceContainerLow = tone(10f, sat * 0.08f),
        surfaceContainer = tone(12f, sat * 0.09f),
        surfaceContainerHigh = tone(17f, sat * 0.09f),
        surfaceContainerHighest = tone(22f, sat * 0.1f),
        outline = tone(60f, sat * 0.12f), outlineVariant = tone(30f, sat * 0.12f),
        inverseSurface = tone(90f, sat * 0.06f), inverseOnSurface = tone(20f, sat * 0.06f),
        inversePrimary = tone(40f), surfaceTint = tone(80f),
        error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
        scrim = Color.Black
    ) else lightColorScheme(
        primary = tone(38f), onPrimary = tone(100f),
        primaryContainer = tone(88f), onPrimaryContainer = tone(12f),
        secondary = tone(40f, sat * 0.45f), onSecondary = tone(100f),
        secondaryContainer = tone(90f, sat * 0.4f), onSecondaryContainer = tone(14f),
        tertiary = tone(40f, sat * 0.7f, hue3), onTertiary = tone(100f),
        tertiaryContainer = tone(90f, sat * 0.6f, hue3), onTertiaryContainer = tone(14f),
        background = tone(98f, sat * 0.1f), onBackground = tone(10f, sat * 0.06f),
        surface = tone(98f, sat * 0.1f), onSurface = tone(10f, sat * 0.06f),
        surfaceVariant = tone(90f, sat * 0.16f), onSurfaceVariant = tone(32f, sat * 0.1f),
        surfaceContainerLowest = tone(100f, sat * 0.05f),
        surfaceContainerLow = tone(96f, sat * 0.1f),
        surfaceContainer = tone(94f, sat * 0.1f),
        surfaceContainerHigh = tone(92f, sat * 0.11f),
        surfaceContainerHighest = tone(90f, sat * 0.12f),
        outline = tone(52f, sat * 0.12f), outlineVariant = tone(80f, sat * 0.14f),
        inverseSurface = tone(20f, sat * 0.06f), inverseOnSurface = tone(95f, sat * 0.05f),
        inversePrimary = tone(80f), surfaceTint = tone(38f),
        error = Color(0xFFBA1A1A), onError = Color.White,
        errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
        scrim = Color.Black
    )
}

data class Expressive(val corner: Float = 0.65f, val motion: Float = 1f, val compact: Boolean = false)
val LocalExpressive = staticCompositionLocalOf { Expressive() }

/** Пружинная физика интерфейса; intensity=0 -> snap (reduced motion). */
class MotionSpec(val intensity: Float) {
    val reduced: Boolean get() = intensity < 0.05f
    fun <T> springy(): FiniteAnimationSpec<T> =
        if (reduced) snap()
        else spring(dampingRatio = 1f - 0.45f * intensity, stiffness = 1400f - 1100f * intensity)
}
val LocalMotion = staticCompositionLocalOf { MotionSpec(1f) }

fun expressiveShapes(scale: Float): Shapes {
    val base = 6f + 22f * scale
    return Shapes(
        extraSmall = RoundedCornerShape((base * 0.35f).dp),
        small = RoundedCornerShape((base * 0.6f).dp),
        medium = RoundedCornerShape(base.dp),
        large = RoundedCornerShape((base * 1.5f).dp),
        extraLarge = RoundedCornerShape((base * 2f).dp)
    )
}

/** Асимметричная «экспрессивная» форма для акцентных контейнеров. */
fun expressiveAccent(corner: Float) = RoundedCornerShape(
    topStart = (10 + 26 * corner).dp,
    topEnd = (4 + 10 * corner).dp,
    bottomEnd = (10 + 26 * corner).dp,
    bottomStart = (4 + 10 * corner).dp
)

@Composable
fun GlitchLabTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val scheme = when {
        settings.palette == "dynamic" && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        settings.palette == "custom" -> seedScheme(settings.customSeed, dark)
        settings.palette == "mono" -> seedScheme(PaletteSeeds.getValue("mono"), dark, chromaScale = 0f)
        else -> seedScheme(PaletteSeeds[settings.palette] ?: PaletteSeeds.getValue("acid"), dark)
    }
    val shapes = remember(settings.corner) { expressiveShapes(settings.corner) }
    CompositionLocalProvider(
        LocalExpressive provides Expressive(settings.corner, settings.motion, settings.compact),
        LocalMotion provides MotionSpec(settings.motion)
    ) {
        MaterialTheme(colorScheme = scheme, typography = GlitchTypography, shapes = shapes, content = content)
    }
}
