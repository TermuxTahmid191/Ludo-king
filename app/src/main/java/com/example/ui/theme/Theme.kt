package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VaultDarkColorScheme = darkColorScheme(
    primary = VaultAmber,
    onPrimary = VaultAmberDark,
    primaryContainer = VaultAmberContainer,
    onPrimaryContainer = VaultAmberLight,
    secondary = TelegramSky,
    onSecondary = ObsidianBg,
    secondaryContainer = TelegramSkyContainer,
    onSecondaryContainer = TelegramSky,
    tertiary = TealModule,
    onTertiary = ObsidianBg,
    tertiaryContainer = TealModuleContainer,
    onTertiaryContainer = TealModule,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SlateOutline,
    outlineVariant = SlateOutline.copy(alpha = 0.5f),
    error = CrimsonError,
    onError = ObsidianBg,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonError,
)

private val VaultShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun KeyGateTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = VaultDarkColorScheme,
        typography = AppTypography,
        shapes = VaultShapes,
        content = content,
    )
}
