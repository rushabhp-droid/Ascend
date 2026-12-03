package com.ascend.workout.ui.theme

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
    val Background = Color(0xFF0F131A)
    val Surface = Color(0xFF191F29)
    val SurfaceElevated = Color(0xFF232B38)
    val SurfaceHighest = Color(0xFF2E3747)
    val SurfaceBorder = Color(0xFF394354)

    val ExpressivePrimary = Color(0xFF8EC5FF)
    val OnExpressivePrimary = Color(0xFF003258)
    val ExpressiveContainer = Color(0xFF0F4A78)
    val OnExpressiveContainer = Color(0xFFD6E9FF)

    val ExpressiveSecondary = Color(0xFFB7C9DF)
    val SecondaryContainer = Color(0xFF38495D)
    val ExpressiveTertiary = Color(0xFF7FD49B)

    val TextPrimary = Color(0xFFE2E7F0)
    val TextSecondary = Color(0xFFBFC8D6)

    val Danger = Color(0xFFFFB4AB)
}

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
                if (event == Lifecycle.Event.ON_START || event == Lifecycle.Event.ON_RESUME) {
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
        resolveAscendColorScheme(
            context = context,
            darkTheme = darkTheme,
            dynamicColor = dynamicColor,
            amoledBackground = amoledBackground
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AscendTypography,
        content = content
    )
}

internal fun resolveAscendColorScheme(
    context: Context,
    darkTheme: Boolean,
    dynamicColor: Boolean,
    amoledBackground: Boolean
): ColorScheme {
    val baseScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val osScheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        val wallpaperColors = if (isMonochromeColorScheme(osScheme)) {
            runCatching {
                WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            }.getOrNull()
        } else {
            null
        }
        if (wallpaperColors != null) {
            buildWallpaperFallbackColorScheme(
                primaryArgb = wallpaperColors.primaryColor.toArgb(),
                secondaryArgb = wallpaperColors.secondaryColor?.toArgb(),
                tertiaryArgb = wallpaperColors.tertiaryColor?.toArgb(),
                darkTheme = darkTheme
            )
        } else {
            osScheme
        }
    } else {
        if (darkTheme) AscendBlueDarkScheme else AscendBlueLightScheme
    }
    return if (darkTheme && amoledBackground) {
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
