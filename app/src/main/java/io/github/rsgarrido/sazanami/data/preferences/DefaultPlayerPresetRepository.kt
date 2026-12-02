package io.github.rsgarrido.sazanami.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.BuiltIn
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetEditorCommit
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetError
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetResult
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetState
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearanceChoice
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearancePreset
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.configurationIdentity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import java.io.IOException

internal val defaultPlayerPresetPayloadKey = stringPreferencesKey("default_player_preset_catalog")
/** Local invalidation token for open editors and dialogs across a full preferences restore. */
internal val defaultPlayerPresetReplacementEpochKey = longPreferencesKey("default_player_preset_replacement_epoch")
private val defaultIdentity = BuiltIn(DefaultPlayerBuiltInPreset.DEFAULT)
private val immersiveIdentity = BuiltIn(DefaultPlayerBuiltInPreset.IMMERSIVE)
private const val MIGRATED_ID = "legacy-my-player"
private const val MIGRATED_NAME = "My Player"

internal sealed interface DefaultPlayerPresetWriteResult {
    data class Success(val state: DefaultPlayerPresetState) : DefaultPlayerPresetWriteResult
    data class Rejected(val reason: DefaultPlayerPresetError) : DefaultPlayerPresetWriteResult
    data class Blocked(val storage: DefaultPlayerPresetStorage) : DefaultPlayerPresetWriteResult
    data class SerializationFailed(val cause: SerializationException) : DefaultPlayerPresetWriteResult
    data class StorageFailed(val cause: IOException) : DefaultPlayerPresetWriteResult
}

/** Uses the same Preferences DataStore as the existing appearance keys and preference restore. */
internal class DefaultPlayerPresetRepository(private val dataStore: DataStore<Preferences>) {
    val storage: Flow<DefaultPlayerPresetStorage> = dataStore.data
        .map(Preferences::readDefaultPlayerPresetStorage)
        .catch { error ->
            if (error is IOException) emit(DefaultPlayerPresetStorage.ReadFailed(error)) else throw error
        }
        .distinctUntilChanged()

    /** Call explicitly at authority cutover. A present payload, including an empty one, wins. */
    suspend fun initialize(): DefaultPlayerPresetWriteResult = transaction { preferences, storage ->
        when (storage) {
            DefaultPlayerPresetStorage.Uninitialized -> {
                val catalog = preferences.legacyDefaultPlayerPresets()
                preferences.writeDefaultPlayerPresets(catalog)
                DefaultPlayerPresetWriteResult.Success(catalog.state)
            }
            is DefaultPlayerPresetStorage.Writable -> {
                // Earlier builds projected Immersive as My Player, exposing the old custom
                // slot to the widget. Repair only the legacy selection, keeping the catalog bytes.
                if (storage.catalog.state.selectedIdentity == immersiveIdentity &&
                    preferences.legacyDefaultPlayerChoice() == ModernAppearanceChoice.MY_PLAYER) {
                    preferences.selectModernAppearanceChoice(ModernAppearanceChoice.DEFAULT)
                }
                DefaultPlayerPresetWriteResult.Success(storage.catalog.state)
            }
            else -> DefaultPlayerPresetWriteResult.Blocked(storage)
        }
    }

    suspend fun create(
        id: String, name: String, appearance: ModernPlayerAppearance,
        layout: DefaultPlayerLayoutRequest, selectAfterSave: Boolean = false,
        expectedReplacementEpoch: Long? = null
    ) = mutate(expectedReplacementEpoch) { it.create(id, name, appearance, layout, selectAfterSave) }

    suspend fun select(identity: DefaultPlayerPresetIdentity, expectedReplacementEpoch: Long? = null) =
        mutate(expectedReplacementEpoch) { it.select(identity) }

    suspend fun update(
        identity: DefaultPlayerPresetIdentity, appearance: ModernPlayerAppearance,
        layout: DefaultPlayerLayoutRequest, selectAfterSave: Boolean = false,
        expectedReplacementEpoch: Long? = null
    ) = mutate(expectedReplacementEpoch) { it.update(identity, appearance, layout, selectAfterSave) }

    /** Validate against current preferences and save the full snapshot and selection together. */
    suspend fun commitEditor(request: DefaultPlayerPresetEditorCommit): DefaultPlayerPresetWriteResult =
        mutate(request.replacementEpoch) { it.commitEditor(request) }

    suspend fun rename(identity: DefaultPlayerPresetIdentity, name: String, expectedReplacementEpoch: Long? = null) =
        mutate(expectedReplacementEpoch) { it.rename(identity, name) }

    suspend fun duplicate(
        source: DefaultPlayerPresetIdentity, id: String, name: String, expectedReplacementEpoch: Long? = null
    ) = mutate(expectedReplacementEpoch) { it.duplicate(source, id, name) }

    suspend fun copyAndSelect(
        source: DefaultPlayerPresetIdentity, id: String, name: String, expectedReplacementEpoch: Long? = null
    ) = mutate(expectedReplacementEpoch) { it.duplicate(source, id, name, selectAfterSave = true) }

    suspend fun delete(identity: DefaultPlayerPresetIdentity, expectedReplacementEpoch: Long? = null) =
        mutate(expectedReplacementEpoch) { it.delete(identity) }

    private suspend fun mutate(
        expectedReplacementEpoch: Long?,
        operation: (DefaultPlayerPresetState) -> DefaultPlayerPresetResult
    ): DefaultPlayerPresetWriteResult = transaction { preferences, storage ->
        if (storage !is DefaultPlayerPresetStorage.Writable) {
            return@transaction DefaultPlayerPresetWriteResult.Blocked(storage)
        }
        if (expectedReplacementEpoch != null && expectedReplacementEpoch != storage.replacementEpoch) {
            return@transaction DefaultPlayerPresetWriteResult.Rejected(DefaultPlayerPresetError.CATALOG_REPLACED)
        }
        val old = storage.catalog
        when (val result = operation(old.state)) {
            is DefaultPlayerPresetResult.Rejected -> DefaultPlayerPresetWriteResult.Rejected(result.reason)
            is DefaultPlayerPresetResult.Success -> {
                if (result.state != old.state) {
                    val updated = old.withState(result.state)
                    preferences.writeDefaultPlayerPresets(updated)
                    preferences.projectDefaultPlayerPresets(updated)
                }
                DefaultPlayerPresetWriteResult.Success(result.state)
            }
        }
    }

    private suspend fun transaction(
        apply: (MutablePreferences, DefaultPlayerPresetStorage) -> DefaultPlayerPresetWriteResult
    ): DefaultPlayerPresetWriteResult {
        var result: DefaultPlayerPresetWriteResult? = null
        return try {
            dataStore.edit { preferences -> result = apply(preferences, preferences.readDefaultPlayerPresetStorage()) }
            checkNotNull(result)
        } catch (error: SerializationException) {
            DefaultPlayerPresetWriteResult.SerializationFailed(error)
        } catch (error: IOException) {
            DefaultPlayerPresetWriteResult.StorageFailed(error)
        }
    }
}

internal fun DefaultPlayerPresetIdentity.legacyAppearanceChoice(): ModernAppearanceChoice =
    if (this == immersiveIdentity) {
        // The widget's supported background, artwork shape and accent match Default.
        ModernAppearanceChoice.DEFAULT
    } else ModernAppearanceChoice.entries.firstOrNull { it.configurationIdentity() == this }
        ?: ModernAppearanceChoice.MY_PLAYER

internal fun Preferences.readDefaultPlayerPresetStorage(): DefaultPlayerPresetStorage =
    when (val value = asMap()[defaultPlayerPresetPayloadKey]) {
        null -> DefaultPlayerPresetStorage.Uninitialized
        is String -> when (val storage = DefaultPlayerPresetCodec.decode(value)) {
            is DefaultPlayerPresetStorage.Writable ->
                storage.copy(replacementEpoch = this[defaultPlayerPresetReplacementEpochKey] ?: 0L)
            else -> storage
        }
        else -> DefaultPlayerPresetStorage.ReadOnly(DefaultPlayerPresetStorage.Reason.MALFORMED)
    }

internal fun MutablePreferences.writeDefaultPlayerPresets(catalog: StoredDefaultPlayerPresets) {
    this[defaultPlayerPresetPayloadKey] = DefaultPlayerPresetCodec.encode(catalog).toString()
}

/** Both local initialization and historical backup import start with an empty catalog. */
internal fun legacyDefaultPlayerPresets(
    choice: ModernAppearanceChoice,
    appearance: ModernPlayerAppearance,
    hasSavedCustomization: Boolean
): StoredDefaultPlayerPresets {
    val identity = choice.configurationIdentity()
    val state = DefaultPlayerPresetState.empty().selectOrKeep(identity as? BuiltIn ?: defaultIdentity)
    if (!hasSavedCustomization && appearance == ModernAppearancePreset.DEFAULT.appearance()) {
        return StoredDefaultPlayerPresets(state)
    }
    // This path is only used when the catalog is absent or a historical archive replaces it.
    val migrated = state.create(MIGRATED_ID, MIGRATED_NAME, appearance, selectAfterSave = identity !is BuiltIn)
        as DefaultPlayerPresetResult.Success
    return StoredDefaultPlayerPresets(migrated.state, User(MIGRATED_ID))
}

private fun DefaultPlayerPresetState.selectOrKeep(identity: DefaultPlayerPresetIdentity): DefaultPlayerPresetState =
    (select(identity) as DefaultPlayerPresetResult.Success).state
