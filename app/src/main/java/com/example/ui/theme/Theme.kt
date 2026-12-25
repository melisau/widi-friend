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
    primary = CoralDeep,
    onPrimary = Color.White,
    primaryContainer = CoralSoftContainer,
    onPrimaryContainer = CoralOnContainer,
    secondary = Buttercup,
    onSecondary = BerryInk,
    secondaryContainer = ButtercupContainer,
    onSecondaryContainer = ButtercupOnContainer,
    tertiary = MintDeep,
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
    surfaceContainerHighest = Color(0xFFF7E1D5),
    inverseSurface = BerryInk,
    inverseOnSurface = WarmCream,
    outline = OutlinePlum,
    outlineVariant = Color(0xFFF3E2DA),
    error = ErrorDeep,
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
    // Cards are lighter than the page: in the dark, near means bright
    surfaceContainerLowest = TwilightSurface,
    surfaceContainerLow = Color(0xFF2C2239),
    surfaceContainer = Color(0xFF2C2239),
    surfaceContainerHigh = TwilightCard,
    surfaceContainerHighest = Color(0xFF3E3250),
    inverseSurface = TwilightText,
    inverseOnSurface = BerryInk,
    outline = TwilightOutline,
    outlineVariant = Color(0xFF3A2F4A),
    error = Color(0xFFFF858F),
    onError = Color(0xFF49000A)
)

/** Chips and fields 16, cards 24, sheets 32; buttons are pills. */
val PawsyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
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
