package io.github.rsgarrido.sazanami.data.backup

import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetCodec
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.data.preferences.StoredDefaultPlayerPresets
import io.github.rsgarrido.sazanami.data.preferences.legacyDefaultPlayerPresets
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearanceChoice
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement

/** Keeps a missing historical field distinct from a supplied but invalid JSON value, even null. */
@Serializable(with = BackupDefaultPlayerPresetsSerializer::class)
sealed interface BackupDefaultPlayerPresets {
    data object Absent : BackupDefaultPlayerPresets
    data class Present(val payload: JsonElement) : BackupDefaultPlayerPresets
}

internal object BackupDefaultPlayerPresetsSerializer : KSerializer<BackupDefaultPlayerPresets> {
    private val payloadSerializer = JsonElement.serializer()
    override val descriptor = payloadSerializer.descriptor

    override fun deserialize(decoder: Decoder): BackupDefaultPlayerPresets =
        BackupDefaultPlayerPresets.Present(decoder.decodeSerializableValue(payloadSerializer))

    override fun serialize(encoder: Encoder, value: BackupDefaultPlayerPresets) {
        check(value is BackupDefaultPlayerPresets.Present) { "An absent preset payload must be omitted" }
        encoder.encodeSerializableValue(payloadSerializer, value.payload)
    }
}

internal fun BackupPreferences.requirePresetCatalog(allowLegacy: Boolean): StoredDefaultPlayerPresets =
    when (val field = defaultPlayerPresets) {
        BackupDefaultPlayerPresets.Absent -> {
            require(allowLegacy) { "The backup is missing its Default Player preset catalog." }
            legacyDefaultPlayerPresets(
                ModernAppearanceChoice.fromStorageValue(modernActiveAppearanceChoice),
                toMyPlayerAppearance(),
                // Older exporters populated defaults and historical migrations supplied MY_PLAYER.
                hasSavedCustomization = false
            )
        }
        is BackupDefaultPlayerPresets.Present -> {
            val storage = DefaultPlayerPresetCodec.decode(field.payload)
            require(storage is DefaultPlayerPresetStorage.Writable) {
                "The backup's Default Player preset catalog cannot be restored losslessly."
            }
            storage.catalog
        }
    }

internal fun BackupPreferences.withPresetCatalogForExport(allowLegacy: Boolean): BackupPreferences = copy(
    defaultPlayerPresets = BackupDefaultPlayerPresets.Present(
        DefaultPlayerPresetCodec.encode(requirePresetCatalog(allowLegacy))
    )
)
