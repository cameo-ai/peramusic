package io.github.rsgarrido.sazanami.ui.settings.editor

import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutConfiguration
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerRegion
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerVisibilityRule
import io.github.rsgarrido.sazanami.player.customization.normalizeDefaultPlayerLayout
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerConfigurationSnapshot
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPreset
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetEditorCommit
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkPresentation
import io.github.rsgarrido.sazanami.ui.player.modern.normalizedColors
import io.github.rsgarrido.sazanami.ui.player.modern.withArtworkFirst

/** Detached from storage and playback. The repository rechecks the epoch and baseline at commit. */
internal class DefaultPlayerEditorDraft private constructor(
    val sourceId: DefaultPlayerPresetIdentity,
    val sourceName: String,
    val replacementEpoch: Long,
    val original: DefaultPlayerConfigurationSnapshot,
    val working: DefaultPlayerConfigurationSnapshot
) {
    val isDirty: Boolean get() = working != original
    val canApply: Boolean get() = sourceId is DefaultPlayerPresetIdentity.User

    fun commit(operation: DefaultPlayerPresetEditorCommit.Operation): DefaultPlayerPresetEditorCommit =
        DefaultPlayerPresetEditorCommit(sourceId, original, replacementEpoch, working, operation)

    fun editAppearance(transform: (ModernPlayerAppearance) -> ModernPlayerAppearance): DefaultPlayerEditorDraft {
        return withWorking(working.copy(appearance = transform(working.appearance).normalizedColors()))
    }

    /** An unsupported schema leaves the draft intact. Supported requests reuse protected-element normalization. */
    fun replaceLayout(request: DefaultPlayerLayoutRequest): DefaultPlayerEditorDraft =
        replaceLayout(request, preserveArtworkSlot = working.hasLockedArtwork)

    private fun replaceLayout(request: DefaultPlayerLayoutRequest, preserveArtworkSlot: Boolean): DefaultPlayerEditorDraft {
        val normalized = normalizeDefaultPlayerLayout(request)
        if (!normalized.isSupportedSchema || preserveArtworkSlot &&
            normalized.configuration.sections.indexOfFirst { it.section == DefaultPlayerSection.ARTWORK } !=
            working.layout.sections.indexOfFirst { it.section == DefaultPlayerSection.ARTWORK }) return this
        return withWorking(working.copy(layout = normalized.configuration))
    }

    fun moveSection(section: DefaultPlayerSection, offset: Int): DefaultPlayerEditorDraft {
        val request = working.layout.toRequest()
        val artworkId = DefaultPlayerSection.ARTWORK.id
        val locked = working.hasLockedArtwork
        if (locked && section == DefaultPlayerSection.ARTWORK) return this
        val movable = if (locked) request.sections.filterNot { it.sectionId == artworkId } else request.sections
        val from = movable.indexOfFirst { it.sectionId == section.id }
        val to = from + offset
        if (offset == 0 || from !in movable.indices || to !in movable.indices) return this
        val reordered = movable.toMutableList().apply { add(to, removeAt(from)) }
        if (locked) {
            val slot = request.sections.indexOfFirst { it.sectionId == artworkId }
            reordered.add(slot, request.sections[slot])
        }
        return replaceLayout(request.copy(sections = reordered))
    }

    fun setArtworkPlacement(region: DefaultPlayerRegion): DefaultPlayerEditorDraft {
        if (!DefaultPlayerSection.ARTWORK.acceptsIntentRegion(region)) return this
        val request = working.layout.toRequest()
        return replaceLayout(request.copy(sections = request.sections.map {
            if (it.sectionId == DefaultPlayerSection.ARTWORK.id) it.copy(regionId = region.id) else it
        }))
    }

    fun setElementVisible(element: DefaultPlayerElement, visible: Boolean): DefaultPlayerEditorDraft {
        if (element == DefaultPlayerElement.AUDIO_QUALITY) {
            return editAppearance { it.copy(layout = it.layout.copy(showAudioQualityBadge = visible)) }
        }
        if (element.visibilityRule != DefaultPlayerVisibilityRule.OPTIONAL) return this
        val request = working.layout.toRequest()
        val hidden = if (visible) request.hiddenElementIds - element.id else request.hiddenElementIds + element.id
        return replaceLayout(request.copy(hiddenElementIds = hidden))
    }

    fun resetAppearance(): DefaultPlayerEditorDraft = editAppearance { current ->
        val defaults = ModernPlayerAppearance.Default
        defaults.copy(layout = defaults.layout.copy(showAudioQualityBadge = current.layout.showAudioQualityBadge))
    }

    fun resetLayout(): DefaultPlayerEditorDraft = replaceLayout(working.layout.toRequest().copy(
        sections = DefaultPlayerLayoutConfiguration.legacyEquivalent().toRequest().sections
    ), preserveArtworkSlot = false)

    fun resetVisibility(): DefaultPlayerEditorDraft = replaceLayout(working.layout.toRequest().copy(
        hiddenElementIds = DefaultPlayerLayoutConfiguration.legacyEquivalent().toRequest().hiddenElementIds
    )).setElementVisible(DefaultPlayerElement.AUDIO_QUALITY, ModernPlayerAppearance.Default.layout.showAudioQualityBadge)

    fun restoreOriginal(): DefaultPlayerEditorDraft = withWorking(original)

    fun targetStatus(storage: DefaultPlayerPresetStorage?): DefaultPlayerEditorTargetStatus {
        if (storage !is DefaultPlayerPresetStorage.Writable) return DefaultPlayerEditorTargetStatus.StorageUnavailable
        if (storage.replacementEpoch != replacementEpoch) return DefaultPlayerEditorTargetStatus.CatalogReplaced
        val latest = storage.catalog.state.resolve(sourceId) ?: return DefaultPlayerEditorTargetStatus.SourceMissing
        return if (latest.configuration == original) DefaultPlayerEditorTargetStatus.Ready
        else DefaultPlayerEditorTargetStatus.SourceChanged
    }

    fun displayName(storage: DefaultPlayerPresetStorage?): String {
        val latestName = (storage as? DefaultPlayerPresetStorage.Writable)
            ?.takeIf { it.replacementEpoch == replacementEpoch }
            ?.catalog?.state?.resolve(sourceId) as? DefaultPlayerPreset.Custom
        return latestName?.name ?: sourceName
    }

    private fun withWorking(snapshot: DefaultPlayerConfigurationSnapshot): DefaultPlayerEditorDraft =
        if (snapshot == working) this
        else DefaultPlayerEditorDraft(sourceId, sourceName, replacementEpoch, original, snapshot)

    companion object {
        fun open(preset: DefaultPlayerPreset, name: String, replacementEpoch: Long): DefaultPlayerEditorDraft =
            DefaultPlayerEditorDraft(preset.identity, name, replacementEpoch, preset.configuration, preset.configuration)
    }
}

internal val DefaultPlayerConfigurationSnapshot.hasLockedArtwork: Boolean
    get() = appearance.artwork.presentation == ModernArtworkPresentation.IMMERSIVE

internal fun DefaultPlayerConfigurationSnapshot.editorSectionOrder() =
    if (hasLockedArtwork) layout.sections.withArtworkFirst() else layout.sections

internal enum class DefaultPlayerEditorTargetStatus {
    Ready, StorageUnavailable, CatalogReplaced, SourceMissing, SourceChanged
}
