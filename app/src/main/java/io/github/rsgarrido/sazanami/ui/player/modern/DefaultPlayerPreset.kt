package io.github.rsgarrido.sazanami.ui.player.modern

import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity

/** Preset metadata stays outside the configuration passed to the runtime. */
sealed interface DefaultPlayerPreset {
    val identity: DefaultPlayerPresetIdentity
    val configuration: DefaultPlayerConfigurationSnapshot

    @ConsistentCopyVisibility
    data class BuiltIn internal constructor(
        override val identity: DefaultPlayerPresetIdentity.BuiltIn
    ) : DefaultPlayerPreset {
        override val configuration = identity.preset.configurationSnapshot()
    }

    @ConsistentCopyVisibility
    data class Custom internal constructor(
        override val identity: DefaultPlayerPresetIdentity.User,
        val name: String,
        override val configuration: DefaultPlayerConfigurationSnapshot
    ) : DefaultPlayerPreset
}

sealed interface DefaultPlayerPresetResult {
    data class Success(val state: DefaultPlayerPresetState) : DefaultPlayerPresetResult
    data class Rejected(val reason: DefaultPlayerPresetError) : DefaultPlayerPresetResult
}

/** A complete immutable editor submission, including the baseline that must still be current. */
internal data class DefaultPlayerPresetEditorCommit(
    val sourceId: DefaultPlayerPresetIdentity,
    val original: DefaultPlayerConfigurationSnapshot,
    val replacementEpoch: Long,
    val working: DefaultPlayerConfigurationSnapshot,
    val operation: Operation
) {
    sealed interface Operation {
        data object Apply : Operation
        data class SaveAsNew(val id: DefaultPlayerPresetIdentity.User, val name: String) : Operation
    }
}

enum class DefaultPlayerPresetError {
    INVALID_IDENTIFIER,
    DUPLICATE_IDENTIFIER,
    BLANK_NAME,
    NAME_TOO_LONG,
    DUPLICATE_NAME,
    UNKNOWN_PRESET,
    IMMUTABLE_PRESET,
    UNSUPPORTED_LAYOUT_SCHEMA,
    CATALOG_REPLACED,
    SOURCE_CHANGED,
    NO_CHANGES
}

/** Decoded values for recovery. An invalid or unknown identity is represented by null. */
data class DefaultPlayerPresetCandidate(
    val identity: DefaultPlayerPresetIdentity?,
    val name: String,
    val appearance: ModernPlayerAppearance,
    val layout: DefaultPlayerLayoutRequest
)

/**
 * Safe interpretation of decoded state. The caller retains the original source for any repairs.
 * Problems identify rejected records, except UNSUPPORTED_LAYOUT_SCHEMA, which keeps the record
 * with a legacy layout for interpretation.
 */
data class DefaultPlayerPresetRecovery(
    val state: DefaultPlayerPresetState,
    val problems: List<Problem>,
    val selectionFellBack: Boolean
) {
    data class Problem(val recordIndex: Int, val reason: DefaultPlayerPresetError)
}
