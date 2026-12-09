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
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkBorderThickness
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkCornerRounding
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkPresentation
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernCustomGradientAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernGradientDirection
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveArtworkCoverage
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveArtworkFade
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveTrackDetailsPlacement
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlDistribution
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernDurationDisplay
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayPauseEmphasis
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTimingPlacement
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTimingSize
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

@Preview(name = "Editor compact • Immersive over fade", widthDp = 412, heightDp = 870)
@Composable
private fun ImmersiveArtworkDefaultPlayerEditorPreview() {
    val base = ModernAppearancePreset.DEFAULT.appearance()
    EditorStudioFixture(
        DefaultPlayerEditorCategory.Appearance,
        DefaultPlayerEditorPreviewArrangement.Vertical,
        expandedGroup = DefaultPlayerAppearanceGroup.ARTWORK,
        showStatusBar = false,
        appearance = base.copy(
            artwork = base.artwork.copy(presentation = ModernArtworkPresentation.IMMERSIVE,
                immersiveCoverage = ModernImmersiveArtworkCoverage.EXTENDED, immersiveFade = ModernImmersiveArtworkFade.LONG,
                immersiveTrackDetailsPlacement = ModernImmersiveTrackDetailsPlacement.OVER_FADE),
            background = base.background.copy(style = ModernBackgroundStyle.PURE_BLACK)
        )
    )
}

@Preview(name = "Editor expanded • Immersive horizontal fallback", widthDp = 1200, heightDp = 720)
@Composable
private fun ImmersiveFallbackDefaultPlayerEditorPreview() {
    val base = ModernAppearancePreset.DEFAULT.appearance()
    EditorStudioFixture(
        DefaultPlayerEditorCategory.Layout,
        DefaultPlayerEditorPreviewArrangement.Balanced,
        appearance = base.copy(artwork = base.artwork.copy(presentation = ModernArtworkPresentation.IMMERSIVE))
    )
}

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
        expandedGroup = DefaultPlayerAppearanceGroup.SCREEN,
        showStatusBar = false
    )

@Preview(name = "Editor short • Large text (ES)", locale = "es", widthDp = 360, heightDp = 520, fontScale = 1.8f)
@Composable
private fun ConstrainedDefaultPlayerEditorPreview() =
    EditorStudioFixture(
        DefaultPlayerEditorCategory.Appearance,
        DefaultPlayerEditorPreviewArrangement.Vertical,
        expandedGroup = DefaultPlayerAppearanceGroup.TRACK_DETAILS
    )

@Preview(name = "Editor compact • Appearance overview", widthDp = 412, heightDp = 870, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun LightDefaultPlayerEditorPreview() =
    EditorStudioFixture(DefaultPlayerEditorCategory.Appearance, DefaultPlayerEditorPreviewArrangement.Vertical,
        darkTheme = false, expandedGroup = DefaultPlayerAppearanceGroup.SCREEN)

@Composable
@Preview(name = "Editor expanded • Custom Gradient", widthDp = 1200, heightDp = 720)
private fun CustomGradientDefaultPlayerEditorPreview() {
    val base = ModernAppearancePreset.COLORFUL.appearance()
    EditorStudioFixture(
        DefaultPlayerEditorCategory.Appearance,
        DefaultPlayerEditorPreviewArrangement.Balanced,
        expandedGroup = DefaultPlayerAppearanceGroup.BACKGROUND,
        appearance = base.copy(
            artwork = base.artwork.copy(
                cornerRounding = ModernArtworkCornerRounding.GENEROUS,
                borderThickness = ModernArtworkBorderThickness.MEDIUM
            ),
            background = base.background.copy(
                style = ModernBackgroundStyle.CUSTOM_GRADIENT,
                gradient = ModernCustomGradientAppearance(0xFFF5FAE0L, 0xFFDFECFFL, ModernGradientDirection.DOWN_RIGHT)
            )
        )
    )
}

@Composable
@Preview(name = "Editor expanded • Transport and timing", widthDp = 1200, heightDp = 720)
private fun TransportDefaultPlayerEditorPreview() {
    val base = ModernAppearancePreset.COLORFUL.appearance()
    EditorStudioFixture(
        DefaultPlayerEditorCategory.Appearance,
        DefaultPlayerEditorPreviewArrangement.WideWaveform,
        expandedGroup = DefaultPlayerAppearanceGroup.PLAYBACK,
        appearance = base.copy(
            controls = base.controls.copy(style = ModernControlStyle.CAPSULE,
                emphasis = ModernPlayPauseEmphasis.PROMINENT, distribution = ModernControlDistribution.SPREAD),
            seekbar = base.seekbar.copy(style = ModernSeekbarStyle.WAVEFORM_HORIZON,
                durationDisplay = ModernDurationDisplay.REMAINING, timingSize = ModernTimingSize.LARGE,
                timingPlacement = ModernTimingPlacement.ABOVE)
        )
    )
}

@Composable
private fun EditorStudioFixture(
    category: DefaultPlayerEditorCategory,
    arrangement: DefaultPlayerEditorPreviewArrangement,
    darkTheme: Boolean = true,
    previewScale: Float = DEFAULT_COMPACT_EDITOR_PREVIEW_SCALE,
    expandedGroup: DefaultPlayerAppearanceGroup? = null,
    showStatusBar: Boolean = true,
    appearance: ModernPlayerAppearance = ModernAppearancePreset.COLORFUL.appearance()
) {
    val sampleName = stringResource(R.string.default_player_editor_fixture_name)
    val sample = remember(sampleName, showStatusBar, appearance) {
        DefaultPlayerEditorStudioFixture(sampleName, showStatusBar, appearance)
    }
    val session = remember(sample, previewScale, expandedGroup) {
        DefaultPlayerEditorSession(sample.draft).apply {
            this.category = category
            previewArrangement = arrangement
            resizePreview(previewScale, MIN_COMPACT_EDITOR_PREVIEW_SCALE..1f)
            expandedGroup?.let(::toggleAppearanceGroup)
        }
    }
    SazanamiTheme(darkTheme = darkTheme) {
        DefaultPlayerEditor(session, sample.storage, onClose = {})
    }
}

/** In-memory preset for the Studio previews. */
internal class DefaultPlayerEditorStudioFixture(
    sampleName: String,
    showStatusBar: Boolean = true,
    appearance: ModernPlayerAppearance = ModernAppearancePreset.COLORFUL.appearance()
) {
    private val catalog = (DefaultPlayerPresetState.empty().create(
        "editor-studio", sampleName, appearance.copy(showStatusBar = showStatusBar),
        DefaultPlayerLayoutRequest(
            sections = listOf(DefaultPlayerSectionRequest("artwork", "artwork_trailing")) +
                (if (appearance.artwork.immersiveTrackDetailsPlacement == ModernImmersiveTrackDetailsPlacement.OVER_FADE) {
                    listOf("metadata", "progress")
                } else listOf("progress", "metadata")).map { DefaultPlayerSectionRequest(it) }
        )
    ) as DefaultPlayerPresetResult.Success).state
    private val preset = catalog.customPresets.single()

    val storage = DefaultPlayerPresetStorage.Writable(StoredDefaultPlayerPresets(catalog))
    val draft = DefaultPlayerEditorDraft.open(preset, preset.name, replacementEpoch = storage.replacementEpoch)
}
