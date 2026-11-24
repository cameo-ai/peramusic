package io.github.rsgarrido.sazanami.ui.state

import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.data.preferences.StoredDefaultPlayerPresets
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.BuiltIn
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerConfigurationSnapshot
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetResult
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetState
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearancePreset
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlayerPresetUiStateTest {
    private val legacyAppearance = ModernAppearancePreset.MINIMAL.appearance()
    private val savedAppearance = ModernAppearancePreset.COLORFUL.appearance()
    private val custom = User("customized")

    @Test fun writableCatalogSuppliesCompleteSnapshotWithoutDisplayMetadata() {
        val saved = customCatalog()
        val committed = writable(saved).committedDefaultPlayerConfiguration(legacyAppearance)
        assertEquals(savedAppearance, committed.appearance)
        assertTrue(DefaultPlayerElement.ARTWORK in committed.layout.hiddenElements)

        val renamed = (saved.rename(custom, "New name") as DefaultPlayerPresetResult.Success).state
        assertEquals(committed, writable(renamed).committedDefaultPlayerConfiguration(legacyAppearance))
        val duplicate = (renamed.duplicate(custom, "same-configuration", "Duplicate", selectAfterSave = true)
            as DefaultPlayerPresetResult.Success).state
        assertEquals(committed, writable(duplicate).committedDefaultPlayerConfiguration(legacyAppearance))
    }

    @Test fun legitimateEmptyCatalogUsesBuiltInSelectionRatherThanLegacyAppearance() {
        val builtIn = BuiltIn(DefaultPlayerBuiltInPreset.ARTWORK_FOCUS)
        val empty = (DefaultPlayerPresetState.empty().select(builtIn) as DefaultPlayerPresetResult.Success).state
        assertTrue(empty.customPresets.isEmpty())
        assertEquals(
            DefaultPlayerConfigurationSnapshot.fromLegacy(ModernAppearancePreset.ARTWORK_FOCUS.appearance()),
            writable(empty).committedDefaultPlayerConfiguration(legacyAppearance)
        )
    }

    @Test fun pendingAndUnavailableReadsUseLegacyProjectionWhileReadOnlyStorageUsesSafeSnapshot() {
        val legacy = DefaultPlayerConfigurationSnapshot.fromLegacy(legacyAppearance)
        val pending: DefaultPlayerPresetStorage? = null
        val initialization = DefaultPlayerPresetStorage.Uninitialized
        val failedRead = DefaultPlayerPresetStorage.ReadFailed(IOException("Read unavailable"))
        assertEquals(legacy, pending.committedDefaultPlayerConfiguration(legacyAppearance))
        assertEquals(legacy, initialization.committedDefaultPlayerConfiguration(legacyAppearance))
        assertEquals(legacy, failedRead.committedDefaultPlayerConfiguration(legacyAppearance))

        val saved = customCatalog()
        val recovered = DefaultPlayerPresetStorage.ReadOnly(DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY, saved)
        assertEquals(saved.selectedPreset.configuration, recovered.committedDefaultPlayerConfiguration(legacyAppearance))
        val unsupported = DefaultPlayerPresetStorage.ReadOnly(DefaultPlayerPresetStorage.Reason.UNSUPPORTED_FORMAT)
        assertEquals(
            DefaultPlayerConfigurationSnapshot.fromLegacy(ModernPlayerAppearance.Default),
            unsupported.committedDefaultPlayerConfiguration(legacyAppearance)
        )
    }

    private fun customCatalog(): DefaultPlayerPresetState = (DefaultPlayerPresetState.empty().create(
        custom.id, "Customized", savedAppearance, DefaultPlayerLayoutRequest(hiddenElementIds = listOf("artwork")),
        selectAfterSave = true
    ) as DefaultPlayerPresetResult.Success).state

    private fun writable(state: DefaultPlayerPresetState) =
        DefaultPlayerPresetStorage.Writable(StoredDefaultPlayerPresets(state))
}
