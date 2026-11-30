package io.github.rsgarrido.sazanami.ui.player.modern

import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutNormalization
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetConstraints
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.BuiltIn
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.player.customization.normalizeDefaultPlayerLayout
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetResult.Rejected
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetResult.Success
import java.util.Collections

/**
 * The saved custom collection and one committed selection. Every operation returns a new state
 * or a rejection. A caller can publish the result in one transaction, including editor saves
 * that also select the saved preset. Safe runtime application is a separate responsibility.
 */
class DefaultPlayerPresetState private constructor(
    customPresets: List<DefaultPlayerPreset.Custom>,
    val selectedIdentity: DefaultPlayerPresetIdentity
) {
    val customPresets: List<DefaultPlayerPreset.Custom> =
        Collections.unmodifiableList(customPresets.toList())

    fun resolve(identity: DefaultPlayerPresetIdentity): DefaultPlayerPreset? = when (identity) {
        is BuiltIn -> builtInPresets.firstOrNull { it.identity == identity }
        is User -> customPresets.firstOrNull { it.identity == identity }
        DefaultPlayerPresetIdentity.MyPlayer -> null
    }

    val selectedPreset: DefaultPlayerPreset
        get() = checkNotNull(resolve(selectedIdentity))

    fun select(identity: DefaultPlayerPresetIdentity): DefaultPlayerPresetResult = when {
        identity == selectedIdentity -> Success(this)
        resolve(identity) == null -> Rejected(DefaultPlayerPresetError.UNKNOWN_PRESET)
        else -> Success(DefaultPlayerPresetState(customPresets, identity))
    }

    fun create(
        id: String,
        name: String,
        appearance: ModernPlayerAppearance,
        layout: DefaultPlayerLayoutRequest = DefaultPlayerLayoutRequest(),
        selectAfterSave: Boolean = false
    ): DefaultPlayerPresetResult {
        val normalized = normalizeDefaultPlayerLayout(layout)
        if (!normalized.isSupportedSchema) {
            return Rejected(DefaultPlayerPresetError.UNSUPPORTED_LAYOUT_SCHEMA)
        }
        return insert(id, name, normalized.toSnapshot(appearance), selectAfterSave)
    }

    fun duplicate(
        source: DefaultPlayerPresetIdentity,
        newId: String,
        newName: String,
        selectAfterSave: Boolean = false
    ): DefaultPlayerPresetResult {
        val preset = resolve(source) ?: return Rejected(DefaultPlayerPresetError.UNKNOWN_PRESET)
        return insert(newId, newName, preset.configuration, selectAfterSave)
    }

    fun update(
        identity: DefaultPlayerPresetIdentity,
        appearance: ModernPlayerAppearance,
        layout: DefaultPlayerLayoutRequest,
        selectAfterSave: Boolean = false
    ): DefaultPlayerPresetResult = changeCustom(identity) { index, preset ->
        val normalized = normalizeDefaultPlayerLayout(layout)
        if (!normalized.isSupportedSchema) {
            return@changeCustom Rejected(DefaultPlayerPresetError.UNSUPPORTED_LAYOUT_SCHEMA)
        }
        val configuration = normalized.toSnapshot(appearance)
        if (configuration == preset.configuration) {
            return@changeCustom if (selectAfterSave) select(identity) else Success(this)
        }
        val selection = if (selectAfterSave) identity else selectedIdentity
        Success(replaceCustom(index, preset.copy(configuration = configuration), selection))
    }

    /** Called with the latest catalog after the repository has checked its replacement epoch. */
    internal fun commitEditor(request: DefaultPlayerPresetEditorCommit): DefaultPlayerPresetResult {
        val source = resolve(request.sourceId) ?: return Rejected(DefaultPlayerPresetError.UNKNOWN_PRESET)
        if (source.configuration != request.original) return Rejected(DefaultPlayerPresetError.SOURCE_CHANGED)

        val appearance = request.working.appearance
        val layout = request.working.layout.toRequest()
        return when (val operation = request.operation) {
            DefaultPlayerPresetEditorCommit.Operation.Apply -> {
                val update = update(source.identity, appearance, layout, selectAfterSave = true)
                if (update is Success && update.state.selectedPreset.configuration == source.configuration) {
                    Rejected(DefaultPlayerPresetError.NO_CHANGES)
                } else update
            }
            is DefaultPlayerPresetEditorCommit.Operation.SaveAsNew ->
                create(operation.id.id, operation.name, appearance, layout, selectAfterSave = true)
        }
    }

    fun rename(identity: DefaultPlayerPresetIdentity, name: String): DefaultPlayerPresetResult =
        changeCustom(identity) { index, preset ->
            nameError(name, except = preset.identity)?.let { return@changeCustom Rejected(it) }
            val trimmedName = name.trim()
            if (trimmedName == preset.name) return@changeCustom Success(this)
            Success(replaceCustom(index, preset.copy(name = trimmedName), selectedIdentity))
        }

    fun delete(identity: DefaultPlayerPresetIdentity): DefaultPlayerPresetResult =
        changeCustom(identity) { _, preset ->
            val selection = if (preset.identity == selectedIdentity) defaultIdentity else selectedIdentity
            Success(DefaultPlayerPresetState(customPresets - preset, selection))
        }

    private fun insert(
        id: String,
        name: String,
        configuration: DefaultPlayerConfigurationSnapshot,
        selectAfterSave: Boolean
    ): DefaultPlayerPresetResult {
        val identity = User.fromIdOrNull(id) ?: return Rejected(DefaultPlayerPresetError.INVALID_IDENTIFIER)
        if (resolve(identity) != null) return Rejected(DefaultPlayerPresetError.DUPLICATE_IDENTIFIER)
        nameError(name)?.let { return Rejected(it) }
        val preset = DefaultPlayerPreset.Custom(identity, name.trim(), configuration)
        val selection = if (selectAfterSave) identity else selectedIdentity
        return Success(DefaultPlayerPresetState(customPresets + preset, selection))
    }

    private fun nameError(name: String, except: User? = null): DefaultPlayerPresetError? =
        validatePresetName(name) { key ->
            customPresets.any {
                it.identity != except && DefaultPlayerPresetConstraints.nameComparisonKey(it.name) == key
            }
        }

    private inline fun changeCustom(
        identity: DefaultPlayerPresetIdentity,
        change: (Int, DefaultPlayerPreset.Custom) -> DefaultPlayerPresetResult
    ): DefaultPlayerPresetResult {
        if (identity is BuiltIn) return Rejected(DefaultPlayerPresetError.IMMUTABLE_PRESET)
        val index = customPresets.indexOfFirst { it.identity == identity }
        if (index == -1) return Rejected(DefaultPlayerPresetError.UNKNOWN_PRESET)
        return change(index, customPresets[index])
    }

    private fun replaceCustom(
        index: Int,
        preset: DefaultPlayerPreset.Custom,
        selection: DefaultPlayerPresetIdentity
    ): DefaultPlayerPresetState = DefaultPlayerPresetState(
        customPresets.toMutableList().apply { this[index] = preset }, selection
    )

    override fun equals(other: Any?): Boolean = other is DefaultPlayerPresetState &&
        selectedIdentity == other.selectedIdentity && customPresets == other.customPresets

    override fun hashCode(): Int = 31 * selectedIdentity.hashCode() + customPresets.hashCode()

    companion object {
        private val defaultIdentity = BuiltIn(DefaultPlayerBuiltInPreset.DEFAULT)

        val builtInPresets: List<DefaultPlayerPreset.BuiltIn> = Collections.unmodifiableList(
            DefaultPlayerBuiltInPreset.entries.map { DefaultPlayerPreset.BuiltIn(BuiltIn(it)) }
        )

        fun empty(): DefaultPlayerPresetState = DefaultPlayerPresetState(emptyList(), defaultIdentity)

        /**
         * Keep the first accepted record for each ID and comparison name, in input order.
         * The original decoded values remain with the caller. Legacy My Player migration is upstream.
         */
        fun recover(
            candidates: Iterable<DefaultPlayerPresetCandidate>,
            selectedIdentity: DefaultPlayerPresetIdentity?
        ): DefaultPlayerPresetRecovery {
            val accepted = mutableListOf<DefaultPlayerPreset.Custom>()
            val problems = mutableListOf<DefaultPlayerPresetRecovery.Problem>()
            val ids = mutableSetOf<User>()
            val names = mutableSetOf<String>()
            candidates.forEachIndexed { index, candidate ->
                val id = candidate.identity as? User
                if (id == null) {
                    val reason = if (candidate.identity is BuiltIn) DefaultPlayerPresetError.IMMUTABLE_PRESET
                    else DefaultPlayerPresetError.INVALID_IDENTIFIER
                    problems += DefaultPlayerPresetRecovery.Problem(index, reason)
                    return@forEachIndexed
                }
                val error = if (id in ids) DefaultPlayerPresetError.DUPLICATE_IDENTIFIER
                else validatePresetName(candidate.name) { it in names }
                if (error != null) {
                    problems += DefaultPlayerPresetRecovery.Problem(index, error)
                    return@forEachIndexed
                }
                val normalized = normalizeDefaultPlayerLayout(candidate.layout)
                if (!normalized.isSupportedSchema) {
                    problems += DefaultPlayerPresetRecovery.Problem(
                        index, DefaultPlayerPresetError.UNSUPPORTED_LAYOUT_SCHEMA
                    )
                }
                val name = candidate.name.trim()
                accepted += DefaultPlayerPreset.Custom(id, name, normalized.toSnapshot(candidate.appearance))
                ids += id
                names += DefaultPlayerPresetConstraints.nameComparisonKey(name)
            }

            val resolvedIdentity = when (selectedIdentity) {
                is BuiltIn -> selectedIdentity
                is User -> selectedIdentity.takeIf { it in ids }
                else -> null
            }
            return DefaultPlayerPresetRecovery(
                DefaultPlayerPresetState(accepted, resolvedIdentity ?: defaultIdentity),
                problems.toList(),
                selectionFellBack = resolvedIdentity == null
            )
        }
    }
}

private inline fun validatePresetName(name: String, isTaken: (String) -> Boolean): DefaultPlayerPresetError? =
    when {
        name.isBlank() -> DefaultPlayerPresetError.BLANK_NAME
        DefaultPlayerPresetConstraints.normalizedNameOrNull(name) == null -> DefaultPlayerPresetError.NAME_TOO_LONG
        isTaken(DefaultPlayerPresetConstraints.nameComparisonKey(name)) -> DefaultPlayerPresetError.DUPLICATE_NAME
        else -> null
    }

private fun DefaultPlayerLayoutNormalization.toSnapshot(
    appearance: ModernPlayerAppearance
): DefaultPlayerConfigurationSnapshot {
    val color = sanitizeModernSolidColorArgb(appearance.background.solidColorArgb)
    val normalizedAppearance = if (appearance.background.solidColorArgb == color) {
        appearance
    } else {
        appearance.copy(background = appearance.background.copy(solidColorArgb = color))
    }
    return DefaultPlayerConfigurationSnapshot(normalizedAppearance, configuration)
}
