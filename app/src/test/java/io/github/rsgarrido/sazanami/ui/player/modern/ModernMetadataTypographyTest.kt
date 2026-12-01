package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.rsgarrido.sazanami.data.preferences.AppFont
import io.github.rsgarrido.sazanami.ui.theme.typographyFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModernMetadataTypographyTest {
    @Test fun standardUsesTheExistingMaterialRolesAndAppFont() {
        for (font in AppFont.entries) {
            val theme = typographyFor(font)
            val resolved = resolveModernMetadataTextStyles(theme, ModernMetadataAppearance())
            assertEquals(theme.headlineSmall.copy(fontWeight = FontWeight.Bold), resolved.title)
            assertEquals(theme.titleMedium, resolved.artist)
            assertEquals(theme.bodyMedium, resolved.album)
        }
    }

    @Test fun sizeScalesScalableMetricsAndWeightChangesOnlyTheTitle() {
        val theme = typographyFor(AppFont.DEVICE)
        val baseline = resolveModernMetadataTextStyles(theme, ModernMetadataAppearance())
        for ((profile, factor) in listOf(ModernMetadataSize.COMPACT to 0.85f, ModernMetadataSize.LARGE to 1.2f)) {
            val scaled = resolveModernMetadataTextStyles(theme, ModernMetadataAppearance(size = profile))
            for ((original, result) in listOf(baseline.title to scaled.title, baseline.artist to scaled.artist,
                baseline.album to scaled.album)) {
                assertEquals(original.fontSize * factor, result.fontSize)
                assertEquals(original.lineHeight * factor, result.lineHeight)
                assertEquals(original.letterSpacing, result.letterSpacing)
                assertEquals(FontFamily.Default, result.fontFamily)
            }
        }
        val weighted = resolveModernMetadataTextStyles(theme, ModernMetadataAppearance(titleWeight = ModernTitleWeight.REGULAR))
        assertEquals(baseline.copy(title = baseline.title.copy(fontWeight = FontWeight.Normal)), weighted)
        assertEquals(FontWeight.Medium, resolveModernMetadataTextStyles(theme,
            ModernMetadataAppearance(titleWeight = ModernTitleWeight.MEDIUM)).title.fontWeight)
    }

    @Test fun emphasisUsesTheSelectedStrengthAndPreservesForegroundHierarchy() {
        val primary = Color.White
        val artist = primary.copy(alpha = .88f)
        val album = primary.copy(alpha = .68f)
        for (base in listOf(artist, album)) {
            assertEquals(base.copy(alpha = base.alpha * .85f),
                ModernSecondaryMetadataEmphasis.SUBTLE.resolveColor(base, primary))
            assertEquals(base, ModernSecondaryMetadataEmphasis.STANDARD.resolveColor(base, primary))
            val prominent = ModernSecondaryMetadataEmphasis.PROMINENT.resolveColor(base, primary)
            assertEquals(base.alpha + (primary.alpha - base.alpha) * .70f, prominent.alpha, 1f / 255f)
        }
        for (emphasis in ModernSecondaryMetadataEmphasis.entries) {
            val artistColor = emphasis.resolveColor(artist, primary)
            val albumColor = emphasis.resolveColor(album, primary)
            assertTrue("$emphasis should keep title, artist, and album distinct",
                primary.alpha > artistColor.alpha && artistColor.alpha > albumColor.alpha)
        }
    }

    @Test fun emphasisKeepsTextStylesAndLayoutIdentity() {
        val baseline = ModernPlayerAppearance.Default
        val theme = typographyFor(AppFont.DEVICE)
        fun morph(appearance: ModernPlayerAppearance) =
            DefaultPlayerMorphStructure.from(DefaultPlayerConfigurationSnapshot.fromLegacy(appearance))
        val baselineStyles = resolveModernMetadataTextStyles(theme, baseline.metadata)
        val baselineMorph = morph(baseline)
        for (emphasis in ModernSecondaryMetadataEmphasis.entries) {
            val emphasized = baseline.copy(metadata = baseline.metadata.copy(secondaryEmphasis = emphasis))
            assertEquals(baselineStyles, resolveModernMetadataTextStyles(theme, emphasized.metadata))
            assertEquals(baselineMorph, morph(emphasized))
        }
        for (geometry in listOf(baseline.metadata.copy(size = ModernMetadataSize.LARGE),
            baseline.metadata.copy(titleWeight = ModernTitleWeight.MEDIUM),
            baseline.metadata.copy(spacing = ModernMetadataSpacing.SPACIOUS))) {
            assertNotEquals(baselineMorph, morph(baseline.copy(metadata = geometry)))
        }
    }
}
