package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModernPlayerBackgroundPolicyTest {
    @Test fun immersiveStatusProtectionCoversBrightArtworkAndFollowsWindowVisibility() {
        val alpha = defaultPlayerImmersiveStatusScrimAlpha(true, 24.dp, 1f)
        val effective = Color(1f - alpha, 1f - alpha, 1f - alpha)
        assertTrue(1.05f / (effective.luminance() + 0.05f) >= 4.5f)
        assertEquals(alpha / 2, defaultPlayerImmersiveStatusScrimAlpha(true, 24.dp, .5f), .001f)
        assertEquals(0f, defaultPlayerImmersiveStatusScrimAlpha(true, 24.dp, 0f), 0f)
        assertEquals(0f, defaultPlayerImmersiveStatusScrimAlpha(false, 24.dp, 1f), 0f)
        assertEquals(0f, defaultPlayerImmersiveStatusScrimAlpha(true, 0.dp, 1f), 0f)
    }

    @Test fun statusIconsUseTheEffectiveSolidColorAfterTheReadabilityScrim() {
        val solid = ModernBackgroundAppearance(style = ModernBackgroundStyle.SOLID_COLOR)
        assertTrue(defaultPlayerUsesDarkStatusBarIcons(solid.copy(solidColorArgb = 0xFFFFFFFFL)))
        // The 8% scrim leaves #808080 above the crossover (~#767676), but takes
        // #7A7A7A below it (~#707070). Using the source color would pick dark icons for both.
        assertTrue("Dark icons over the scrimmed #808080",
            defaultPlayerUsesDarkStatusBarIcons(solid.copy(solidColorArgb = 0xFF808080L)))
        assertFalse("Light icons over the scrimmed #7A7A7A",
            defaultPlayerUsesDarkStatusBarIcons(solid.copy(solidColorArgb = 0xFF7A7A7AL)))
        assertFalse(defaultPlayerUsesDarkStatusBarIcons(solid.copy(solidColorArgb = 0xFF070707L)))
        assertFalse(defaultPlayerUsesDarkStatusBarIcons(solid.copy(style = ModernBackgroundStyle.PURE_BLACK)))
        assertEquals(0f, defaultPlayerStatusBarScrimAlpha(solid, 0f), 0f)
    }

    @Test fun complexBarBackgroundsProtectWhiteIconsOnlyAsMuchAsNeededAfterExistingDimming() {
        for (style in listOf(ModernBackgroundStyle.ALBUM_GRADIENT, ModernBackgroundStyle.BLURRED_ARTWORK,
            ModernBackgroundStyle.DETAILED_ARTWORK)) {
            for (dimming in ModernDimmingStrength.entries) {
                val background = ModernBackgroundAppearance(style = style, dimmingStrength = dimming)
                val artworkShade = if (style == ModernBackgroundStyle.ALBUM_GRADIENT) 0f else 0.6f
                val extra = defaultPlayerStatusBarScrimAlpha(background, artworkShade)
                assertFalse(defaultPlayerUsesDarkStatusBarIcons(background))
                val worstCase = (1f - dimming.overlayAlpha) * (1f - artworkShade) * (1f - extra)
                assertTrue(1.05f / (Color(worstCase, worstCase, worstCase).luminance() + 0.05f) >= 4.5f)
                if (artworkShade > 0f || dimming == ModernDimmingStrength.HIGH) assertEquals(0f, extra, 0f)
            }
        }
    }

    @Test fun onlyVisibleStatusBarsWithAReservedBandCanAddProtectionOverComplexBackgrounds() {
        for (style in ModernBackgroundStyle.entries) {
            val appearance = ModernPlayerAppearance(
                background = ModernBackgroundAppearance(style = style, dimmingStrength = ModernDimmingStrength.LOW)
            )
            val usesTopProtection = when (style) {
                ModernBackgroundStyle.ALBUM_GRADIENT,
                ModernBackgroundStyle.BLURRED_ARTWORK,
                ModernBackgroundStyle.DETAILED_ARTWORK -> true
                ModernBackgroundStyle.PURE_BLACK, ModernBackgroundStyle.SOLID_COLOR,
                ModernBackgroundStyle.CUSTOM_GRADIENT -> false
            }
            assertEquals(style.name, usesTopProtection, shouldDrawDefaultPlayerStatusBarScrim(appearance, 24.dp))
            assertFalse(shouldDrawDefaultPlayerStatusBarScrim(appearance.copy(showStatusBar = false), 24.dp))
            assertFalse(shouldDrawDefaultPlayerStatusBarScrim(appearance, 0.dp))
            if (usesTopProtection) {
                val artworkShade = if (style == ModernBackgroundStyle.ALBUM_GRADIENT) 0f else 0.15f
                assertTrue(defaultPlayerStatusBarScrimAlpha(appearance.background, artworkShade) > 0f)
            }
        }
    }

    @Test
    fun android10UsesScrimWithoutPlatformBlur() {
        val policy = modernBackgroundPolicy(sdkInt = 29)

        assertFalse(policy.usePlatformBlur)
        assertTrue(policy.legacyScrimAlpha > 0f)
    }

    @Test
    fun android12AndNewerKeepPlatformBlurWithoutExtraScrim() {
        listOf(31, 36).forEach { sdk ->
            val policy = modernBackgroundPolicy(sdk)

            assertTrue(policy.usePlatformBlur)
            assertEquals(0f, policy.legacyScrimAlpha)
        }
    }

    @Test
    fun detailedArtworkAlwaysUsesLessBlurThanBlurredArtwork() {
        ModernBlurStrength.entries.forEach { strength ->
            val blurred = modernBackgroundPolicy(
                sdkInt = 36,
                backgroundStyle = ModernBackgroundStyle.BLURRED_ARTWORK,
                blurStrength = strength
            )
            val detailed = modernBackgroundPolicy(
                sdkInt = 36,
                backgroundStyle = ModernBackgroundStyle.DETAILED_ARTWORK,
                blurStrength = strength
            )

            assertTrue(detailed.blurRadiusDp < blurred.blurRadiusDp)
        }
    }

    @Test
    fun nonArtworkBackgroundsNeverRequestBlurOrLegacyFallbackScrim() {
        listOf(
            ModernBackgroundStyle.ALBUM_GRADIENT,
            ModernBackgroundStyle.SOLID_COLOR,
            ModernBackgroundStyle.PURE_BLACK,
            ModernBackgroundStyle.CUSTOM_GRADIENT
        ).forEach { style ->
            val policy = modernBackgroundPolicy(29, style, ModernBlurStrength.HIGH)

            assertFalse(policy.usePlatformBlur)
            assertEquals(0, policy.blurRadiusDp)
            assertEquals(0f, policy.legacyScrimAlpha)
        }
    }
}
