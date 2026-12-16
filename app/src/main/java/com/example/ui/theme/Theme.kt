package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

private val VexaDarkColorScheme = darkColorScheme(
    primary = VexaCyan,
    onPrimary = VexaOnCyan,
    primaryContainer = VexaCyanContainerDark,
    onPrimaryContainer = VexaCyan,
    secondary = VexaCobalt,
    onSecondary = VexaTextPrimaryDark,
    secondaryContainer = VexaCobaltContainerDark,
    onSecondaryContainer = VexaTextPrimaryDark,
    tertiary = VexaStatusGranted,
    background = VexaObsidianBg,
    onBackground = VexaTextPrimaryDark,
    surface = VexaSurfaceDark,
    onSurface = VexaTextPrimaryDark,
    surfaceVariant = VexaSurfaceElevatedDark,
    onSurfaceVariant = VexaTextSecondaryDark,
    surfaceContainerLowest = VexaObsidianBg,
    surfaceContainerLow = VexaSurfaceDark,
    surfaceContainer = VexaSurfaceElevatedDark,
    surfaceContainerHigh = VexaSurfaceHighestDark,
    outline = VexaOutlineDark,
    outlineVariant = VexaOutlineSubtleDark,
    error = VexaStatusDenied,
    onError = VexaTextPrimaryDark
)

private val VexaLightColorScheme = lightColorScheme(
    primary = VexaCyanLight,
    onPrimary = VexaOnCyanLight,
    primaryContainer = VexaCyanContainerLight,
    onPrimaryContainer = VexaTextPrimaryLight,
    secondary = VexaCobaltLight,
    onSecondary = VexaOnCyanLight,
    secondaryContainer = VexaCobaltContainerLight,
    onSecondaryContainer = VexaTextPrimaryLight,
    tertiary = VexaStatusGranted,
    background = VexaTitaniumBg,
    onBackground = VexaTextPrimaryLight,
    surface = VexaSurfaceLight,
    onSurface = VexaTextPrimaryLight,
    surfaceVariant = VexaSurfaceElevatedLight,
    onSurfaceVariant = VexaTextSecondaryLight,
    surfaceContainerLowest = VexaSurfaceLight,
    surfaceContainerLow = VexaTitaniumBg,
    surfaceContainer = VexaSurfaceElevatedLight,
    surfaceContainerHigh = VexaOutlineLight,
    outline = VexaOutlineLight,
    outlineVariant = VexaSurfaceElevatedLight,
    error = VexaStatusDenied,
    onError = VexaOnCyanLight
)

val VexaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VexaControlTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.AUTO -> isSystemInDarkTheme()
    }

    MaterialTheme(
        colorScheme = if (useDarkTheme) VexaDarkColorScheme else VexaLightColorScheme,
        typography = VexaTypography,
        shapes = VexaShapes,
        content = content
    )
}
