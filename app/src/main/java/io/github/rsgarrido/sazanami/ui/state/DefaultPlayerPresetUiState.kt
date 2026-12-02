package io.github.rsgarrido.sazanami.ui.state

import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerConfigurationSnapshot
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance

/** A committed request contains configuration only. Identity and names stay in Settings. */
internal fun DefaultPlayerPresetStorage?.committedDefaultPlayerConfiguration(
    legacyAppearance: ModernPlayerAppearance
): DefaultPlayerConfigurationSnapshot = when (this) {
    is DefaultPlayerPresetStorage.Writable -> catalog.state.selectedPreset.configuration
    is DefaultPlayerPresetStorage.ReadOnly ->
        safeState?.selectedPreset?.configuration
            ?: DefaultPlayerConfigurationSnapshot.fromLegacy(ModernPlayerAppearance.Default)
    null, DefaultPlayerPresetStorage.Uninitialized, is DefaultPlayerPresetStorage.ReadFailed ->
        DefaultPlayerConfigurationSnapshot.fromLegacy(legacyAppearance)
}
