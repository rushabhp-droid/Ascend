package com.ascend.workout.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.roundToInt

internal val AscendBlueDarkScheme = darkColorScheme(
    primary = AscendColors.ExpressivePrimary,
    onPrimary = AscendColors.OnExpressivePrimary,
    primaryContainer = AscendColors.ExpressiveContainer,
    onPrimaryContainer = AscendColors.OnExpressiveContainer,
    secondary = AscendColors.ExpressiveSecondary,
    onSecondary = Color(0xFF223244),
    secondaryContainer = AscendColors.SecondaryContainer,
    onSecondaryContainer = Color(0xFFDCE8F6),
    tertiary = AscendColors.ExpressiveTertiary,
    onTertiary = Color(0xFF003919),
    tertiaryContainer = Color(0xFF154E2B),
    onTertiaryContainer = Color(0xFFBDF4CE),
    background = AscendColors.Background,
    onBackground = AscendColors.TextPrimary,
    surface = AscendColors.Surface,
    onSurface = AscendColors.TextPrimary,
    surfaceVariant = AscendColors.SurfaceElevated,
    onSurfaceVariant = AscendColors.TextSecondary,
    surfaceContainerLowest = Color(0xFF0A0D12),
    surfaceContainerLow = Color(0xFF151A22),
    surfaceContainer = AscendColors.Surface,
    surfaceContainerHigh = AscendColors.SurfaceElevated,
    surfaceContainerHighest = AscendColors.SurfaceHighest,
    outline = Color(0xFF8B95A5),
    outlineVariant = AscendColors.SurfaceBorder,
    error = AscendColors.Danger,
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

internal val AscendBlueLightScheme = lightColorScheme(
    primary = Color(0xFF155FA0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E9FF),
    onPrimaryContainer = Color(0xFF001D36),
    secondary = Color(0xFF4F6074),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3E4FA),
    onSecondaryContainer = Color(0xFF0C1D2E),
    tertiary = Color(0xFF246A41),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFAEF2C4),
    onTertiaryContainer = Color(0xFF00210E),
    background = Color(0xFFF8FAFF),
    onBackground = Color(0xFF171C24),
    surface = Color(0xFFF8FAFF),
    onSurface = Color(0xFF171C24),
    surfaceVariant = Color(0xFFDFE5F0),
    onSurfaceVariant = Color(0xFF434B57),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F5FC),
    surfaceContainer = Color(0xFFEBF0F8),
    surfaceContainerHigh = Color(0xFFE4EBF4),
    surfaceContainerHighest = Color(0xFFDDE4EE),
    outline = Color(0xFF717A87),
    outlineVariant = Color(0xFFC1C9D6),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

internal fun Color.channelSpread(): Float =
    maxOf(red, green, blue) - minOf(red, green, blue)

/**
 * Returns true when an OS-provided dynamic [ColorScheme] is effectively monochrome/achromatic
 * (for example when OEM theme overlays lock `system_accent1` to a neutral `#333333` preset).
 */
internal fun isMonochromeColorScheme(scheme: ColorScheme): Boolean =
    scheme.primary.channelSpread() < 0.06f && scheme.primaryContainer.channelSpread() < 0.06f

/**
 * Derives a Material 3 tonal [ColorScheme] directly from extracted wallpaper ARGB colors so
 * Material You reacts to wallpaper changes even on OEM ROMs (such as Nothing OS monochrome preset)
 * that override `android.R.color.system_*` tokens with neutral greyscale.
 */
internal fun buildWallpaperFallbackColorScheme(
    primaryArgb: Int,
    secondaryArgb: Int? = null,
    tertiaryArgb: Int? = null,
    darkTheme: Boolean
): ColorScheme {
    val candidates = listOfNotNull(primaryArgb, secondaryArgb, tertiaryArgb)
        .map { argb -> argb to rgbToHsl(argb) }
    val seedEntry = candidates.firstOrNull { (_, hsl) -> hsl[1] >= 0.08f } ?: candidates.first()
    val seedHue = seedEntry.second[0]
    val seedChromatic = seedEntry.second[1] >= 0.05f
    val seedSat = if (seedChromatic) seedEntry.second[1] else 0f

    val secondaryHsl = secondaryArgb?.let(::rgbToHsl)?.takeIf { it[1] >= 0.08f }
    val secondaryHue = secondaryHsl?.get(0) ?: ((seedHue + 18f) % 360f)

    val tertiaryHsl = tertiaryArgb?.let(::rgbToHsl)?.takeIf { it[1] >= 0.08f }
    val tertiaryHue = tertiaryHsl?.get(0) ?: ((seedHue + 52f) % 360f)

    val surfaceSat = if (seedChromatic) (seedSat * 0.16f).coerceIn(0.04f, 0.10f) else 0f
    val containerAccentSat = if (seedChromatic) (seedSat * 0.72f).coerceIn(0.28f, 0.68f) else 0f
    val primarySat = if (seedChromatic) seedSat.coerceIn(0.42f, 0.80f) else 0f
    val secondarySat = if (seedChromatic) (seedSat * 0.45f).coerceIn(0.18f, 0.42f) else 0f
    val tertiarySat = if (seedChromatic || tertiaryHsl != null) {
        (tertiaryHsl?.get(1) ?: seedSat).coerceIn(0.35f, 0.65f)
    } else {
        0f
    }

    return if (darkTheme) {
        darkColorScheme(
            primary = hslColor(seedHue, primarySat, 0.80f),
            onPrimary = hslColor(seedHue, containerAccentSat, 0.16f),
            primaryContainer = hslColor(seedHue, containerAccentSat, 0.28f),
            onPrimaryContainer = hslColor(seedHue, primarySat * 0.75f, 0.90f),
            secondary = hslColor(secondaryHue, secondarySat, 0.78f),
            onSecondary = hslColor(secondaryHue, secondarySat, 0.18f),
            secondaryContainer = hslColor(secondaryHue, secondarySat, 0.27f),
            onSecondaryContainer = hslColor(secondaryHue, secondarySat * 0.8f, 0.88f),
            tertiary = hslColor(tertiaryHue, tertiarySat, 0.78f),
            onTertiary = hslColor(tertiaryHue, tertiarySat, 0.16f),
            tertiaryContainer = hslColor(tertiaryHue, tertiarySat * 0.85f, 0.27f),
            onTertiaryContainer = hslColor(tertiaryHue, tertiarySat * 0.75f, 0.90f),
            background = hslColor(seedHue, surfaceSat, 0.075f),
            onBackground = hslColor(seedHue, surfaceSat * 0.5f, 0.90f),
            surface = hslColor(seedHue, surfaceSat, 0.11f),
            onSurface = hslColor(seedHue, surfaceSat * 0.5f, 0.90f),
            surfaceVariant = hslColor(seedHue, surfaceSat * 1.1f, 0.17f),
            onSurfaceVariant = hslColor(seedHue, surfaceSat * 0.7f, 0.77f),
            surfaceContainerLowest = hslColor(seedHue, surfaceSat, 0.055f),
            surfaceContainerLow = hslColor(seedHue, surfaceSat, 0.095f),
            surfaceContainer = hslColor(seedHue, surfaceSat, 0.125f),
            surfaceContainerHigh = hslColor(seedHue, surfaceSat * 1.1f, 0.165f),
            surfaceContainerHighest = hslColor(seedHue, surfaceSat * 1.15f, 0.21f),
            outline = hslColor(seedHue, surfaceSat * 0.8f, 0.57f),
            outlineVariant = hslColor(seedHue, surfaceSat * 1.1f, 0.26f),
            error = AscendColors.Danger,
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6)
        )
    } else {
        lightColorScheme(
            primary = hslColor(seedHue, primarySat, 0.36f),
            onPrimary = Color.White,
            primaryContainer = hslColor(seedHue, primarySat * 0.85f, 0.88f),
            onPrimaryContainer = hslColor(seedHue, containerAccentSat, 0.14f),
            secondary = hslColor(secondaryHue, secondarySat, 0.38f),
            onSecondary = Color.White,
            secondaryContainer = hslColor(secondaryHue, secondarySat * 0.9f, 0.88f),
            onSecondaryContainer = hslColor(secondaryHue, secondarySat, 0.15f),
            tertiary = hslColor(tertiaryHue, tertiarySat, 0.36f),
            onTertiary = Color.White,
            tertiaryContainer = hslColor(tertiaryHue, tertiarySat * 0.85f, 0.88f),
            onTertiaryContainer = hslColor(tertiaryHue, tertiarySat, 0.14f),
            background = hslColor(seedHue, surfaceSat, 0.985f),
            onBackground = hslColor(seedHue, surfaceSat, 0.11f),
            surface = hslColor(seedHue, surfaceSat, 0.985f),
            onSurface = hslColor(seedHue, surfaceSat, 0.11f),
            surfaceVariant = hslColor(seedHue, surfaceSat * 1.1f, 0.89f),
            onSurfaceVariant = hslColor(seedHue, surfaceSat * 0.8f, 0.30f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = hslColor(seedHue, surfaceSat, 0.96f),
            surfaceContainer = hslColor(seedHue, surfaceSat, 0.94f),
            surfaceContainerHigh = hslColor(seedHue, surfaceSat * 1.05f, 0.915f),
            surfaceContainerHighest = hslColor(seedHue, surfaceSat * 1.1f, 0.89f),
            outline = hslColor(seedHue, surfaceSat * 0.8f, 0.48f),
            outlineVariant = hslColor(seedHue, surfaceSat * 0.9f, 0.79f),
            error = Color(0xFFBA1A1A),
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002)
        )
    }
}

private fun hslColor(hue: Float, saturation: Float, lightness: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = ((r1 + m).coerceIn(0f, 1f) * 255f).roundToInt(),
        green = ((g1 + m).coerceIn(0f, 1f) * 255f).roundToInt(),
        blue = ((b1 + m).coerceIn(0f, 1f) * 255f).roundToInt(),
        alpha = 255
    )
}

internal fun rgbToHsl(argb: Int): FloatArray {
    val color = Color(argb)
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val d = max - min
    val l = (max + min) / 2f
    val h: Float
    val s: Float
    if (d == 0f) {
        h = 0f
        s = 0f
    } else {
        s = d / (1f - abs(2f * l - 1f))
        h = when (max) {
            r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
            g -> ((b - r) / d + 2f) * 60f
            else -> ((r - g) / d + 4f) * 60f
        }
    }
    return floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

internal fun ColorScheme.dominantHueDegrees(): Float = rgbToHsl(primary.toArgb())[0]
