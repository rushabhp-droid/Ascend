package com.ascend.workout

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import com.ascend.workout.ui.theme.AscendBlueDarkScheme
import com.ascend.workout.ui.theme.AscendBlueLightScheme
import com.ascend.workout.ui.theme.buildWallpaperFallbackColorScheme
import com.ascend.workout.ui.theme.channelSpread
import com.ascend.workout.ui.theme.dominantHueDegrees
import com.ascend.workout.ui.theme.isMonochromeColorScheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeColorSchemeTest {

    @Test
    fun fallbackPaletteIsBluishNotPurple() {
        val darkHue = AscendBlueDarkScheme.dominantHueDegrees()
        val lightHue = AscendBlueLightScheme.dominantHueDegrees()
        assertTrue("Dark primary hue should be in the blue range (195..230), was $darkHue", darkHue in 195f..230f)
        assertTrue("Light primary hue should be in the blue range (195..230), was $lightHue", lightHue in 195f..230f)
        assertTrue(AscendBlueDarkScheme.primary.blue > AscendBlueDarkScheme.primary.red)
        assertTrue(AscendBlueLightScheme.primary.blue > AscendBlueLightScheme.primary.red)
    }

    @Test
    fun detectsMonochromeSystemOverlayPreset() {
        val nothingMonochrome = darkColorScheme(
            primary = Color(0xFFC7C6C6),
            primaryContainer = Color(0xFF333333)
        )
        assertTrue(isMonochromeColorScheme(nothingMonochrome))
        assertFalse(isMonochromeColorScheme(AscendBlueDarkScheme))
    }

    @Test
    fun wallpaperFallbackTracksWallpaperHueChanges() {
        val steelBlueWallpaper = buildWallpaperFallbackColorScheme(
            primaryArgb = 0xFF5F6F89.toInt(),
            secondaryArgb = 0xFFCED1D6.toInt(),
            tertiaryArgb = 0xFF010102.toInt(),
            darkTheme = true
        )
        val emeraldWallpaper = buildWallpaperFallbackColorScheme(
            primaryArgb = 0xFF2E7D32.toInt(),
            secondaryArgb = 0xFFA5D6A7.toInt(),
            tertiaryArgb = 0xFF1B5E20.toInt(),
            darkTheme = true
        )
        val coralWallpaper = buildWallpaperFallbackColorScheme(
            primaryArgb = 0xFF181818.toInt(),
            secondaryArgb = 0xFFE65100.toInt(),
            tertiaryArgb = null,
            darkTheme = false
        )

        assertTrue(steelBlueWallpaper.dominantHueDegrees() in 200f..230f)
        assertTrue(emeraldWallpaper.dominantHueDegrees() in 110f..140f)
        // Picks chromatic secondary when primary wallpaper color is near-black
        assertTrue(coralWallpaper.dominantHueDegrees() in 10f..35f)
        assertTrue(emeraldWallpaper.primary.channelSpread() > 0.15f)
        assertFalse(isMonochromeColorScheme(emeraldWallpaper))
    }

    @Test
    fun pureGrayscaleWallpaperProducesNeutralFallback() {
        val grayscale = buildWallpaperFallbackColorScheme(
            primaryArgb = 0xFF424242.toInt(),
            secondaryArgb = 0xFFBDBDBD.toInt(),
            tertiaryArgb = 0xFF121212.toInt(),
            darkTheme = true
        )
        assertTrue(grayscale.primary.channelSpread() < 0.02f)
        assertTrue(grayscale.background.channelSpread() < 0.02f)
    }
}
