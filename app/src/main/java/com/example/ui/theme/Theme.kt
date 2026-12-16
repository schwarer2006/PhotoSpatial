package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.core.domain.model.AppThemeMode

private val PhotoSpatialDarkScheme = darkColorScheme(
    primary = SpatialGreen,
    onPrimary = PureWhite,
    primaryContainer = DeepForest,
    onPrimaryContainer = LimeAccent,
    secondary = CaptureGreen,
    onSecondary = Carbon,
    secondaryContainer = CarbonElevated,
    onSecondaryContainer = PureWhite,
    tertiary = LimeAccent,
    onTertiary = Carbon,
    background = Carbon,
    onBackground = PureWhite,
    surface = CarbonCard,
    onSurface = PureWhite,
    surfaceVariant = CarbonElevated,
    onSurfaceVariant = MutedTextDark,
    outline = CarbonBorder,
    error = StatusError,
    onError = PureWhite,
)

private val PhotoSpatialLightScheme = lightColorScheme(
    primary = SpatialGreen,
    onPrimary = PureWhite,
    primaryContainer = DeepForest,
    onPrimaryContainer = PureWhite,
    secondary = CaptureGreen,
    onSecondary = Carbon,
    secondaryContainer = LightSurface,
    onSecondaryContainer = Carbon,
    tertiary = DeepForest,
    onTertiary = PureWhite,
    background = SoftWhite,
    onBackground = Carbon,
    surface = PureWhite,
    onSurface = Carbon,
    surfaceVariant = LightSurface,
    onSurfaceVariant = MutedTextLight,
    outline = LightBorder,
    error = StatusError,
    onError = PureWhite,
)

private val PhotoSpatialShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun PhotoSpatialTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) PhotoSpatialDarkScheme else PhotoSpatialLightScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PhotoSpatialTypography,
        shapes = PhotoSpatialShapes,
        content = content,
    )
}
