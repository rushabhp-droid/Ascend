package com.ascend.workout.ui.theme

import android.app.WallpaperManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ascend.workout.domain.model.AppThemeMode

object AscendColors {
    val Background = Color(0xFF131318)
    val Surface = Color(0xFF1D1C23)
    val SurfaceElevated = Color(0xFF282730)
    val SurfaceHighest = Color(0xFF33323C)
    val SurfaceBorder = Color(0xFF3D3B47)

    val ExpressivePrimary = Color(0xFFC1C1FF)
    val OnExpressivePrimary = Color(0xFF222460)
    val ExpressiveContainer = Color(0xFF393B78)
    val OnExpressiveContainer = Color(0xFFE1DFFF)

    val ExpressiveSecondary = Color(0xFFC6C4DD)
    val SecondaryContainer = Color(0xFF47475C)
    val ExpressiveTertiary = Color(0xFF81C784)

    val TextPrimary = Color(0xFFE4E1E8)
    val TextSecondary = Color(0xFFC8C5D0)

    val Success = Color(0xFF81C784)
    val Warning = Color(0xFFFFB74D)
    val Danger = Color(0xFFFFB4AB)
}

private val AscendDarkScheme = darkColorScheme(
    primary = AscendColors.ExpressivePrimary,
    onPrimary = AscendColors.OnExpressivePrimary,
    primaryContainer = AscendColors.ExpressiveContainer,
    onPrimaryContainer = AscendColors.OnExpressiveContainer,
    secondary = AscendColors.ExpressiveSecondary,
    onSecondary = Color(0xFF2F2F42),
    secondaryContainer = AscendColors.SecondaryContainer,
    onSecondaryContainer = Color(0xFFE4E1E8),
    tertiary = AscendColors.ExpressiveTertiary,
    onTertiary = Color(0xFF003911),
    tertiaryContainer = Color(0xFF1E4620),
    onTertiaryContainer = Color(0xFFC8E6C9),
    background = AscendColors.Background,
    onBackground = AscendColors.TextPrimary,
    surface = AscendColors.Surface,
    onSurface = AscendColors.TextPrimary,
    surfaceVariant = AscendColors.SurfaceElevated,
    onSurfaceVariant = AscendColors.TextSecondary,
    surfaceContainerLowest = Color(0xFF0E0E13),
    surfaceContainerLow = Color(0xFF1B1B20),
    surfaceContainer = AscendColors.Surface,
    surfaceContainerHigh = AscendColors.SurfaceElevated,
    surfaceContainerHighest = AscendColors.SurfaceHighest,
    outline = Color(0xFF918F9A),
    outlineVariant = AscendColors.SurfaceBorder,
    error = AscendColors.Danger,
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val AscendLightScheme = lightColorScheme(
    primary = Color(0xFF4A4D8D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE1DFFF),
    onPrimaryContainer = Color(0xFF151854),
    secondary = Color(0xFF5D5C72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E0F9),
    onSecondaryContainer = Color(0xFF1A1A2C),
    tertiary = Color(0xFF2E6B38),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFB3F1B9),
    onTertiaryContainer = Color(0xFF002107),
    background = Color(0xFFFBF8FF),
    onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFFBF8FF),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE4E1EC),
    onSurfaceVariant = Color(0xFF47464F),
    surfaceContainerLow = Color(0xFFF5F2FA),
    surfaceContainer = Color(0xFFEFEDF5),
    surfaceContainerHigh = Color(0xFFE9E7EF),
    surfaceContainerHighest = Color(0xFFE3E1E9),
    outline = Color(0xFF787680),
    outlineVariant = Color(0xFFC8C5D0),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val AscendTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.25.sp
    )
)

private val MainHandler by lazy(LazyThreadSafetyMode.NONE) {
    Handler(Looper.getMainLooper())
}

@Composable
fun isAscendDarkTheme(themeMode: AppThemeMode): Boolean = when (themeMode) {
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    AppThemeMode.DARK -> true
    AppThemeMode.LIGHT -> false
}

@Composable
fun AscendTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    amoledBackground: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = isAscendDarkTheme(themeMode)
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var paletteRevision by remember { mutableIntStateOf(0) }

    if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        DisposableEffect(context, lifecycleOwner) {
            val wallpaperManager = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
            var lastWallpaperColors = runCatching {
                wallpaperManager?.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            }.getOrNull()

            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) {
                    val currentColors = runCatching {
                        wallpaperManager?.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                    }.getOrNull()
                    if (currentColors != lastWallpaperColors) {
                        lastWallpaperColors = currentColors
                        paletteRevision++
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)

            val colorListener = WallpaperManager.OnColorsChangedListener { colors, _ ->
                lastWallpaperColors = colors
                paletteRevision++
            }
            runCatching { wallpaperManager?.addOnColorsChangedListener(colorListener, MainHandler) }

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                runCatching { wallpaperManager?.removeOnColorsChangedListener(colorListener) }
            }
        }
    }

    val colorScheme = remember(darkTheme, dynamicColor, amoledBackground, configuration, paletteRevision) {
        val baseScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (darkTheme) AscendDarkScheme else AscendLightScheme
        }
        if (darkTheme && amoledBackground) {
            baseScheme.copy(
                background = Color(0xFF000000),
                surface = Color(0xFF000000),
                surfaceContainerLowest = Color(0xFF000000),
                surfaceContainerLow = Color(0xFF050507),
                surfaceContainer = Color(0xFF0A0A0C),
                surfaceContainerHigh = Color(0xFF141418),
                surfaceContainerHighest = Color(0xFF1D1D24),
                surfaceVariant = Color(0xFF141418),
                outlineVariant = Color(0xFF272732)
            )
        } else {
            baseScheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AscendTypography,
        content = content
    )
}
