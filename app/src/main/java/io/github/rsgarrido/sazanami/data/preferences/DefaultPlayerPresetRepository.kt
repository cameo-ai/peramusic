package io.github.rsgarrido.sazanami.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetConstraints
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.BuiltIn
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPreset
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
private val defaultIdentity = BuiltIn(DefaultPlayerBuiltInPreset.DEFAULT)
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
            is DefaultPlayerPresetStorage.Writable -> DefaultPlayerPresetWriteResult.Success(storage.catalog.state)
            else -> DefaultPlayerPresetWriteResult.Blocked(storage)
        }
    }

    suspend fun create(
        id: String, name: String, appearance: ModernPlayerAppearance,
        layout: DefaultPlayerLayoutRequest, selectAfterSave: Boolean = false
    ) = mutate { it.create(id, name, appearance, layout, selectAfterSave) }

    suspend fun select(identity: DefaultPlayerPresetIdentity) = mutate { it.select(identity) }

    suspend fun update(
        identity: DefaultPlayerPresetIdentity, appearance: ModernPlayerAppearance,
        layout: DefaultPlayerLayoutRequest, selectAfterSave: Boolean = false
    ) = mutate { it.update(identity, appearance, layout, selectAfterSave) }

    suspend fun rename(identity: DefaultPlayerPresetIdentity, name: String) = mutate { it.rename(identity, name) }

    suspend fun duplicate(source: DefaultPlayerPresetIdentity, id: String, name: String) =
        mutate { it.duplicate(source, id, name) }

    suspend fun delete(identity: DefaultPlayerPresetIdentity) = mutate { it.delete(identity) }

    private suspend fun mutate(operation: (DefaultPlayerPresetState) -> DefaultPlayerPresetResult) =
        transaction { preferences, storage ->
            if (storage !is DefaultPlayerPresetStorage.Writable) {
                return@transaction DefaultPlayerPresetWriteResult.Blocked(storage)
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

internal fun Preferences.readDefaultPlayerPresetStorage(): DefaultPlayerPresetStorage =
    when (val value = asMap()[defaultPlayerPresetPayloadKey]) {
        null -> DefaultPlayerPresetStorage.Uninitialized
        is String -> DefaultPlayerPresetCodec.decode(value)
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
    val catalog = StoredDefaultPlayerPresets(state)
    return catalog.saveLegacyAppearance(appearance)
        .let { if (identity is BuiltIn) it.withState(it.state.selectOrKeep(identity)) else it }
}

/**
 * Keep already-initialized catalogs coherent with explicit edits made through legacy Settings.
 * The link identifies which custom snapshot backs its single editable slot.
 */
internal fun MutablePreferences.syncLegacyDefaultPlayerPresets(appearanceChanged: Boolean) {
    val stored = readDefaultPlayerPresetStorage() as? DefaultPlayerPresetStorage.Writable ?: return
    val old = stored.catalog
    val choice = legacyDefaultPlayerChoice().configurationIdentity()
    val updated = when {
        choice is BuiltIn -> old.withState(old.state.selectOrKeep(choice))
        appearanceChanged && (old.legacySlot != null || hasLegacyDefaultPlayerAppearance()) ->
            old.saveLegacyAppearance(readLegacyDefaultPlayerAppearance())
        else -> old.withState(old.state.selectOrKeep(old.legacySlot ?: defaultIdentity))
    }
    if (updated != old) writeDefaultPlayerPresets(updated)
}

private fun StoredDefaultPlayerPresets.saveLegacyAppearance(
    appearance: ModernPlayerAppearance
): StoredDefaultPlayerPresets {
    val target = legacySlot?.let { state.resolve(it) as? DefaultPlayerPreset.Custom }
    if (target != null) {
        val result = state.update(target.identity, appearance, target.configuration.layout.toRequest(), selectAfterSave = true)
        return withState((result as DefaultPlayerPresetResult.Success).state)
    }
    val ids = state.customPresets.mapTo(mutableSetOf()) { it.identity.id }
    val names = state.customPresets.mapTo(mutableSetOf()) { DefaultPlayerPresetConstraints.nameComparisonKey(it.name) }
    val id = legacySlotValue(MIGRATED_ID, ids::contains) { suffix -> "$MIGRATED_ID-$suffix" }
    val name = legacySlotValue(MIGRATED_NAME, { DefaultPlayerPresetConstraints.nameComparisonKey(it) in names }) {
        suffix -> "$MIGRATED_NAME ($suffix)"
    }
    val result = state.create(id, name, appearance, selectAfterSave = true)
    return withState((result as DefaultPlayerPresetResult.Success).state)
}

private fun legacySlotValue(
    base: String, isUsed: (String) -> Boolean, withSuffix: (Int) -> String
): String {
    if (!isUsed(base)) return base
    return generateSequence(2) { it + 1 }.map(withSuffix).first { !isUsed(it) }
}

private fun DefaultPlayerPresetState.selectOrKeep(identity: DefaultPlayerPresetIdentity): DefaultPlayerPresetState =
    (select(identity) as DefaultPlayerPresetResult.Success).state
