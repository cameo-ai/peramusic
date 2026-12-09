package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModernArtworkAndGradientPolicyTest {
    @Test fun roundingPreservesLegacyCornersAndInterpolatesFromTheMiniArtwork() {
        val baselineRadii = listOf(0f, 10f, 30f, 48f)
        ModernArtworkShape.entries.zip(baselineRadii).forEach { (shape, radius) ->
            val standard = ModernArtworkAppearance(shape = shape)
            val slight = standard.copy(cornerRounding = ModernArtworkCornerRounding.SLIGHT)
            val generous = standard.copy(cornerRounding = ModernArtworkCornerRounding.GENEROUS)
            assertEquals(radius, modernArtworkExpandedCornerRadiusDp(standard, 300f), 0f)
            assertEquals(radius * .60f, modernArtworkExpandedCornerRadiusDp(slight, 300f), .001f)
            assertEquals(radius * 1.40f, modernArtworkExpandedCornerRadiusDp(generous, 300f), .001f)
            assertTrue(modernArtworkExpandedCornerRadiusDp(generous, 60f) <= 30f)
            assertEquals(10f, modernArtworkMorphCornerRadiusDp(generous, 0f, 300f), 0f)
            assertEquals((10f + radius * 1.40f) / 2f, modernArtworkMorphCornerRadiusDp(generous, .5f, 300f), .001f)
            assertEquals(radius * 1.40f, modernArtworkMorphCornerRadiusDp(generous, 1f, 300f), .001f)
        }
    }

    @Test fun bordersFollowTheExpandedOwnerAndUseTheSelectedColorSource() {
        assertEquals(listOf(0, 1, 2, 4), ModernArtworkBorderThickness.entries.map { it.widthDp })
        val base = ModernArtworkAppearance()
        val visible = base.copy(borderThickness = ModernArtworkBorderThickness.THICK)
        assertNull(modernArtworkBorderColor(base, Color.White, Color.Blue, 1f))
        assertNull(modernArtworkBorderColor(visible, Color.White, Color.Blue, 0f))
        assertEquals(Color.Black.copy(alpha = .70f), modernArtworkBorderColor(visible, Color.Black, Color.Blue, 1f))
        val accent = visible.copy(borderColorMode = ModernArtworkBorderColorMode.ACCENT)
        assertEquals(Color.Blue, modernArtworkBorderColor(accent, Color.Black, Color.Blue, 1f))
        val custom = visible.copy(borderColorMode = ModernArtworkBorderColorMode.CUSTOM, borderColorArgb = 0x00123456L)
        assertEquals(Color(0xFF123456).copy(alpha = .5f), modernArtworkBorderColor(custom, Color.White, Color.Blue, .5f))
    }

    @Test fun artworkDecorationAndGradientDoNotChangeGeometryOrMeasurementIdentity() {
        val base = ModernPlayerAppearance.Default
        val decorated = base.copy(
            artwork = base.artwork.copy(
                cornerRounding = ModernArtworkCornerRounding.GENEROUS,
                borderThickness = ModernArtworkBorderThickness.THICK
            ),
            background = base.background.copy(style = ModernBackgroundStyle.CUSTOM_GRADIENT)
        )
        assertEquals(DefaultPlayerMorphStructure.from(DefaultPlayerConfigurationSnapshot.fromLegacy(base)),
            DefaultPlayerMorphStructure.from(DefaultPlayerConfigurationSnapshot.fromLegacy(decorated)))
        val cases = listOf(
            Triple(412.dp, 850.dp, ModernLandscapeLayout.BALANCED) to DefaultPlayerArrangement.Vertical,
            Triple(1280.dp, 800.dp, ModernLandscapeLayout.BALANCED) to DefaultPlayerArrangement.Balanced,
            Triple(1280.dp, 800.dp, ModernLandscapeLayout.WIDE_WAVEFORM) to DefaultPlayerArrangement.WideWaveform
        )
        for ((viewport, arrangement) in cases) {
            val (width, height, preference) = viewport
            val expected = resolveDefaultPlayerLayout(width, height, preferredLandscapeLayout = preference)
            assertEquals(arrangement, expected.arrangement)
            assertEquals(expected, resolveDefaultPlayerLayout(
                width, height, appearance = decorated, preferredLandscapeLayout = preference
            ))
        }
    }

    @Test fun directionsUsePhysicalViewportEdgesInPortraitAndLandscape() {
        for ((width, height) in listOf(412f to 850f, 1280f to 800f)) {
            assertEquals(Offset.Zero to Offset(0f, height), ModernGradientDirection.VERTICAL.offsets(width, height))
            assertEquals(Offset.Zero to Offset(width, 0f), ModernGradientDirection.HORIZONTAL.offsets(width, height))
            assertEquals(Offset.Zero to Offset(width, height), ModernGradientDirection.DOWN_RIGHT.offsets(width, height))
            assertEquals(Offset(width, 0f) to Offset(0f, height), ModernGradientDirection.DOWN_LEFT.offsets(width, height))
        }
    }

    @Test fun uniformLightDarkAndMixedGradientsDriveTheEffectiveStatusIconPolicy() {
        val dark = ModernCustomGradientAppearance()
        val light = dark.copy(startColorArgb = 0xFFF5FAE0L, endColorArgb = 0xFFDFECFFL)
        val uniform = dark.copy(startColorArgb = 0xFFF5FAE0L, endColorArgb = 0xFFF5FAE0L)
        val mixed = dark.copy(startColorArgb = 0xFFFFFFFFL, endColorArgb = 0xFF121030L)
        val saturated = dark.copy(startColorArgb = 0xFFFF1800L, endColorArgb = 0xFF0000FFL)
        for (direction in ModernGradientDirection.entries) {
            for ((input, foreground) in listOf(
                dark to Color.White, light to Color.Black, uniform to Color.Black,
                mixed to Color.White, saturated to Color.White
            )) {
                val gradient = input.copy(direction = direction)
                val resolved = resolveModernCustomGradient(gradient)
                val background = ModernBackgroundAppearance(style = ModernBackgroundStyle.CUSTOM_GRADIENT, gradient = gradient)
                assertEquals(foreground, resolved.foreground)
                assertEquals(foreground == Color.Black, defaultPlayerUsesDarkStatusBarIcons(background))
                val appearance = ModernPlayerAppearance(background = background)
                assertFalse(shouldDrawDefaultPlayerStatusBarScrim(appearance, 24.dp))
                assertFalse(shouldDrawDefaultPlayerStatusBarScrim(appearance.copy(showStatusBar = false), 24.dp))
                if (input == mixed || input == saturated) {
                    assertTrue(resolved.shadeAlpha > 0f)
                    assertTrue(resolved.contrastBackground.luminance() <= .12f)
                } else {
                    assertEquals(0f, resolved.shadeAlpha, 0f)
                    assertEquals(Color(input.startColorArgb.toInt()), resolved.start)
                    assertEquals(Color(input.endColorArgb.toInt()), resolved.end)
                }
                assertEquals(resolved.end, resolveModernCustomGradient(gradient.swapColors()).start)
                assertEquals(resolved.start, resolveModernCustomGradient(gradient.swapColors()).end)
            }
        }
    }
}
