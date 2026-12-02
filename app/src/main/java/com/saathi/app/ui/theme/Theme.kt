package com.saathi.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SaathiLightColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = Color.White,
    primaryContainer = DeepTealContainer,
    onPrimaryContainer = DeepTealDark,
    secondary = SoftMintAccent,
    onSecondary = Color.White,
    secondaryContainer = SoftMint,
    onSecondaryContainer = DeepTealDark,
    tertiary = LightBlueAccent,
    onTertiary = Color.White,
    tertiaryContainer = LightBlue,
    onTertiaryContainer = TextPrimary,
    background = CreamBackground,
    onBackground = TextPrimary,
    surface = CardWhite,
    onSurface = TextPrimary,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    error = EmergencyRed,
    onError = Color.White,
    errorContainer = SoftCoralBg,
    onErrorContainer = EmergencyRedDark,
    outline = BorderSoft,
    outlineVariant = BorderSoft
)

val SaathiShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SaathiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SaathiLightColorScheme,
        typography = SaathiTypography,
        shapes = SaathiShapes,
        content = content
    )
}
