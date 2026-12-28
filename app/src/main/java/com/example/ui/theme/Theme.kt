package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val WorkshopLightColorScheme = lightColorScheme(
    primary = InkPrimary,
    onPrimary = PureWhite,
    primaryContainer = SoftPillBg,
    onPrimaryContainer = InkPrimary,
    secondary = ElectricBlueBright,
    onSecondary = PureWhite,
    secondaryContainer = ElectricBlueContainer,
    onSecondaryContainer = ElectricBlueBright,
    tertiary = AmberGold,
    onTertiary = PureWhite,
    tertiaryContainer = AmberGoldContainer,
    onTertiaryContainer = AmberGold,
    error = CoralRed,
    onError = PureWhite,
    errorContainer = CoralContainer,
    onErrorContainer = CoralRed,
    background = MistCanvas,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = SoftPillBg,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = MistCanvas,
    surfaceContainer = PureWhite,
    surfaceContainerHigh = SoftPillBg,
    surfaceContainerHighest = SkyMistMid,
    outline = SubtleBorder,
    outlineVariant = StrongBorder
)

private val WorkshopShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AutoServisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WorkshopLightColorScheme,
        typography = AppTypography,
        shapes = WorkshopShapes,
        content = content
    )
}
