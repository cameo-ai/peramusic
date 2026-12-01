package io.github.rsgarrido.sazanami.ui.settings.editor

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.ui.AppShellTypography
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerConfigurationSnapshot
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetEditorCommit.Operation
import io.github.rsgarrido.sazanami.ui.readableContentWidth
import io.github.rsgarrido.sazanami.ui.settings.DefaultPlayerPresetNameDialog
import io.github.rsgarrido.sazanami.ui.settings.errorMessageRes

internal enum class DefaultPlayerEditorShell { Compact, Expanded, Constrained }

internal fun resolveDefaultPlayerEditorShell(width: Dp, height: Dp, fontScale: Float): DefaultPlayerEditorShell {
    val extraTextScale = (fontScale - 1f).coerceAtLeast(0f)
    return when {
        width >= 840.dp + 120.dp * extraTextScale && height >= 460.dp + 100.dp * extraTextScale ->
            DefaultPlayerEditorShell.Expanded
        height >= 640.dp + 140.dp * extraTextScale -> DefaultPlayerEditorShell.Compact
        else -> DefaultPlayerEditorShell.Constrained
    }
}

/**
 * Isolated editor destination. Its host owns navigation and must keep it outside the live player's
 * global pointer observer.
 */
@Composable
internal fun DefaultPlayerEditor(
    session: DefaultPlayerEditorSession,
    storage: DefaultPlayerPresetStorage?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draft = session.draft ?: return
    val transaction = session.transaction
    val unconfirmed = transaction is DefaultPlayerEditorTransaction.Unconfirmed
    val isCommitting = session.isCommitting
    val targetStatus = session.targetStatus(storage)
    val submittedCopy = (transaction as? DefaultPlayerEditorTransaction.Committing)?.request?.operation as? Operation.SaveAsNew
    val naming = transaction as? DefaultPlayerEditorTransaction.Naming
    val latestOnClose by rememberUpdatedState(onClose)
    LaunchedEffect(session, transaction, storage) {
        session.reconcileCommit(storage)
        if (session.consumeSuccess()) latestOnClose()
    }
    val pageViewport = remember(session) { DefaultPlayerEditorScrollViewport(session.constrainedScroll) }
    val preview = remember(session) {
        movableContentOf { working: DefaultPlayerConfigurationSnapshot, shell: DefaultPlayerEditorShell,
                           placement: Modifier, canvasHeight: Dp? ->
            DefaultPlayerEditorPreview(session, working, shell, placement, canvasHeight)
        }
    }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    fun close() {
        if (session.abandon()) onClose()
    }
    fun requestClose() {
        if (!session.canLeave) return
        when {
            session.transaction is DefaultPlayerEditorTransaction.Naming -> session.cancelSaveAsNew()
            session.draft?.isDirty == true -> confirmDiscard = true
            else -> close()
        }
    }

    if (!LocalInspectionMode.current) BackHandler(onBack = ::requestClose)
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().safeDrawingPadding().onGloballyPositioned { pageViewport.coordinates = it }
        ) {
            val editorWidth = maxWidth
            val fontScale = LocalDensity.current.fontScale
            val shell = resolveDefaultPlayerEditorShell(editorWidth, maxHeight, fontScale)
            val scroll = if (shell == DefaultPlayerEditorShell.Constrained) {
                Modifier.verticalScroll(session.constrainedScroll)
            } else {
                Modifier
            }
            Column(Modifier.fillMaxSize().testTag("default_player_editor_${shell.name}").then(scroll)) {
                EditorHeader(draft.displayName(storage), draft.isDirty, shell, session.canLeave, ::requestClose)
                val message = when {
                    isCommitting -> if (submittedCopy == null) R.string.default_player_editor_saving else null
                    naming != null -> null // The naming dialog owns its validation and storage messages.
                    unconfirmed -> R.string.default_player_editor_save_unconfirmed
                    else -> targetStatus.message()
                        ?: (transaction as? DefaultPlayerEditorTransaction.Failed)?.result?.errorMessageRes()
                }
                if (message != null && shell != DefaultPlayerEditorShell.Constrained) {
                    EditorPersistenceStatus(message, isCommitting)
                }
                when (shell) {
                    DefaultPlayerEditorShell.Expanded -> Row(
                        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        preview(draft.working, shell, Modifier.weight(1.15f).fillMaxSize(), null)
                        Column(Modifier.weight(1f).fillMaxSize()) {
                            CategoryBar(session)
                            EditorControls(session, draft, shell, targetStatus, Modifier.weight(1f))
                        }
                    }
                    DefaultPlayerEditorShell.Compact -> DefaultPlayerEditorCompactBody(
                        session = session,
                        working = draft.working,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        categories = { CategoryBar(session) },
                        controls = { EditorControls(session, draft, shell, targetStatus, Modifier) }
                    )
                    DefaultPlayerEditorShell.Constrained -> {
                        val canvasHeight = session.previewArrangement.constrainedCanvasHeight(editorWidth)
                        preview(draft.working, shell, Modifier.fillMaxWidth(), canvasHeight)
                        CategoryBar(session)
                        EditorControls(session, draft, shell, targetStatus, Modifier, pageViewport)
                    }
                }
                if (message != null && shell == DefaultPlayerEditorShell.Constrained) {
                    EditorPersistenceStatus(
                        message, isCommitting,
                        reveal = isCommitting || unconfirmed || transaction is DefaultPlayerEditorTransaction.Failed
                    )
                }
                EditorActionBar(session, draft, storage, ::requestClose)
            }
        }
    }

    if (naming != null || submittedCopy != null) {
        DefaultPlayerPresetNameDialog(
            titleRes = R.string.default_player_editor_save_as_new,
            confirmRes = R.string.default_player_editor_save_preset,
            name = naming?.name ?: requireNotNull(submittedCopy).name,
            errorRes = if (isCommitting) null else targetStatus.message() ?: naming?.failure?.errorMessageRes(),
            pending = isCommitting,
            onNameChange = session::changeProposedName,
            onConfirm = { session.confirmSaveAsNew(storage) },
            onDismiss = session::cancelSaveAsNew,
            confirmEnabled = targetStatus == DefaultPlayerEditorTargetStatus.Ready,
            progressRes = R.string.default_player_editor_saving
        )
    } else if (confirmDiscard && session.canLeave) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = {
                Text(stringResource(if (unconfirmed) R.string.default_player_editor_leave_title
                    else R.string.default_player_editor_discard_title))
            },
            text = {
                Text(stringResource(if (unconfirmed) R.string.default_player_editor_save_unconfirmed
                    else R.string.default_player_editor_discard_message))
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(stringResource(R.string.default_player_editor_keep_editing))
                }
            },
            confirmButton = {
                TextButton(onClick = ::close) {
                    Text(stringResource(if (unconfirmed) R.string.settings_close else R.string.default_player_editor_discard))
                }
            }
        )
    }
}

@Composable
private fun EditorPersistenceStatus(@StringRes message: Int, saving: Boolean, reveal: Boolean = false) {
    val revealModifier = if (reveal) {
        val requester = remember { BringIntoViewRequester() }
        var placed by remember { mutableStateOf(false) }
        LaunchedEffect(message, placed) {
            if (placed) requester.bringIntoView()
        }
        Modifier.bringIntoViewRequester(requester).onGloballyPositioned { placed = true }
    } else Modifier
    Text(
        stringResource(message),
        modifier = revealModifier.padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag(if (saving) "default_player_editor_saving" else "default_player_editor_commit_error")
            .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorHeader(
    name: String, isDirty: Boolean, shell: DefaultPlayerEditorShell, canLeave: Boolean, onBack: () -> Unit
) {
    val verticalPadding = if (shell == DefaultPlayerEditorShell.Compact) 4.dp else 8.dp
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = verticalPadding, bottom = verticalPadding),
        verticalAlignment = Alignment.Top
    ) {
        IconButton(onClick = onBack, enabled = canLeave, modifier = Modifier.testTag("default_player_editor_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.modern_back))
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.default_player_editor_title),
                style = AppShellTypography.ScreenTitle,
                modifier = Modifier.semantics { heading() }
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    name,
                    modifier = Modifier.alignByBaseline(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (isDirty) {
                    Text(
                        stringResource(R.string.default_player_editor_unsaved),
                        modifier = Modifier.alignByBaseline().semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryBar(session: DefaultPlayerEditorSession) {
    Row(
        Modifier.fillMaxWidth().selectableGroup().horizontalScroll(session.categoryBarScroll)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (category in DefaultPlayerEditorCategory.entries) {
            FilterChip(
                selected = session.category == category,
                onClick = { session.category = category },
                label = { Text(stringResource(category.label())) },
                modifier = Modifier.testTag("default_player_editor_category_${category.name}")
            )
        }
    }
}

@Composable
private fun EditorControls(
    session: DefaultPlayerEditorSession,
    draft: DefaultPlayerEditorDraft,
    shell: DefaultPlayerEditorShell,
    targetStatus: DefaultPlayerEditorTargetStatus,
    modifier: Modifier,
    pageViewport: DefaultPlayerEditorScrollViewport? = null
) {
    val category = session.category
    val controlScroll = session.controlScroll(category)
    val paneViewport = remember(controlScroll) { DefaultPlayerEditorScrollViewport(controlScroll) }
    val paneModifier = if (pageViewport == null) {
        Modifier.onGloballyPositioned { paneViewport.coordinates = it }
    } else Modifier
    val scroll = if (pageViewport == null) Modifier.verticalScroll(controlScroll) else Modifier
    val editGuard = if (session.isDraftLocked) {
        Modifier.clearAndSetSemantics { disabled() }.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }
    } else Modifier
    Box(modifier.readableContentWidth().then(paneModifier)) {
        Column(
            Modifier.fillMaxWidth().testTag("default_player_editor_controls")
                .then(editGuard).then(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (category) {
                DefaultPlayerEditorCategory.Layout -> DefaultPlayerEditorLayoutControls(
                    session, draft.working, pageViewport ?: paneViewport, shell, targetStatus
                )
                DefaultPlayerEditorCategory.Visibility -> DefaultPlayerEditorVisibilityControls(session, draft.working)
                DefaultPlayerEditorCategory.Appearance -> DefaultPlayerEditorAppearance(session, draft.working)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorActionBar(
    session: DefaultPlayerEditorSession,
    draft: DefaultPlayerEditorDraft,
    storage: DefaultPlayerPresetStorage?,
    onClose: () -> Unit
) {
    val ready = session.canStartCommit(storage)
    HorizontalDivider()
    FlowRow(
        Modifier.fillMaxWidth().testTag("default_player_editor_actions").padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        TextButton(
            onClick = onClose, enabled = session.canLeave, modifier = Modifier.testTag("default_player_editor_close")
        ) {
            Text(stringResource(
                if (draft.isDirty && !session.isDraftLocked) R.string.default_player_editor_discard
                else R.string.settings_close
            ))
        }
        if (!session.hasPersistenceActions) return@FlowRow
        val save = { session.requestSaveAsNew(storage) }
        val saveTag = Modifier.testTag("default_player_editor_save_as_new")
        val saveLabel = stringResource(R.string.default_player_editor_save_as_new)
        if (!draft.canApply) {
            Button(onClick = save, enabled = ready, modifier = saveTag) { Text(saveLabel) }
            return@FlowRow
        }
        TextButton(onClick = save, enabled = ready, modifier = saveTag) { Text(saveLabel) }
        val clean = if (ready && !draft.isDirty) {
            val reason = stringResource(R.string.default_player_editor_clean_apply)
            Modifier.semantics { stateDescription = reason }
        } else Modifier
        Button(
            onClick = { session.apply(storage) }, enabled = ready && draft.isDirty,
            modifier = Modifier.testTag("default_player_editor_apply").then(clean)
        ) {
            Text(stringResource(R.string.default_player_editor_apply))
        }
    }
}

@StringRes
internal fun DefaultPlayerEditorCategory.label(): Int = when (this) {
    DefaultPlayerEditorCategory.Layout -> R.string.default_player_editor_layout
    DefaultPlayerEditorCategory.Visibility -> R.string.default_player_editor_visibility
    DefaultPlayerEditorCategory.Appearance -> R.string.default_player_editor_appearance
}

@StringRes
private fun DefaultPlayerEditorTargetStatus.message(): Int? = when (this) {
    DefaultPlayerEditorTargetStatus.Ready -> null
    DefaultPlayerEditorTargetStatus.StorageUnavailable -> R.string.default_player_editor_storage_unavailable
    DefaultPlayerEditorTargetStatus.CatalogReplaced -> R.string.default_player_editor_catalog_replaced
    DefaultPlayerEditorTargetStatus.SourceMissing -> R.string.default_player_editor_source_missing
    DefaultPlayerEditorTargetStatus.SourceChanged -> R.string.default_player_editor_source_changed
}
