package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = CoralBlush,
    onPrimary = Color.White,
    primaryContainer = CoralSoftContainer,
    onPrimaryContainer = CoralOnContainer,
    secondary = Buttercup,
    onSecondary = BerryInk,
    secondaryContainer = ButtercupContainer,
    onSecondaryContainer = ButtercupOnContainer,
    tertiary = MintSpark,
    onTertiary = Color.White,
    tertiaryContainer = MintContainer,
    onTertiaryContainer = MintOnContainer,
    background = WarmCream,
    onBackground = BerryInk,
    surface = SoftPeachSurface,
    onSurface = BerryInk,
    surfaceVariant = Color(0xFFFFEDE3),
    onSurfaceVariant = BerryMuted,
    surfaceContainerLowest = SurfaceCardLight,
    surfaceContainerLow = Color(0xFFFFFBF7),
    surfaceContainer = Color(0xFFFFF4EC),
    surfaceContainerHigh = Color(0xFFFFECE0),
    outline = OutlinePeach,
    outlineVariant = Color(0xFFF3E2DA),
    error = AngryColor,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = CoralDarkPrimary,
    onPrimary = CoralDarkOnPrimary,
    primaryContainer = CoralDarkContainer,
    onPrimaryContainer = CoralDarkOnContainer,
    secondary = ButtercupDark,
    onSecondary = Color(0xFF3E2A00),
    secondaryContainer = ButtercupDarkContainer,
    onSecondaryContainer = Color(0xFFFFEAB5),
    tertiary = MintDark,
    onTertiary = Color(0xFF003731),
    tertiaryContainer = MintDarkContainer,
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = TwilightBackground,
    onBackground = TwilightText,
    surface = TwilightSurface,
    onSurface = TwilightText,
    surfaceVariant = TwilightCard,
    onSurfaceVariant = TwilightMuted,
    surfaceContainerLowest = Color(0xFF150F1E),
    surfaceContainerLow = Color(0xFF21192C),
    surfaceContainer = TwilightSurface,
    surfaceContainerHigh = TwilightCard,
    outline = TwilightOutline,
    outlineVariant = Color(0xFF3A2F4A),
    error = Color(0xFFFF858F),
    onError = Color(0xFF49000A)
)

val PawsyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun PawsyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = PawsyShapes,
        content = content
    )
}
