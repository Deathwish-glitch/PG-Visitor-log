package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = PureWhiteSurface,
    primaryContainer = SageContainer,
    onPrimaryContainer = OnSageContainer,
    secondary = OchreGold,
    onSecondary = PureWhiteSurface,
    secondaryContainer = SoftGraySurfaceVariant,
    onSecondaryContainer = InkCharcoal,
    tertiary = MossOlive,
    onTertiary = PureWhiteSurface,
    background = PureWhiteBackground,
    onBackground = InkCharcoal,
    surface = PureWhiteSurface,
    onSurface = InkCharcoal,
    surfaceVariant = SoftGraySurfaceVariant,
    onSurfaceVariant = SlateMuted,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = ErrorCrimson,
    onError = PureWhiteSurface,
    errorContainer = ErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = MintPrimaryDark,
    onPrimary = OnMintDark,
    primaryContainer = DarkSageContainer,
    onPrimaryContainer = OnDarkSageContainer,
    secondary = OchreGold,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = OffWhiteText,
    tertiary = MossOlive,
    onTertiary = DarkBackground,
    background = DarkBackground,
    onBackground = OffWhiteText,
    surface = DarkSurface,
    onSurface = OffWhiteText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = MutedSageText,
    outline = DarkBorder,
    outlineVariant = DarkBorder
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun PgVisitorTheme(
    darkTheme: Boolean = false, // White theme enforced by default per white UI specification
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
