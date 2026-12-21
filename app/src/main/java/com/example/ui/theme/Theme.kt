package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = TwilightIndigo,
    onPrimary = OnTwilightIndigo,
    primaryContainer = LavenderMist,
    onPrimaryContainer = DeepIndigoInk,
    secondary = LanternAmber,
    onSecondary = OnLanternAmber,
    secondaryContainer = PeachBlossom,
    onSecondaryContainer = DeepAmberInk,
    tertiary = ForestMint,
    onTertiary = OnForestMint,
    tertiaryContainer = SoftMint,
    onTertiaryContainer = DeepMintInk,
    background = IvoryPaper,
    onBackground = StorybookInk,
    surface = IvoryPaper,
    onSurface = StorybookInk,
    surfaceVariant = SoftParchment,
    onSurfaceVariant = WarmSlate,
    surfaceContainerLow = SoftParchment,
    surfaceContainer = SoftParchment,
    surfaceContainerHigh = WarmSurfaceHigh,
    outline = StorybookOutline,
    error = BerryRose,
    onError = OnTwilightIndigo,
    errorContainer = BerryRoseContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = SoftIndigoGlow,
    onPrimary = DeepIndigoInk,
    primaryContainer = SoftIndigoContainer,
    onPrimaryContainer = LavenderMist,
    secondary = SoftGoldGlow,
    onSecondary = DeepAmberInk,
    secondaryContainer = SoftGoldContainer,
    onSecondaryContainer = PeachBlossom,
    tertiary = SoftMintGlow,
    onTertiary = DeepMintInk,
    tertiaryContainer = SoftMintContainer,
    onTertiaryContainer = SoftMint,
    background = StarlightNight,
    onBackground = MoonbeamText,
    surface = StarlightNight,
    onSurface = MoonbeamText,
    surfaceVariant = NightCard,
    onSurfaceVariant = MoonbeamMuted,
    surfaceContainerLow = NightCard,
    surfaceContainer = NightCard,
    surfaceContainerHigh = NightCardHigh,
    outline = MoonbeamMuted.copy(alpha = 0.35f),
    error = BerryRoseContainer,
    onError = DeepAmberInk,
    errorContainer = BerryRose,
)

val HistoriasShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun HistoriasTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = HistoriasTypography,
        shapes = HistoriasShapes,
        content = content,
    )
}
