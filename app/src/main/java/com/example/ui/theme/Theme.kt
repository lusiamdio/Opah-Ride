package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val OpahrideLightColorScheme = lightColorScheme(
    primary = OpahOrange,
    onPrimary = PureWhite,
    primaryContainer = OpahOrangeTint,
    onPrimaryContainer = InkBlack,
    secondary = InkBlack,
    onSecondary = PureWhite,
    secondaryContainer = SurfacePill,
    onSecondaryContainer = InkBlack,
    tertiary = StatusEmerald,
    onTertiary = PureWhite,
    tertiaryContainer = StatusEmeraldTint,
    onTertiaryContainer = StatusEmerald,
    background = PureWhite,
    onBackground = InkBlack,
    surface = PureWhite,
    onSurface = InkBlack,
    surfaceVariant = SurfacePill,
    onSurfaceVariant = MutedGray,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = PureWhite,
    surfaceContainer = SoftWhite,
    surfaceContainerHigh = SurfacePill,
    surfaceContainerHighest = SurfacePill,
    outline = SubtleDivider,
    outlineVariant = SubtleDivider,
    error = StatusRed,
    onError = PureWhite,
    errorContainer = StatusRedTint,
    onErrorContainer = StatusRed
)

val OpahrideShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OpahrideTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = OpahrideLightColorScheme,
        typography = OpahrideTypography,
        shapes = OpahrideShapes,
        content = content
    )
}
