package io.github.rsgarrido.sazanami.data.preferences

import androidx.datastore.preferences.core.mutablePreferencesOf
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutConfiguration
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.BuiltIn
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetResult
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetState
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearanceChoice
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearancePreset
import io.github.rsgarrido.sazanami.ui.player.modern.ModernLandscapeLayout
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlayerPresetMigrationTest {
    private val default = BuiltIn(DefaultPlayerBuiltInPreset.DEFAULT)
    private val migrated = User("legacy-my-player")

    @Test fun freshAndResetDefaultsStayEmptyBecauseBothDefaultRecipesMatch() {
        val fresh = mutablePreferencesOf()
        assertEquals(ModernAppearancePreset.DEFAULT.appearance(), decodeAppPreferences(fresh).modernPlayerAppearance)
        assertEquals(default, fresh.legacyDefaultPlayerPresets().state.selectedIdentity)
        assertTrue(fresh.legacyDefaultPlayerPresets().state.customPresets.isEmpty())

        fresh.writeModernPlayerAppearance(ModernAppearancePreset.COLORFUL.appearance())
        fresh.resetMyPlayerAppearance()
        fresh.writeModernLandscapeLayout(ModernLandscapeLayout.WIDE_WAVEFORM)
        assertFalse(fresh.hasLegacyDefaultPlayerAppearance())
        assertTrue(fresh.legacyDefaultPlayerPresets().state.customPresets.isEmpty())
        assertEquals(ModernLandscapeLayout.WIDE_WAVEFORM, decodeAppPreferences(fresh).modernLandscapeLayout)
    }

    @Test fun rawAppearanceKeysPreserveExplicitlySavedDefaultEquivalentCustomization() {
        val raw = mutablePreferencesOf()
        raw.writeModernPlayerAppearance(ModernPlayerAppearance.Default)
        val catalog = raw.legacyDefaultPlayerPresets()
        assertTrue(raw.hasLegacyDefaultPlayerAppearance())
        assertEquals(migrated, catalog.state.selectedIdentity)
        assertEquals(migrated, catalog.legacySlot)
        assertEquals("My Player", catalog.state.customPresets.single().name)
        assertEquals(DefaultPlayerLayoutConfiguration.legacyEquivalent(), catalog.state.selectedPreset.configuration.layout)
    }

    @Test fun customAppearanceSurvivesInactiveMigrationAndContinuesUsingItsStableId() {
        val raw = mutablePreferencesOf()
        val custom = ModernAppearancePreset.MINIMAL.appearance()
        raw.writeModernPlayerAppearance(custom)
        raw.selectModernAppearanceChoice(ModernAppearanceChoice.COLORFUL)
        val inactive = raw.legacyDefaultPlayerPresets()
        assertEquals(BuiltIn(DefaultPlayerBuiltInPreset.COLORFUL), inactive.state.selectedIdentity)
        assertEquals(migrated, inactive.legacySlot)
        assertEquals(custom, inactive.state.resolve(migrated)?.configuration?.appearance)
        raw.selectModernAppearanceChoice(ModernAppearanceChoice.MY_PLAYER)
        assertEquals(migrated, raw.legacyDefaultPlayerPresets().state.selectedIdentity)
    }

    @Test fun loadedReplacementEpochIsSeparateFromSchema19SlotAndPayload() {
        val raw = mutablePreferencesOf()
        val original = DefaultPlayerPresetState.empty().create(
            migrated.id, "MY PLAYER", ModernAppearancePreset.MINIMAL.appearance()
        ) as DefaultPlayerPresetResult.Success
        raw.writeDefaultPlayerPresets(StoredDefaultPlayerPresets(original.state, legacySlot = migrated))
        val payload = requireNotNull(raw[defaultPlayerPresetPayloadKey])
        raw[defaultPlayerPresetReplacementEpochKey] = 5L
        val decoded = raw.readDefaultPlayerPresetStorage() as DefaultPlayerPresetStorage.Writable
        assertEquals(original.state, decoded.catalog.state)
        assertEquals(migrated, decoded.catalog.legacySlot)
        assertEquals(default, decoded.catalog.state.selectedIdentity)
        assertEquals(5L, decoded.replacementEpoch)
        assertEquals(payload, DefaultPlayerPresetCodec.encode(decoded.catalog).toString())
        assertEquals(0L, (DefaultPlayerPresetCodec.decode(payload) as DefaultPlayerPresetStorage.Writable).replacementEpoch)
    }

    @Test fun wrongTypeAtCatalogKeyIsUnreadableRatherThanUninitialized() {
        val key = androidx.datastore.preferences.core.intPreferencesKey(defaultPlayerPresetPayloadKey.name)
        val raw = mutablePreferencesOf(key to 7)
        val result = raw.readDefaultPlayerPresetStorage() as DefaultPlayerPresetStorage.ReadOnly
        assertEquals(DefaultPlayerPresetStorage.Reason.MALFORMED, result.reason)
        assertEquals(7, raw[key])
    }
}
