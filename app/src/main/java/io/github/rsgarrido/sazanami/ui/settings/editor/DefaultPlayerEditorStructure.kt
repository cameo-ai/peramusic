package io.github.rsgarrido.sazanami.ui.settings.editor

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerRegion
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerVisibilityRule
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerConfigurationSnapshot
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerArrangement

@Composable
internal fun DefaultPlayerEditorLayoutControls(
    session: DefaultPlayerEditorSession,
    working: DefaultPlayerConfigurationSnapshot,
    viewport: DefaultPlayerEditorScrollViewport,
    shell: DefaultPlayerEditorShell,
    targetStatus: DefaultPlayerEditorTargetStatus
) {
    StructureHeading(R.string.default_player_editor_section_order)
    StructureNote(R.string.default_player_editor_section_order_help)
    if (working.hasLockedArtwork) {
        StructureNote(R.string.default_player_editor_immersive_order_help)
        val preview = session.previewArrangement
        val resolvedArrangement = remember(preview, working) { preview.resolve(working).layout.arrangement }
        if (resolvedArrangement != DefaultPlayerArrangement.Vertical) {
            StructureNote(R.string.default_player_editor_immersive_fallback)
        }
    }
    DefaultPlayerEditorSectionList(session, working, viewport, shell, targetStatus)
    StructureHeading(R.string.default_player_editor_artwork_placement)
    StructureNote(R.string.default_player_editor_artwork_placement_help)
    if (!working.isVisible(DefaultPlayerElement.ARTWORK)) {
        StructureNote(R.string.default_player_editor_artwork_placement_hidden)
    }
    val artwork = working.layout.sections.first { it.section == DefaultPlayerSection.ARTWORK }
    Column(Modifier.selectableGroup()) {
        DefaultPlayerRegion.entries.filter(DefaultPlayerSection.ARTWORK::acceptsIntentRegion).forEach { region ->
            val selected = artwork.region == region
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .selectable(selected, role = Role.RadioButton, onClick = { session.setArtworkPlacement(region) })
                    .testTag("default_player_editor_placement_${region.id}"),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = selected, onClick = null)
                Text(stringResource(region.artworkPlacementLabel()), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    TextButton(onClick = session::resetLayout, modifier = Modifier.testTag("default_player_editor_reset_layout")) {
        Text(stringResource(R.string.default_player_editor_reset_layout))
    }
}

@Composable
internal fun DefaultPlayerEditorVisibilityControls(
    session: DefaultPlayerEditorSession,
    working: DefaultPlayerConfigurationSnapshot
) {
    for (section in DefaultPlayerSection.entries) {
        val elements = section.elements.filter { it.visibilityRule != DefaultPlayerVisibilityRule.REQUIRED }
        if (elements.isEmpty()) continue
        Column {
            StructureHeading(section.editorLabel())
            for (element in elements) {
                val visible = working.isVisible(element)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .toggleable(visible, role = Role.Switch) { session.setElementVisible(element, it) }
                        .testTag("default_player_editor_visibility_${element.id}"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(element.visibilityLabel()),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(checked = visible, onCheckedChange = null)
                }
            }
        }
    }
    StructureNote(R.string.default_player_editor_protected_controls)
    TextButton(onClick = session::resetVisibility, modifier = Modifier.testTag("default_player_editor_reset_visibility")) {
        Text(stringResource(R.string.default_player_editor_reset_visibility))
    }
}

@Composable
private fun StructureHeading(@StringRes label: Int) {
    Text(stringResource(label), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun StructureNote(@StringRes label: Int) {
    Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@StringRes
internal fun DefaultPlayerSection.editorLabel(): Int = when (this) {
    DefaultPlayerSection.ARTWORK -> R.string.modern_artwork
    DefaultPlayerSection.METADATA -> R.string.default_player_editor_section_metadata
    DefaultPlayerSection.UTILITY_ACTIONS -> R.string.default_player_editor_section_actions
    DefaultPlayerSection.PROGRESS -> R.string.default_player_editor_section_progress
    DefaultPlayerSection.PLAYBACK_CONTROLS -> R.string.modern_playback_controls
}

@StringRes
private fun DefaultPlayerRegion.artworkPlacementLabel(): Int = when (this) {
    DefaultPlayerRegion.ARTWORK_LEADING -> R.string.default_player_editor_artwork_leading
    DefaultPlayerRegion.ARTWORK_TRAILING -> R.string.default_player_editor_artwork_trailing
    else -> error("No artwork placement label for $this")
}

@StringRes
private fun DefaultPlayerElement.visibilityLabel(): Int = when (this) {
    DefaultPlayerElement.ARTWORK -> R.string.default_player_editor_show_artwork
    DefaultPlayerElement.TITLE -> R.string.default_player_editor_show_title
    DefaultPlayerElement.ARTIST -> R.string.default_player_editor_show_artist
    DefaultPlayerElement.ALBUM -> R.string.default_player_editor_show_album
    DefaultPlayerElement.AUDIO_QUALITY -> R.string.modern_audio_quality_badge
    DefaultPlayerElement.ELAPSED_TIME -> R.string.default_player_editor_show_elapsed
    DefaultPlayerElement.TOTAL_TIME -> R.string.default_player_editor_show_total
    else -> error("No visibility control for $this")
}
