package io.github.rsgarrido.sazanami.ui.settings.editor

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerArrangement
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerConfigurationSnapshot
import kotlin.math.abs

/** The existing scroll owner and the bounds of its stationary viewport. */
internal class DefaultPlayerEditorScrollViewport(val scrollState: ScrollState) {
    var coordinates: LayoutCoordinates? = null

    fun bounds(): Rect? = coordinates?.takeIf { it.isAttached }?.boundsInRoot()?.takeUnless { it.isEmpty }
}

private class SectionDrag {
    var section by mutableStateOf<DefaultPlayerSection?>(null)
    var pointerY = 0f
    var list: LayoutCoordinates? = null
    val rows = mutableMapOf<DefaultPlayerSection, LayoutCoordinates>()
    val handles = mutableMapOf<DefaultPlayerSection, LayoutCoordinates>()

    fun centerY(section: DefaultPlayerSection): Float? = rows[section]?.takeIf { it.isAttached }?.let {
        it.localToRoot(Offset(0f, it.size.height / 2f)).y
    }
}

@Composable
internal fun DefaultPlayerEditorSectionList(
    session: DefaultPlayerEditorSession,
    working: DefaultPlayerConfigurationSnapshot,
    viewport: DefaultPlayerEditorScrollViewport,
    shell: DefaultPlayerEditorShell,
    targetStatus: DefaultPlayerEditorTargetStatus
) {
    val drag = remember(viewport, session) { SectionDrag() }
    val density = LocalDensity.current
    val hysteresis = with(density) { 6.dp.toPx() }
    val edgeSize = with(density) { 48.dp.toPx() }
    val maxScrollSpeed = with(density) { 480.dp.toPx() }
    val haptics = LocalHapticFeedback.current
    val previewExpanded = session.isPreviewExpanded(shell)
    val preferredPreviewScale = session.preferredPreviewScale
    val resizingPreview = session.isResizingPreview
    val placements = working.editorSectionOrder()
    val artworkLocked = working.hasLockedArtwork
    val firstMovableIndex = if (artworkLocked) 1 else 0
    val previewChoice = session.previewArrangement
    val arrangement = remember(previewChoice, working) { previewChoice.resolve(working).layout.arrangement }

    fun viewportIsResizing(): Boolean =
        session.isResizingPreview || session.preferredPreviewScale != preferredPreviewScale

    fun moveIfCrossed(section: DefaultPlayerSection, bounds: Rect) {
        val current = session.draft?.working?.editorSectionOrder() ?: return
        val index = current.indexOfFirst { it.section == section }
        if (index < firstMovableIndex) return
        val center = drag.centerY(section) ?: return
        val above = if (index > firstMovableIndex) current[index - 1].let { drag.centerY(it.section) } else null
        val below = current.getOrNull(index + 1)?.let { drag.centerY(it.section) }
        val y = drag.pointerY.coerceIn(bounds.top, bounds.bottom)
        // Check physical order too, since the draft may have updated before rows are placed again.
        when {
            above != null && above < center && y <= above - hysteresis -> session.moveSection(section, -1)
            below != null && below > center && y >= below + hysteresis -> session.moveSection(section, 1)
        }
    }

    LaunchedEffect(drag.section, viewport) {
        val section = drag.section ?: return@LaunchedEffect
        viewport.scrollState.scroll(MutatePriority.UserInput) {
            var lastFrame = withFrameNanos { it }
            while (drag.section == section) {
                val frame = withFrameNanos { it }
                if (drag.section != section || viewportIsResizing()) break
                val seconds = (frame - lastFrame).coerceAtMost(32_000_000L) / 1_000_000_000f
                lastFrame = frame
                val bounds = viewport.bounds() ?: break
                val current = session.draft?.working?.editorSectionOrder() ?: break
                val index = current.indexOfFirst { it.section == section }
                val zone = minOf(edgeSize, bounds.height / 3f)
                val y = drag.pointerY
                val proximity = when {
                    index > firstMovableIndex && y < bounds.top + zone -> (y - (bounds.top + zone)) / zone
                    index in 0 until current.lastIndex && y > bounds.bottom - zone -> (y - (bounds.bottom - zone)) / zone
                    else -> 0f
                }
                if (proximity != 0f) scrollBy(proximity.coerceIn(-1f, 1f) * maxScrollSpeed * seconds)
                moveIfCrossed(section, bounds)
            }
        }
    }

    Column(
        Modifier.fillMaxWidth()
            .onGloballyPositioned { drag.list = it }
            .pointerInput(
                drag, targetStatus, previewChoice, previewExpanded, preferredPreviewScale, resizingPreview, artworkLocked
            ) {
                awaitEachGesture {
                    val down = awaitFirstDown(pass = PointerEventPass.Initial)
                    if (viewportIsResizing()) return@awaitEachGesture
                    val list = drag.list?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    val origin = list.localToRoot(down.position)
                    if (viewport.bounds()?.contains(origin) != true) return@awaitEachGesture
                    val section = drag.handles.entries.firstOrNull { (candidate, handle) ->
                        (!artworkLocked || candidate != DefaultPlayerSection.ARTWORK) &&
                            handle.isAttached && handle.boundsInRoot().contains(origin)
                    }?.key ?: return@awaitEachGesture
                    // Claim only handle gestures before the surrounding scrollable processes them.
                    down.consume()
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed || change.isConsumed || !list.isAttached || viewportIsResizing()) break
                            change.consume()
                            drag.pointerY = list.localToRoot(change.position).y
                            if (drag.section == null) {
                                if (abs(drag.pointerY - origin.y) < viewConfiguration.touchSlop) continue
                                drag.section = section
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            viewport.bounds()?.let { moveIfCrossed(section, it) }
                        }
                    } finally {
                        // A canceled gesture keeps any adjacent moves already accepted by the draft.
                        drag.section = null
                    }
                }
            }
    ) {
        placements.forEachIndexed { index, placement ->
            val section = placement.section
            key(section) {
                val fixedArtwork = artworkLocked && section == DefaultPlayerSection.ARTWORK
                val label = stringResource(section.editorLabel())
                val position = stringResource(R.string.default_player_editor_section_position, index + 1, placements.size)
                val hidden = section.elements.none(working::isVisible)
                val guidance = when {
                    fixedArtwork -> stringResource(R.string.default_player_editor_artwork_fixed_at_top)
                    section == DefaultPlayerSection.ARTWORK && arrangement != DefaultPlayerArrangement.Vertical ->
                        stringResource(R.string.default_player_editor_artwork_order_hint)
                    section == DefaultPlayerSection.PROGRESS && arrangement == DefaultPlayerArrangement.WideWaveform ->
                        stringResource(
                            R.string.default_player_editor_progress_order_hint,
                            stringResource(R.string.modern_option_landscape_wide_waveform)
                        )
                    else -> null
                }
                val highlight = if (drag.section == section) {
                    Modifier.background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small)
                } else Modifier
                Row(
                    modifier = Modifier.fillMaxWidth().then(highlight)
                        .onGloballyPositioned { drag.rows[section] = it }
                        .testTag("default_player_editor_section_${section.id}")
                        .semantics(mergeDescendants = true) { stateDescription = position },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (fixedArtwork) Box(Modifier.size(48.dp)) else Box(
                        Modifier.size(48.dp)
                            .onGloballyPositioned { drag.handles[section] = it }
                            .testTag("default_player_editor_drag_${section.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.DragHandle,
                            stringResource(R.string.queue_reorder_named, label),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                        if (guidance != null) {
                            Text(
                                guidance,
                                Modifier.testTag("default_player_editor_order_hint_${section.id}"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (hidden) {
                            Text(
                                stringResource(R.string.default_player_editor_section_hidden),
                                Modifier.testTag("default_player_editor_hidden_${section.id}"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!fixedArtwork) IconButton(
                        onClick = { session.moveSection(section, -1) },
                        enabled = index > firstMovableIndex,
                        modifier = Modifier.size(48.dp).testTag("default_player_editor_move_up_${section.id}")
                    ) {
                        Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.queue_move_up, label))
                    }
                    if (!fixedArtwork) IconButton(
                        onClick = { session.moveSection(section, 1) },
                        enabled = index < placements.lastIndex,
                        modifier = Modifier.size(48.dp).testTag("default_player_editor_move_down_${section.id}")
                    ) {
                        Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.queue_move_down, label))
                    }
                }
            }
        }
    }
}
