package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.datastore.preferences.core.mutablePreferencesOf
import io.github.rsgarrido.sazanami.data.preferences.decodeAppPreferences
import io.github.rsgarrido.sazanami.data.preferences.selectModernAppearanceChoice
import io.github.rsgarrido.sazanami.data.preferences.writeModernLandscapeLayout
import io.github.rsgarrido.sazanami.data.preferences.writeModernPlayerAppearance
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutConfiguration
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutProfile
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSectionRequest
import io.github.rsgarrido.sazanami.player.customization.normalizeDefaultPlayerLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlayerConfigurationSnapshotTest {
    @Test
    fun allBuiltInSnapshotsReuseTheirExistingRecipesWithoutChangingTheSavedAppearance() {
        val saved = customAppearance()
        val choices = listOf(ModernAppearanceChoice.DEFAULT, ModernAppearanceChoice.ARTWORK_FOCUS,
            ModernAppearanceChoice.MINIMAL, ModernAppearanceChoice.COLORFUL)
        choices.zip(DefaultPlayerBuiltInPreset.entries).forEach { (choice, preset) ->
            val snapshot = preset.configurationSnapshot()
            assertEquals(choice.effectiveAppearance(saved), snapshot.appearance)
            assertEquals(ModernArtworkCornerRounding.STANDARD, snapshot.appearance.artwork.cornerRounding)
            assertEquals(ModernArtworkBorderThickness.OFF, snapshot.appearance.artwork.borderThickness)
            assertEquals(ModernArtworkBorderColorMode.ADAPTIVE, snapshot.appearance.artwork.borderColorMode)
            assertEquals(DEFAULT_MODERN_ARTWORK_BORDER_COLOR_ARGB, snapshot.appearance.artwork.borderColorArgb)
            assertEquals(ModernCustomGradientAppearance(), snapshot.appearance.background.gradient)
            assertNotEquals(ModernBackgroundStyle.CUSTOM_GRADIENT, snapshot.appearance.background.style)
            assertEquals(DefaultPlayerLayoutConfiguration.legacyEquivalent(), snapshot.layout)
            assertEquals(DefaultPlayerPresetIdentity.BuiltIn(preset), choice.configurationIdentity())
        }
        assertEquals(DefaultPlayerPresetIdentity.MyPlayer, ModernAppearanceChoice.MY_PLAYER.configurationIdentity())
        assertSame(saved, DefaultPlayerConfigurationSnapshot.fromLegacy(saved).appearance)
        assertEquals(ModernPlayerAppearance.Default, DefaultPlayerBuiltInPreset.DEFAULT.configurationSnapshot().appearance)
    }

    @Test
    fun interpretingSnapshotsKeepsExistingMyPlayerSelectionAndLandscapePreferencesUntouched() {
        val preferences = mutablePreferencesOf()
        val saved = customAppearance()
        preferences.writeModernPlayerAppearance(saved)
        preferences.selectModernAppearanceChoice(ModernAppearanceChoice.MINIMAL)
        ModernLandscapeLayout.entries.forEach { landscape ->
            preferences.writeModernLandscapeLayout(landscape)
            val before = preferences.asMap().toMap()
            val state = decodeAppPreferences(preferences)
            val myPlayer = DefaultPlayerConfigurationSnapshot.fromLegacy(state.myPlayerAppearance)
            val active = DefaultPlayerConfigurationSnapshot.fromLegacy(state.modernPlayerAppearance)
            DefaultPlayerLayoutProfile.entries.forEach { profile ->
                myPlayer.sectionsFor(profile)
                active.sectionsFor(profile)
            }
            assertEquals(before, preferences.asMap())
            assertEquals(saved, myPlayer.appearance)
            assertEquals(ModernAppearancePreset.MINIMAL.appearance(), active.appearance)
            assertEquals(ModernAppearanceChoice.MINIMAL, decodeAppPreferences(preferences).activeModernAppearanceChoice)
            assertEquals(landscape, decodeAppPreferences(preferences).modernLandscapeLayout)
        }
        preferences.selectModernAppearanceChoice(ModernAppearanceChoice.MY_PLAYER)
        assertEquals(saved, decodeAppPreferences(preferences).modernPlayerAppearance)
    }

    @Test
    fun badgeVisibilityHasExactlyOneAppearanceOwnerIncludingTheMinimalRecipe() {
        val layout = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(
            hiddenElementIds = listOf("audio_quality")
        )).configuration
        val visible = DefaultPlayerConfigurationSnapshot(ModernPlayerAppearance.Default, layout)
        assertTrue(visible.isVisible(DefaultPlayerElement.AUDIO_QUALITY))
        assertTrue(layout.hiddenElements.isEmpty())
        val hidden = visible.copy(appearance = visible.appearance.copy(
            layout = visible.appearance.layout.copy(showAudioQualityBadge = false)
        ))
        assertFalse(hidden.isVisible(DefaultPlayerElement.AUDIO_QUALITY))
        assertTrue(visible.isVisible(DefaultPlayerElement.AUDIO_QUALITY))
        assertSame(visible.layout, hidden.layout)
        assertFalse(DefaultPlayerBuiltInPreset.MINIMAL.configurationSnapshot().isVisible(DefaultPlayerElement.AUDIO_QUALITY))
    }

    @Test
    fun resolvedArrangementsMapToSemanticProfilesWithoutPersistingADeviceLayout() {
        assertEquals(DefaultPlayerLayoutProfile.VERTICAL, DefaultPlayerArrangement.Vertical.configurationProfile())
        assertEquals(DefaultPlayerLayoutProfile.BALANCED, DefaultPlayerArrangement.Balanced.configurationProfile())
        assertEquals(DefaultPlayerLayoutProfile.WIDE_WAVEFORM, DefaultPlayerArrangement.WideWaveform.configurationProfile())
        val snapshot = DefaultPlayerConfigurationSnapshot.fromLegacy(customAppearance())
        val originalIntent = snapshot.layout.toRequest()
        DefaultPlayerArrangement.entries.forEach { arrangement ->
            snapshot.sectionsFor(arrangement.configurationProfile())
            assertEquals(originalIntent, snapshot.layout.toRequest())
        }
    }

    @Test
    fun changingASnapshotCannotChangeItsSourceOrABuiltInRecipe() {
        val original = DefaultPlayerBuiltInPreset.ARTWORK_FOCUS.configurationSnapshot()
        val changedLayout = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(
            sections = listOf(DefaultPlayerSectionRequest("progress")), hiddenElementIds = listOf("artwork")
        )).configuration
        val changed = original.copy(
            appearance = original.appearance.copy(controls = original.appearance.controls.copy(style = ModernControlStyle.OUTLINE)),
            layout = changedLayout
        )
        assertNotEquals(original, changed)
        assertTrue(original.isVisible(DefaultPlayerElement.ARTWORK))
        assertFalse(changed.isVisible(DefaultPlayerElement.ARTWORK))
        assertEquals(ModernControlStyle.GLASS, original.appearance.controls.style)
        assertEquals(original, DefaultPlayerBuiltInPreset.ARTWORK_FOCUS.configurationSnapshot())
    }

    private fun customAppearance(): ModernPlayerAppearance = ModernPlayerAppearance.Default.copy(
        seekbar = ModernSeekbarAppearance(ModernSeekbarStyle.WAVEFORM_PEAKS, ModernWaveformSize.TALL,
            ModernWaveformDensity.SPARSE, ModernSeekbarColorMode.APP_ACCENT),
        background = ModernBackgroundAppearance(ModernBackgroundStyle.SOLID_COLOR, ModernBlurStrength.HIGH,
            ModernDimmingStrength.LOW, 0xFF123456L),
        artwork = ModernArtworkAppearance(ModernArtworkShape.SQUARE, ModernArtworkSize.LARGE,
            ModernArtworkFit.SHOW_FULL, ModernArtworkShadow.STRONG),
        controls = ModernControlAppearance(ModernControlStyle.OUTLINE, ModernControlSize.LARGE,
            ModernControlAccent.ALBUM_DERIVED),
        layout = ModernLayoutAppearance(ModernLayoutDensity.RELAXED, ModernMetadataAlignment.CENTER, false)
    )
}
