package io.github.rsgarrido.sazanami.ui.settings.editor

import android.content.res.Configuration
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.localizedLabel
import io.github.rsgarrido.sazanami.ui.theme.SazanamiTheme

@Preview(name = "Editor compact • Layout", widthDp = 412, heightDp = 870, showBackground = true)
@Composable
private fun CompactDefaultPlayerEditorPreview() =
    EditorStudioFixture(DefaultPlayerEditorCategory.Layout, DefaultPlayerEditorPreviewArrangement.Vertical)

@Preview(name = "Editor compact • Small preview", widthDp = 412, heightDp = 870)
@Composable
private fun SmallCompactDefaultPlayerEditorPreview() =
    EditorStudioFixture(
        DefaultPlayerEditorCategory.Layout,
        DefaultPlayerEditorPreviewArrangement.Vertical,
        previewScale = MIN_COMPACT_EDITOR_PREVIEW_SCALE
    )

@Preview(name = "Editor compact • Visibility", widthDp = 412, heightDp = 870, showBackground = true)
@Composable
private fun CompactDefaultPlayerEditorVisibilityPreview() =
    EditorStudioFixture(DefaultPlayerEditorCategory.Visibility, DefaultPlayerEditorPreviewArrangement.Balanced)

@Preview(name = "Editor expanded • Wide Waveform", widthDp = 1200, heightDp = 720, showBackground = true)
@Composable
private fun ExpandedDefaultPlayerEditorPreview() =
    EditorStudioFixture(DefaultPlayerEditorCategory.Layout, DefaultPlayerEditorPreviewArrangement.WideWaveform)

@Preview(name = "Editor short • Large text (ES)", locale = "es", widthDp = 360, heightDp = 520, fontScale = 1.8f)
@Composable
private fun ConstrainedDefaultPlayerEditorPreview() =
    EditorStudioFixture(DefaultPlayerEditorCategory.Layout, DefaultPlayerEditorPreviewArrangement.Vertical)

@Preview(name = "Editor compact • Light", widthDp = 412, heightDp = 870, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun LightDefaultPlayerEditorPreview() =
    EditorStudioFixture(DefaultPlayerEditorCategory.Layout, DefaultPlayerEditorPreviewArrangement.Vertical, darkTheme = false)

@Composable
private fun EditorStudioFixture(
    category: DefaultPlayerEditorCategory,
    arrangement: DefaultPlayerEditorPreviewArrangement,
    darkTheme: Boolean = true,
    previewScale: Float = DEFAULT_COMPACT_EDITOR_PREVIEW_SCALE
) {
    val sampleName = stringResource(R.string.default_player_editor_fixture_name)
    val sample = remember(sampleName) { DefaultPlayerEditorInspectionFixture(sampleName) }
    val session = remember(sample, previewScale) {
        DefaultPlayerEditorSession(sample.draft).apply {
            this.category = category
            previewArrangement = arrangement
            resizePreview(previewScale, MIN_COMPACT_EDITOR_PREVIEW_SCALE..1f)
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
    DefaultPlayerEditor(session, sample.storage, DefaultPlayerEditorActions(onClose = onClose)) { draft ->
        val style = if (draft.working.appearance.background.style == ModernBackgroundStyle.PURE_BLACK) {
            ModernBackgroundStyle.ALBUM_GRADIENT
        } else ModernBackgroundStyle.PURE_BLACK
        TextButton(onClick = {
            session.editAppearance { it.copy(background = it.background.copy(style = style)) }
        }) { Text(style.localizedLabel()) }
    }
}
