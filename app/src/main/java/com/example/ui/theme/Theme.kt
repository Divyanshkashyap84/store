package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = DarkMarketGreen,
    onPrimary = DarkOnMarketGreen,
    primaryContainer = DarkMarketGreenContainer,
    onPrimaryContainer = DarkOnMarketGreenContainer,
    secondary = DarkTerracotta,
    onSecondary = DarkOnTerracotta,
    secondaryContainer = DarkTerracottaContainer,
    onSecondaryContainer = DarkOnTerracottaContainer,
    tertiary = DarkSaffron,
    onTertiary = DarkOnSaffron,
    tertiaryContainer = DarkSaffronContainer,
    onTertiaryContainer = DarkOnSaffronContainer,
    background = DarkForestBackground,
    onBackground = DarkInk,
    surface = DarkForestSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkForestSurfaceVariant,
    onSurfaceVariant = DarkMutedInk,
    surfaceContainerLow = DarkForestSurface,
    surfaceContainer = DarkForestSurfaceVariant,
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = MarketGreen,
    onPrimary = OnMarketGreen,
    primaryContainer = MarketGreenContainer,
    onPrimaryContainer = OnMarketGreenContainer,
    secondary = HarvestTerracotta,
    onSecondary = OnHarvestTerracotta,
    secondaryContainer = HarvestTerracottaContainer,
    onSecondaryContainer = OnHarvestTerracottaContainer,
    tertiary = SaffronGold,
    onTertiary = OnSaffronGold,
    tertiaryContainer = SaffronGoldContainer,
    onTertiaryContainer = OnSaffronGoldContainer,
    background = WarmLinen,
    onBackground = DeepInk,
    surface = CardWhite,
    onSurface = DeepInk,
    surfaceVariant = SoftSageSurface,
    onSurfaceVariant = MutedOlive,
    surfaceContainerLow = WarmLinen,
    surfaceContainer = WarmSurfaceContainer,
    outline = WarmOutline
)

val BajrangShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BajrangAdminTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = BajrangShapes,
        content = content
    )
}
