package io.github.rsgarrido.sazanami.ui.settings.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetWriteResult
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetConstraints
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerRegion
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetEditorCommit
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetEditorCommit.Operation
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetError
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal enum class DefaultPlayerEditorCategory { Layout, Visibility, Appearance }

internal const val EDITOR_SAMPLE_DURATION_MS = 214_000

internal sealed interface DefaultPlayerEditorTransaction {
    data object Idle : DefaultPlayerEditorTransaction
    data class Naming(val name: String = "", val failure: DefaultPlayerPresetWriteResult? = null) :
        DefaultPlayerEditorTransaction
    data class Committing(val request: DefaultPlayerPresetEditorCommit) : DefaultPlayerEditorTransaction
    data class Failed(val result: DefaultPlayerPresetWriteResult) : DefaultPlayerEditorTransaction
    data class Unconfirmed(val request: DefaultPlayerPresetEditorCommit) : DefaultPlayerEditorTransaction
    data object Succeeded : DefaultPlayerEditorTransaction
}

/**
 * Scope to one editor destination's ViewModelStore. Configuration recreation retains this owner.
 * The session is in memory and is discarded on process death.
 */
internal class DefaultPlayerEditorSession(
    initialDraft: DefaultPlayerEditorDraft,
    initialArrangement: DefaultPlayerEditorPreviewArrangement = DefaultPlayerEditorPreviewArrangement.Vertical,
    private val onCommit: (suspend (DefaultPlayerPresetEditorCommit) -> DefaultPlayerPresetWriteResult)? = null,
    private val commitScope: CoroutineScope? = null
) : ViewModel() {
    var draft by mutableStateOf<DefaultPlayerEditorDraft?>(initialDraft)
        private set
    var transaction by mutableStateOf<DefaultPlayerEditorTransaction>(DefaultPlayerEditorTransaction.Idle)
        private set
    var category by mutableStateOf(DefaultPlayerEditorCategory.Layout)
    var previewArrangement by mutableStateOf(initialArrangement)
    var preferredPreviewScale by mutableFloatStateOf(DEFAULT_COMPACT_EDITOR_PREVIEW_SCALE)
        private set
    var isResizingPreview by mutableStateOf(false)
    private var previewExpandedOverride by mutableStateOf<Boolean?>(null)
    private var expandedAppearanceGroups by mutableStateOf(emptySet<DefaultPlayerAppearanceGroup>())
    var isSamplePlaying by mutableStateOf(true)
        private set
    var samplePositionMs by mutableIntStateOf(74_000)
        private set

    val categoryBarScroll = ScrollState(0)
    val constrainedScroll = ScrollState(0)
    private val controlScrolls = DefaultPlayerEditorCategory.entries.associateWith { ScrollState(0) }

    val hasPersistenceActions: Boolean get() = onCommit != null
    val isCommitting: Boolean get() = transaction is DefaultPlayerEditorTransaction.Committing
    val canLeave: Boolean get() = !isCommitting && transaction != DefaultPlayerEditorTransaction.Succeeded
    val isDraftLocked: Boolean get() = !canLeave || transaction is DefaultPlayerEditorTransaction.Unconfirmed

    fun targetStatus(storage: DefaultPlayerPresetStorage?): DefaultPlayerEditorTargetStatus {
        val rejected = when (val current = transaction) {
            is DefaultPlayerEditorTransaction.Failed -> current.result
            is DefaultPlayerEditorTransaction.Naming -> current.failure
            else -> null
        }
        return rejected?.targetStatus()
            ?: draft?.targetStatus(storage)
            ?: DefaultPlayerEditorTargetStatus.SourceMissing
    }

    fun canStartCommit(storage: DefaultPlayerPresetStorage?): Boolean =
        hasPersistenceActions && draft != null &&
            (transaction == DefaultPlayerEditorTransaction.Idle || transaction is DefaultPlayerEditorTransaction.Failed) &&
            targetStatus(storage) == DefaultPlayerEditorTargetStatus.Ready

    fun apply(storage: DefaultPlayerPresetStorage?) {
        val current = draft ?: return
        if (current.canApply && current.isDirty && canStartCommit(storage)) {
            submit(current.commit(Operation.Apply))
        }
    }

    fun requestSaveAsNew(storage: DefaultPlayerPresetStorage?) {
        if (canStartCommit(storage)) transaction = DefaultPlayerEditorTransaction.Naming()
    }

    fun changeProposedName(name: String) {
        val naming = transaction as? DefaultPlayerEditorTransaction.Naming ?: return
        // Keep any authoritative source rejection until the user leaves this draft.
        transaction = naming.copy(name = name, failure = naming.failure?.takeIf { it.targetStatus() != null })
    }

    fun cancelSaveAsNew() {
        val naming = transaction as? DefaultPlayerEditorTransaction.Naming ?: return
        val failure = naming.failure?.takeIf { it.targetStatus() != null }
        transaction = if (failure == null) DefaultPlayerEditorTransaction.Idle
            else DefaultPlayerEditorTransaction.Failed(failure)
    }

    fun confirmSaveAsNew(storage: DefaultPlayerPresetStorage?) {
        val current = draft ?: return
        val naming = transaction as? DefaultPlayerEditorTransaction.Naming ?: return
        if (targetStatus(storage) != DefaultPlayerEditorTargetStatus.Ready) return
        val name = DefaultPlayerPresetConstraints.normalizedNameOrNull(naming.name)
        if (name == null) {
            val reason = if (naming.name.isBlank()) DefaultPlayerPresetError.BLANK_NAME
                else DefaultPlayerPresetError.NAME_TOO_LONG
            transaction = naming.copy(failure = DefaultPlayerPresetWriteResult.Rejected(reason))
            return
        }
        submit(current.commit(Operation.SaveAsNew(User(UUID.randomUUID().toString()), name)))
    }

    private fun submit(request: DefaultPlayerPresetEditorCommit) {
        val persist = onCommit ?: return
        // Set the guard before launching, so a second action cannot wait on recomposition.
        transaction = DefaultPlayerEditorTransaction.Committing(request)
        (commitScope ?: viewModelScope).launch {
            val result = try {
                persist(request)
            } catch (cancelled: CancellationException) {
                // DataStore may commit before the awaiting caller receives its result.
                transaction = DefaultPlayerEditorTransaction.Unconfirmed(request)
                throw cancelled
            }
            val operation = request.operation
            transaction = when {
                result is DefaultPlayerPresetWriteResult.Success -> DefaultPlayerEditorTransaction.Succeeded
                operation is Operation.SaveAsNew -> DefaultPlayerEditorTransaction.Naming(operation.name, result)
                else -> DefaultPlayerEditorTransaction.Failed(result)
            }
        }
    }

    /** Reconcile an interrupted write only when the authoritative catalog confirms its outcome. */
    fun reconcileCommit(storage: DefaultPlayerPresetStorage?) {
        val request = (transaction as? DefaultPlayerEditorTransaction.Unconfirmed)?.request ?: return
        val writable = storage as? DefaultPlayerPresetStorage.Writable ?: return
        if (writable.replacementEpoch != request.replacementEpoch) return
        val catalog = writable.catalog.state
        val id = when (val operation = request.operation) {
            Operation.Apply -> request.sourceId
            is Operation.SaveAsNew -> operation.id
        }
        // The fresh copy ID identifies this save even if a later operation selected another preset.
        val selectionConfirmed = request.operation is Operation.SaveAsNew || catalog.selectedIdentity == id
        if (selectionConfirmed && catalog.resolve(id)?.configuration == request.working) {
            transaction = DefaultPlayerEditorTransaction.Succeeded
        }
    }

    fun consumeSuccess(): Boolean {
        if (transaction != DefaultPlayerEditorTransaction.Succeeded || draft == null) return false
        draft = null
        return true
    }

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
        editDraft { it.editAppearance(transform) }
    }

    fun replaceLayout(request: DefaultPlayerLayoutRequest) {
        editDraft { it.replaceLayout(request) }
    }

    fun moveSection(section: DefaultPlayerSection, offset: Int) {
        editDraft { it.moveSection(section, offset) }
    }

    fun setArtworkPlacement(region: DefaultPlayerRegion) {
        editDraft { it.setArtworkPlacement(region) }
    }

    fun setElementVisible(element: DefaultPlayerElement, visible: Boolean) {
        editDraft { it.setElementVisible(element, visible) }
    }

    fun resetAppearance() {
        editDraft(DefaultPlayerEditorDraft::resetAppearance)
    }

    fun resetLayout() {
        editDraft(DefaultPlayerEditorDraft::resetLayout)
    }

    fun resetVisibility() {
        editDraft(DefaultPlayerEditorDraft::resetVisibility)
    }

    fun restoreOriginal() {
        editDraft(DefaultPlayerEditorDraft::restoreOriginal)
    }

    private inline fun editDraft(change: (DefaultPlayerEditorDraft) -> DefaultPlayerEditorDraft) {
        if (!isDraftLocked) {
            draft = draft?.let(change)
        }
    }

    fun toggleSamplePlayback() {
        isSamplePlaying = !isSamplePlaying
    }

    fun seekSample(positionMs: Int) {
        samplePositionMs = positionMs.coerceIn(0, EDITOR_SAMPLE_DURATION_MS)
    }

    fun abandon(): Boolean {
        if (!canLeave || draft == null) return false
        draft = null
        transaction = DefaultPlayerEditorTransaction.Idle
        return true
    }

    companion object {
        fun factory(
            draft: DefaultPlayerEditorDraft,
            initialArrangement: DefaultPlayerEditorPreviewArrangement = DefaultPlayerEditorPreviewArrangement.Vertical,
            onCommit: (suspend (DefaultPlayerPresetEditorCommit) -> DefaultPlayerPresetWriteResult)? = null
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { DefaultPlayerEditorSession(draft, initialArrangement, onCommit) }
        }
    }
}

private fun DefaultPlayerPresetWriteResult.targetStatus(): DefaultPlayerEditorTargetStatus? = when (this) {
    is DefaultPlayerPresetWriteResult.Rejected -> when (reason) {
        DefaultPlayerPresetError.CATALOG_REPLACED -> DefaultPlayerEditorTargetStatus.CatalogReplaced
        DefaultPlayerPresetError.UNKNOWN_PRESET -> DefaultPlayerEditorTargetStatus.SourceMissing
        DefaultPlayerPresetError.SOURCE_CHANGED -> DefaultPlayerEditorTargetStatus.SourceChanged
        else -> null
    }
    else -> null
}
