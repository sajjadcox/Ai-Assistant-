package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val ZaraDarkColorScheme = darkColorScheme(
    primary = ZaraCyanPrimary,
    onPrimary = ZaraOnCyan,
    primaryContainer = ZaraCyanContainer,
    onPrimaryContainer = ZaraOnCyanContainer,
    secondary = ZaraEmeraldSecondary,
    onSecondary = ZaraOnEmerald,
    secondaryContainer = ZaraEmeraldContainer,
    onSecondaryContainer = ZaraOnEmeraldContainer,
    tertiary = ZaraAmberTertiary,
    onTertiary = ZaraOnAmber,
    background = ZaraObsidianBg,
    onBackground = ZaraTextLight,
    surface = ZaraMidnightSurface,
    onSurface = ZaraTextLight,
    surfaceVariant = ZaraMidnightContainer,
    onSurfaceVariant = ZaraTextMutedLight,
    surfaceContainerLow = ZaraMidnightSurface,
    surfaceContainer = ZaraMidnightContainer,
    surfaceContainerHigh = ZaraMidnightContainerHigh,
    outline = ZaraOutlineDark,
    error = ZaraErrorDark
)

private val ZaraLightColorScheme = lightColorScheme(
    primary = ZaraTealPrimary,
    onPrimary = ZaraOnTeal,
    primaryContainer = ZaraTealContainer,
    onPrimaryContainer = ZaraOnTealContainer,
    secondary = ZaraJadeSecondary,
    onSecondary = ZaraOnJade,
    secondaryContainer = ZaraJadeContainer,
    onSecondaryContainer = ZaraOnJadeContainer,
    tertiary = ZaraGoldTertiary,
    onTertiary = ZaraOnGold,
    background = ZaraAlabasterBg,
    onBackground = ZaraTextDark,
    surface = ZaraCloudSurface,
    onSurface = ZaraTextDark,
    surfaceVariant = ZaraMistContainer,
    onSurfaceVariant = ZaraTextMutedDark,
    surfaceContainerLow = ZaraCloudSurface,
    surfaceContainer = ZaraMistContainer,
    surfaceContainerHigh = ZaraMistContainerHigh,
    outline = ZaraOutlineLight,
    error = ZaraErrorLight
)

val ZaraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

@Composable
fun ZaraTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> ZaraDarkColorScheme
        else -> ZaraLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZaraTypography,
        shapes = ZaraShapes,
        content = content
    )
}
