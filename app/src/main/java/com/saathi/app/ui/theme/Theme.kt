package com.saathi.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.ElderlyTextSize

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

private fun TextStyle.scaleForIndic(
    sizeFactor: Float,
    isIndicScript: Boolean
): TextStyle {
    // Malayalam & Devanagari glyphs render wider and taller than Latin at the same sp,
    // so apply gentle optical font calibration while expanding lineHeight for vowel marks.
    val opticalFactor = if (isIndicScript) 0.93f else 1.0f
    val lineBoost = if (isIndicScript) 1.06f else 1.0f
    val effectiveSize = sizeFactor * opticalFactor
    return if (effectiveSize == 1.0f && lineBoost == 1.0f) {
        this
    } else {
        copy(
            fontSize = fontSize * effectiveSize,
            lineHeight = lineHeight * effectiveSize * lineBoost
        )
    }
}

private fun scaledTypography(
    textSize: ElderlyTextSize,
    language: AppLanguage
): Typography {
    val isIndic = language != AppLanguage.ENGLISH
    val headlineScale = when (textSize) {
        ElderlyTextSize.NORMAL -> 1.0f
        ElderlyTextSize.LARGE -> 1.10f
        ElderlyTextSize.EXTRA_LARGE -> 1.18f
    }
    val bodyTitleScale = when (textSize) {
        ElderlyTextSize.NORMAL -> 1.0f
        ElderlyTextSize.LARGE -> 1.14f
        ElderlyTextSize.EXTRA_LARGE -> 1.25f
    }
    val labelScale = when (textSize) {
        ElderlyTextSize.NORMAL -> 1.0f
        ElderlyTextSize.LARGE -> 1.08f
        ElderlyTextSize.EXTRA_LARGE -> 1.12f
    }

    return SaathiTypography.copy(
        displaySmall = SaathiTypography.displaySmall.scaleForIndic(headlineScale, isIndic),
        headlineLarge = SaathiTypography.headlineLarge.scaleForIndic(headlineScale, isIndic),
        headlineMedium = SaathiTypography.headlineMedium.scaleForIndic(headlineScale, isIndic),
        headlineSmall = SaathiTypography.headlineSmall.scaleForIndic(headlineScale, isIndic),
        titleLarge = SaathiTypography.titleLarge.scaleForIndic(bodyTitleScale, isIndic),
        titleMedium = SaathiTypography.titleMedium.scaleForIndic(bodyTitleScale, isIndic),
        titleSmall = SaathiTypography.titleSmall.scaleForIndic(bodyTitleScale, isIndic),
        bodyLarge = SaathiTypography.bodyLarge.scaleForIndic(bodyTitleScale, isIndic),
        bodyMedium = SaathiTypography.bodyMedium.scaleForIndic(bodyTitleScale, isIndic),
        bodySmall = SaathiTypography.bodySmall.scaleForIndic(bodyTitleScale, isIndic),
        labelLarge = SaathiTypography.labelLarge.scaleForIndic(labelScale, isIndic),
        labelMedium = SaathiTypography.labelMedium.scaleForIndic(labelScale, isIndic)
    )
}

@Composable
fun SaathiTheme(
    textSize: ElderlyTextSize = ElderlyTextSize.NORMAL,
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit
) {
    val typography = remember(textSize, language) { scaledTypography(textSize, language) }
    MaterialTheme(
        colorScheme = SaathiLightColorScheme,
        typography = typography,
        shapes = SaathiShapes,
        content = content
    )
}
