package io.github.rsgarrido.sazanami.data.preferences

import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.BuiltIn
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSectionRequest
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetCandidate
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetState
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/** The slot is retained for legacy appearance projection and schema-19 archive compatibility. */
internal data class StoredDefaultPlayerPresets(
    val state: DefaultPlayerPresetState,
    val legacySlot: User? = null
) {
    fun withState(updated: DefaultPlayerPresetState): StoredDefaultPlayerPresets = copy(
        state = updated,
        legacySlot = (updated.selectedIdentity as? User) ?: legacySlot?.takeIf { updated.resolve(it) != null }
    )
}

internal sealed interface DefaultPlayerPresetStorage {
    data object Uninitialized : DefaultPlayerPresetStorage
    data class Writable(
        val catalog: StoredDefaultPlayerPresets,
        val recoveredSelection: Boolean = false,
        val replacementEpoch: Long = 0
    ) : DefaultPlayerPresetStorage
    data class ReadOnly(
        val reason: Reason,
        val safeState: DefaultPlayerPresetState? = null,
        val formatVersion: Int? = null
    ) : DefaultPlayerPresetStorage
    data class ReadFailed(val cause: java.io.IOException) : DefaultPlayerPresetStorage

    enum class Reason { MALFORMED, UNSUPPORTED_FORMAT, LOSSY_RECOVERY }
}

/** The same versioned JSON object is used in DataStore and inside the backup preference payload. */
internal object DefaultPlayerPresetCodec {
    const val FORMAT_VERSION = 1
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val fields = setOf("formatVersion", "customPresets", "selected", "legacySlotId")

    fun encode(catalog: StoredDefaultPlayerPresets): JsonObject = buildJsonObject {
        put("formatVersion", FORMAT_VERSION)
        put("customPresets", JsonArray(catalog.state.customPresets.map { preset ->
            json.encodeToJsonElement(PresetRecord(
                preset.identity.id, preset.name, PresetAppearanceRecord.from(preset.configuration.appearance),
                PresetLayoutRecord.from(preset.configuration.layout.toRequest())
            ))
        }))
        put("selected", encodeIdentity(catalog.state.selectedIdentity))
        catalog.legacySlot?.let { put("legacySlotId", it.id) }
    }

    fun decode(raw: String?): DefaultPlayerPresetStorage {
        if (raw == null) return DefaultPlayerPresetStorage.Uninitialized
        val value = try {
            json.parseToJsonElement(raw)
        } catch (_: SerializationException) {
            return malformed()
        }
        return decode(value)
    }

    fun decode(value: JsonElement): DefaultPlayerPresetStorage {
        val root = value as? JsonObject ?: return malformed()
        val version = (root["formatVersion"] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
            ?: return malformed()
        if (version != FORMAT_VERSION) {
            return DefaultPlayerPresetStorage.ReadOnly(
                DefaultPlayerPresetStorage.Reason.UNSUPPORTED_FORMAT, formatVersion = version
            )
        }
        val records = root["customPresets"] as? JsonArray ?: return malformed()
        val selectedValue = root["selected"]
        val selected = decodeIdentity(selectedValue)
        val slotValue = root["legacySlotId"]
        val slot = User.fromIdOrNull((slotValue as? JsonPrimitive)?.takeIf { it.isString }?.content)
        val candidates = records.map { decodeRecord(it) }
        val recovered = DefaultPlayerPresetState.recover(candidates, selected)
        val catalog = StoredDefaultPlayerPresets(recovered.state, slot).withState(recovered.state)
        val canonical = encode(catalog).getValue("customPresets") as JsonArray
        // Filling omitted optional appearance fields is safe. Unknown values, unknown fields, and
        // any canonicalization that would otherwise replace supplied record data are read-only.
        val lossy = root.keys.any { it !in fields } || recovered.problems.isNotEmpty() ||
            (selectedValue != null && selectedValue != JsonNull && selected == null) ||
            (slotValue != null && (slot == null || recovered.state.resolve(slot) == null ||
                selected is User && recovered.state.resolve(selected) != null && slot != selected)) ||
            records.size != canonical.size || records.indices.any { !preservesRecord(records[it], canonical[it]) }
        return if (lossy) DefaultPlayerPresetStorage.ReadOnly(
            DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY, recovered.state
        ) else DefaultPlayerPresetStorage.Writable(catalog, recovered.selectionFellBack)
    }

    private fun decodeRecord(value: JsonElement): DefaultPlayerPresetCandidate {
        val record = try {
            json.decodeFromJsonElement<PresetRecord>(value)
        } catch (_: SerializationException) {
            null
        }
        return DefaultPlayerPresetCandidate(
            User.fromIdOrNull(record?.id), record?.name.orEmpty(),
            record?.appearance?.toAppearance() ?: ModernPlayerAppearance.Default,
            record?.layout?.toRequest() ?: DefaultPlayerLayoutRequest()
        )
    }

    private fun preservesRecord(original: JsonElement, normalized: JsonElement): Boolean {
        if (original !is JsonObject || normalized !is JsonObject || original.keys != normalized.keys) return false
        return original.all { (key, value) ->
            if (key == "appearance" && value is JsonObject) {
                val normalizedAppearance = normalized.getValue(key) as JsonObject
                value.all { (field, supplied) -> normalizedAppearance[field] == supplied }
            } else normalized[key] == value
        }
    }

    private fun encodeIdentity(identity: DefaultPlayerPresetIdentity): JsonObject = buildJsonObject {
        when (identity) {
            is BuiltIn -> {
                put("kind", "builtin")
                put("id", identity.preset.id)
            }
            is User -> {
                put("kind", "custom")
                put("id", identity.id)
            }
            DefaultPlayerPresetIdentity.MyPlayer -> error("Legacy identity cannot be persisted in a unified catalog")
        }
    }

    private fun decodeIdentity(value: JsonElement?): DefaultPlayerPresetIdentity? {
        val record = value as? JsonObject ?: return null
        if (record.keys != setOf("kind", "id")) return null
        val id = (record["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
        return when (record["kind"]) {
            JsonPrimitive("builtin") -> DefaultPlayerBuiltInPreset.fromId(id)?.let(::BuiltIn)
            JsonPrimitive("custom") -> User.fromIdOrNull(id)
            else -> null
        }
    }

    private fun malformed() = DefaultPlayerPresetStorage.ReadOnly(DefaultPlayerPresetStorage.Reason.MALFORMED)
}

@Serializable
private data class PresetRecord(
    val id: String,
    val name: String,
    val appearance: PresetAppearanceRecord,
    val layout: PresetLayoutRecord
)

@Serializable
private data class PresetLayoutRecord(
    val schemaVersion: Int,
    val sections: List<PresetSectionRecord> = emptyList(),
    val hiddenElementIds: List<String> = emptyList()
) {
    fun toRequest() = DefaultPlayerLayoutRequest(
        schemaVersion, sections.map { DefaultPlayerSectionRequest(it.sectionId, it.regionId) }, hiddenElementIds
    )

    companion object {
        fun from(request: DefaultPlayerLayoutRequest) = PresetLayoutRecord(
            request.schemaVersion,
            request.sections.map { PresetSectionRecord(it.sectionId, it.regionId) },
            request.hiddenElementIds
        )
    }
}

@Serializable
private data class PresetSectionRecord(val sectionId: String, val regionId: String? = null)
