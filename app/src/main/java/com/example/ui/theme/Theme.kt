package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PixelColorScheme = lightColorScheme(
    primary = ArcadeGreen,
    onPrimary = PixelWhite,
    primaryContainer = ArcadeGreenLight,
    onPrimaryContainer = PixelInk,
    secondary = ArcadeOrange,
    onSecondary = PixelWhite,
    secondaryContainer = ArcadeOrangeLight,
    onSecondaryContainer = PixelInk,
    tertiary = ArcadeGold,
    onTertiary = PixelInk,
    background = ArcadeCyan,
    onBackground = PixelInk,
    surface = PixelCream,
    onSurface = PixelInk,
    surfaceVariant = PixelCreamLight,
    onSurfaceVariant = PixelInkSoft,
    outline = PixelInk,
    error = ArcadeRed,
    onError = PixelWhite
)

private val PixelShapes = Shapes(
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp)
)

@Composable
fun PixelFlapTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PixelColorScheme,
        typography = PixelTypography,
        shapes = PixelShapes,
        content = content
    )
}
