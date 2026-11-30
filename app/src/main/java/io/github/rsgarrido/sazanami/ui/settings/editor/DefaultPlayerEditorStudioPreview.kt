package io.github.rsgarrido.sazanami.ui.settings.editor

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.data.preferences.StoredDefaultPlayerPresets
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSectionRequest
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetResult
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetState
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearancePreset
import io.github.rsgarrido.sazanami.ui.theme.SazanamiTheme

@Preview(name = "Editor compact • Layout", widthDp = 412, heightDp = 870, showBackground = true)
@Composable
private fun CompactDefaultPlayerEditorPreview() =
    EditorStudioFixture(DefaultPlayerEditorCategory.Layout, DefaultPlayerEditorPreviewArrangement.Vertical)

@Preview(name = "Editor compact • Artwork controls", widthDp = 412, heightDp = 870)
@Composable
private fun SmallCompactDefaultPlayerEditorPreview() =
    EditorStudioFixture(
        DefaultPlayerEditorCategory.Appearance,
        DefaultPlayerEditorPreviewArrangement.Vertical,
        previewScale = MIN_COMPACT_EDITOR_PREVIEW_SCALE,
        expandedGroup = DefaultPlayerAppearanceGroup.ARTWORK
    )

@Preview(name = "Editor compact • Visibility", widthDp = 412, heightDp = 870, showBackground = true)
@Composable
private fun CompactDefaultPlayerEditorVisibilityPreview() =
    EditorStudioFixture(DefaultPlayerEditorCategory.Visibility, DefaultPlayerEditorPreviewArrangement.Balanced)

@Preview(name = "Editor expanded • Wide Waveform", widthDp = 1200, heightDp = 720, showBackground = true)
@Composable
private fun ExpandedDefaultPlayerEditorPreview() =
    EditorStudioFixture(
        DefaultPlayerEditorCategory.Appearance,
        DefaultPlayerEditorPreviewArrangement.WideWaveform,
        expandedGroup = DefaultPlayerAppearanceGroup.BACKGROUND
    )

@Preview(name = "Editor short • Large text (ES)", locale = "es", widthDp = 360, heightDp = 520, fontScale = 1.8f)
@Composable
private fun ConstrainedDefaultPlayerEditorPreview() =
    EditorStudioFixture(
        DefaultPlayerEditorCategory.Appearance,
        DefaultPlayerEditorPreviewArrangement.Vertical,
        expandedGroup = DefaultPlayerAppearanceGroup.SEEK_BAR
    )

@Preview(name = "Editor compact • Appearance overview", widthDp = 412, heightDp = 870, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun LightDefaultPlayerEditorPreview() =
    EditorStudioFixture(DefaultPlayerEditorCategory.Appearance, DefaultPlayerEditorPreviewArrangement.Vertical, darkTheme = false)

@Composable
private fun EditorStudioFixture(
    category: DefaultPlayerEditorCategory,
    arrangement: DefaultPlayerEditorPreviewArrangement,
    darkTheme: Boolean = true,
    previewScale: Float = DEFAULT_COMPACT_EDITOR_PREVIEW_SCALE,
    expandedGroup: DefaultPlayerAppearanceGroup? = null
) {
    val sampleName = stringResource(R.string.default_player_editor_fixture_name)
    val sample = remember(sampleName) { DefaultPlayerEditorInspectionFixture(sampleName) }
    val session = remember(sample, previewScale, expandedGroup) {
        DefaultPlayerEditorSession(sample.draft).apply {
            this.category = category
            previewArrangement = arrangement
            resizePreview(previewScale, MIN_COMPACT_EDITOR_PREVIEW_SCALE..1f)
            expandedGroup?.let(::toggleAppearanceGroup)
        }
    }
    SazanamiTheme(darkTheme = darkTheme) {
        DefaultPlayerEditorInspectionContent(session, sample, onClose = {})
    }
}

/** In-memory sample shared by Studio and the debug inspection Activity. */
internal class DefaultPlayerEditorInspectionFixture(sampleName: String) {
    private val catalog = (DefaultPlayerPresetState.empty().create(
        "editor-inspection", sampleName, ModernAppearancePreset.COLORFUL.appearance(),
        DefaultPlayerLayoutRequest(
            sections = listOf(
                DefaultPlayerSectionRequest("artwork", "artwork_trailing"),
                DefaultPlayerSectionRequest("progress"),
                DefaultPlayerSectionRequest("metadata")
            )
        )
    ) as DefaultPlayerPresetResult.Success).state
    private val preset = catalog.customPresets.single()

    val storage = DefaultPlayerPresetStorage.Writable(StoredDefaultPlayerPresets(catalog))
    val draft = DefaultPlayerEditorDraft.open(preset, preset.name, replacementEpoch = storage.replacementEpoch)
}

@Composable
internal fun DefaultPlayerEditorInspectionContent(
    session: DefaultPlayerEditorSession,
    sample: DefaultPlayerEditorInspectionFixture,
    onClose: () -> Unit
) {
    DefaultPlayerEditor(session, sample.storage, DefaultPlayerEditorActions(onClose = onClose))
}
