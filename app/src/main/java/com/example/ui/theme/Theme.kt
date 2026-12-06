package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BlackPurpleColorScheme =
  darkColorScheme(
    primary = ElectricViolet,
    onPrimary = VoidBlack,
    primaryContainer = DeepAmethyst,
    onPrimaryContainer = SoftLavender,
    secondary = RoyalPurple,
    onSecondary = FrostWhite,
    secondaryContainer = PlumSurfaceHigh,
    onSecondaryContainer = SoftLavender,
    tertiary = NeonMagenta,
    onTertiary = VoidBlack,
    tertiaryContainer = PlumSurfaceElevated,
    onTertiaryContainer = SoftLavender,
    background = VoidBlack,
    onBackground = FrostWhite,
    surface = ObsidianBg,
    onSurface = FrostWhite,
    surfaceVariant = PlumSurface,
    onSurfaceVariant = MutedLavender,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = ObsidianBg,
    surfaceContainer = PlumSurface,
    surfaceContainerHigh = PlumSurfaceElevated,
    surfaceContainerHighest = PlumSurfaceHigh,
    outline = PlumBorder,
    outlineVariant = PlumSurfaceHigh,
    error = NeonRose,
    onError = VoidBlack,
  )

val AppShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun MyEnemyListTheme(
  accentColorHex: Long = 0xFFB366FF,
  content: @Composable () -> Unit,
) {
  val customPrimary = androidx.compose.ui.graphics.Color(accentColorHex)
  val scheme = BlackPurpleColorScheme.copy(primary = customPrimary)
  MaterialTheme(
    colorScheme = scheme,
    typography = AppTypography,
    shapes = AppShapes,
    content = content,
  )
}
