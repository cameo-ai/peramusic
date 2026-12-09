package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

internal data class ModernMetadataTextStyles(val title: TextStyle, val artist: TextStyle, val album: TextStyle)

/** All three Default Player arrangements use these Material type roles with the selected app font. */
internal fun resolveModernMetadataTextStyles(
    typography: Typography,
    appearance: ModernMetadataAppearance
): ModernMetadataTextStyles {
    val weight = when (appearance.titleWeight) {
        ModernTitleWeight.REGULAR -> FontWeight.Normal
        ModernTitleWeight.MEDIUM -> FontWeight.Medium
        ModernTitleWeight.BOLD -> FontWeight.Bold
    }
    val scale = appearance.size.scale
    return ModernMetadataTextStyles(
        title = typography.headlineSmall.scaleMetadataText(scale).copy(fontWeight = weight),
        artist = typography.titleMedium.scaleMetadataText(scale),
        album = typography.bodyMedium.scaleMetadataText(scale)
    )
}

private fun TextStyle.scaleMetadataText(scale: Float): TextStyle = if (scale == 1f) this else copy(
    fontSize = if (fontSize.isSp) fontSize * scale else fontSize,
    lineHeight = if (lineHeight.isSp) lineHeight * scale else lineHeight
)

internal fun ModernSecondaryMetadataEmphasis.resolveColor(base: Color, primary: Color): Color = when (this) {
    ModernSecondaryMetadataEmphasis.SUBTLE -> base.copy(alpha = base.alpha * 0.85f)
    ModernSecondaryMetadataEmphasis.STANDARD -> base
    ModernSecondaryMetadataEmphasis.PROMINENT -> lerp(base, primary, 0.70f)
}
