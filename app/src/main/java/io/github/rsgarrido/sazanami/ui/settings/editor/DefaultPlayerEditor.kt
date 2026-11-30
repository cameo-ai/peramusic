package io.github.rsgarrido.sazanami.ui.settings.editor

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.ui.AppShellTypography
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerConfigurationSnapshot
import io.github.rsgarrido.sazanami.ui.readableContentWidth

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

/** Optional commit handlers receive the immutable draft, including source, epoch and original baseline. */
internal data class DefaultPlayerEditorActions(
    val onClose: () -> Unit,
    val onApply: ((DefaultPlayerEditorDraft) -> Unit)? = null,
    val onSaveAsNew: ((DefaultPlayerEditorDraft) -> Unit)? = null
)

/**
 * Isolated editor destination. Its host owns navigation and must keep it outside the live player's
 * global pointer observer.
 */
@Composable
internal fun DefaultPlayerEditor(
    session: DefaultPlayerEditorSession,
    storage: DefaultPlayerPresetStorage?,
    actions: DefaultPlayerEditorActions,
    modifier: Modifier = Modifier,
    appearanceContent: @Composable ColumnScope.(DefaultPlayerEditorDraft) -> Unit = {}
) {
    val draft = session.draft ?: return
    val targetStatus = draft.targetStatus(storage)
    val pageViewport = remember(session) { DefaultPlayerEditorScrollViewport(session.constrainedScroll) }
    val preview = remember(session) {
        movableContentOf { working: DefaultPlayerConfigurationSnapshot, shell: DefaultPlayerEditorShell,
                           placement: Modifier, canvasHeight: Dp? ->
            DefaultPlayerEditorPreview(session, working, shell, placement, canvasHeight)
        }
    }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    fun close() {
        if (session.draft == null) return
        session.abandon()
        actions.onClose()
    }
    fun requestClose() {
        if (session.draft?.isDirty == true) confirmDiscard = true else close()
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
                EditorHeader(draft.displayName(storage), draft.isDirty, shell, ::requestClose)
                targetStatus.message()?.let { message ->
                    Text(
                        stringResource(message),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                when (shell) {
                    DefaultPlayerEditorShell.Expanded -> Row(
                        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        preview(draft.working, shell, Modifier.weight(1.15f).fillMaxSize(), null)
                        Column(Modifier.weight(1f).fillMaxSize()) {
                            CategoryBar(session)
                            EditorControls(session, draft, shell, targetStatus, Modifier.weight(1f), appearanceContent)
                        }
                    }
                    DefaultPlayerEditorShell.Compact -> DefaultPlayerEditorCompactBody(
                        session = session,
                        working = draft.working,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        categories = { CategoryBar(session) },
                        controls = { EditorControls(session, draft, shell, targetStatus, Modifier, appearanceContent) }
                    )
                    DefaultPlayerEditorShell.Constrained -> {
                        val canvasHeight = session.previewArrangement.constrainedCanvasHeight(editorWidth)
                        preview(draft.working, shell, Modifier.fillMaxWidth(), canvasHeight)
                        CategoryBar(session)
                        EditorControls(session, draft, shell, targetStatus, Modifier, appearanceContent, pageViewport)
                    }
                }
                EditorActionBar(draft, targetStatus, actions, ::requestClose)
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.default_player_editor_discard_title)) },
            text = { Text(stringResource(R.string.default_player_editor_discard_message)) },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text(stringResource(R.string.default_player_editor_keep_editing))
                }
            },
            confirmButton = {
                TextButton(onClick = ::close) { Text(stringResource(R.string.default_player_editor_discard)) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorHeader(name: String, isDirty: Boolean, shell: DefaultPlayerEditorShell, onBack: () -> Unit) {
    val verticalPadding = if (shell == DefaultPlayerEditorShell.Compact) 4.dp else 8.dp
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = verticalPadding, bottom = verticalPadding),
        verticalAlignment = Alignment.Top
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("default_player_editor_back")) {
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
    appearanceContent: @Composable ColumnScope.(DefaultPlayerEditorDraft) -> Unit,
    pageViewport: DefaultPlayerEditorScrollViewport? = null
) {
    val category = session.category
    val controlScroll = session.controlScroll(category)
    val paneViewport = remember(controlScroll) { DefaultPlayerEditorScrollViewport(controlScroll) }
    val paneModifier = if (pageViewport == null) {
        Modifier.onGloballyPositioned { paneViewport.coordinates = it }
    } else Modifier
    val scroll = if (pageViewport == null) Modifier.verticalScroll(controlScroll) else Modifier
    Box(modifier.readableContentWidth().then(paneModifier)) {
        Column(
            Modifier.fillMaxWidth().testTag("default_player_editor_controls").then(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (category) {
                DefaultPlayerEditorCategory.Layout -> DefaultPlayerEditorLayoutControls(
                    session, draft.working, pageViewport ?: paneViewport, shell, targetStatus
                )
                DefaultPlayerEditorCategory.Visibility -> DefaultPlayerEditorVisibilityControls(session, draft.working)
                DefaultPlayerEditorCategory.Appearance -> {
                    DefaultPlayerEditorAppearance(session, draft.working)
                    appearanceContent(draft)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorActionBar(
    draft: DefaultPlayerEditorDraft,
    status: DefaultPlayerEditorTargetStatus,
    actions: DefaultPlayerEditorActions,
    onClose: () -> Unit
) {
    val ready = status == DefaultPlayerEditorTargetStatus.Ready
    HorizontalDivider()
    FlowRow(
        Modifier.fillMaxWidth().testTag("default_player_editor_actions").padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
    ) {
        TextButton(onClick = onClose) {
            Text(stringResource(if (draft.isDirty) R.string.default_player_editor_discard else R.string.settings_close))
        }
        actions.onSaveAsNew?.let { save ->
            TextButton(onClick = { save(draft) }, enabled = ready, modifier = Modifier.testTag("default_player_editor_save_as_new")) {
                Text(stringResource(R.string.default_player_editor_save_as_new))
            }
        }
        if (draft.canApply) {
            actions.onApply?.let { apply ->
                Button(onClick = { apply(draft) }, enabled = ready && draft.isDirty,
                    modifier = Modifier.testTag("default_player_editor_apply")) {
                    Text(stringResource(R.string.default_player_editor_apply))
                }
            }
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
