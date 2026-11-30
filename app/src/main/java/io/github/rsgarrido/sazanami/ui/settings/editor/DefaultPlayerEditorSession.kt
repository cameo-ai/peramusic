package io.github.rsgarrido.sazanami.ui.settings.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerRegion
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance

internal enum class DefaultPlayerEditorCategory { Layout, Visibility, Appearance }

internal const val EDITOR_SAMPLE_DURATION_MS = 214_000

/**
 * Scope to one editor destination's ViewModelStore. Configuration recreation retains this owner.
 * The session is in memory and is discarded on process death.
 */
internal class DefaultPlayerEditorSession(initialDraft: DefaultPlayerEditorDraft) : ViewModel() {
    var draft by mutableStateOf<DefaultPlayerEditorDraft?>(initialDraft)
        private set
    var category by mutableStateOf(DefaultPlayerEditorCategory.Layout)
    var previewArrangement by mutableStateOf(DefaultPlayerEditorPreviewArrangement.Vertical)
    var preferredPreviewScale by mutableFloatStateOf(DEFAULT_COMPACT_EDITOR_PREVIEW_SCALE)
        private set
    var isResizingPreview by mutableStateOf(false)
    private var previewExpandedOverride by mutableStateOf<Boolean?>(null)
    private var expandedAppearanceGroups by mutableStateOf(emptySet<DefaultPlayerAppearanceGroup>())
    var isSamplePlaying by mutableStateOf(true)
        private set
    var samplePositionMs by mutableStateOf(74_000)
        private set

    val categoryBarScroll = ScrollState(0)
    val constrainedScroll = ScrollState(0)
    private val controlScrolls = DefaultPlayerEditorCategory.entries.associateWith { ScrollState(0) }

    fun controlScroll(category: DefaultPlayerEditorCategory): ScrollState = controlScrolls.getValue(category)

    fun isAppearanceGroupExpanded(group: DefaultPlayerAppearanceGroup): Boolean = group in expandedAppearanceGroups

    fun toggleAppearanceGroup(group: DefaultPlayerAppearanceGroup) {
        expandedAppearanceGroups = if (group in expandedAppearanceGroups) {
            expandedAppearanceGroups - group
        } else {
            expandedAppearanceGroups + group
        }
    }

    fun isPreviewExpanded(shell: DefaultPlayerEditorShell): Boolean =
        shell == DefaultPlayerEditorShell.Expanded ||
            (previewExpandedOverride ?: (shell == DefaultPlayerEditorShell.Compact))

    fun togglePreview(shell: DefaultPlayerEditorShell) {
        if (shell != DefaultPlayerEditorShell.Expanded) {
            previewExpandedOverride = !isPreviewExpanded(shell)
        }
    }

    fun resizePreview(scale: Float, range: ClosedFloatingPointRange<Float>): Boolean {
        if (!scale.isFinite()) return false
        val next = scale.coerceIn(range)
        // A request that hits the current limit should preserve any temporarily clamped preference.
        if (next == preferredPreviewScale.coerceIn(range)) return false
        preferredPreviewScale = next
        return true
    }

    fun editAppearance(transform: (ModernPlayerAppearance) -> ModernPlayerAppearance) {
        draft = draft?.editAppearance(transform)
    }

    fun replaceLayout(request: DefaultPlayerLayoutRequest) {
        draft = draft?.replaceLayout(request)
    }

    fun moveSection(section: DefaultPlayerSection, offset: Int) {
        draft = draft?.moveSection(section, offset)
    }

    fun setArtworkPlacement(region: DefaultPlayerRegion) {
        draft = draft?.setArtworkPlacement(region)
    }

    fun setElementVisible(element: DefaultPlayerElement, visible: Boolean) {
        draft = draft?.setElementVisible(element, visible)
    }

    fun resetAppearance() {
        draft = draft?.resetAppearance()
    }

    fun resetLayout() {
        draft = draft?.resetLayout()
    }

    fun resetVisibility() {
        draft = draft?.resetVisibility()
    }

    fun restoreOriginal() {
        draft = draft?.restoreOriginal()
    }

    fun toggleSamplePlayback() {
        isSamplePlaying = !isSamplePlaying
    }

    fun seekSample(positionMs: Int) {
        samplePositionMs = positionMs.coerceIn(0, EDITOR_SAMPLE_DURATION_MS)
    }

    fun abandon() {
        draft = null
    }

    companion object {
        fun factory(draft: DefaultPlayerEditorDraft): ViewModelProvider.Factory = viewModelFactory {
            initializer { DefaultPlayerEditorSession(draft) }
        }
    }
}
