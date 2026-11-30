package io.github.rsgarrido.sazanami.ui.settings

import androidx.activity.ComponentActivity
import android.net.Uri
import androidx.compose.ui.test.onAllNodesWithTag
import io.github.rsgarrido.sazanami.data.Song
import io.github.rsgarrido.sazanami.ui.player.ArtworkViewerEntryTag
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkShape
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformDensity
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformSize
import io.github.rsgarrido.sazanami.ui.player.modern.labelRes
import io.github.rsgarrido.sazanami.ui.player.modern.modernArgbToHsv
import io.github.rsgarrido.sazanami.ui.player.modern.modernHsvToArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DefaultPlayerCustomizationPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun waveformSizeEditPreservesNewerAppearanceFieldsAndKeepsThePreview() {
        val initial = ModernPlayerAppearance.Default
        val renderedAppearance = mutableStateOf(initial)
        val latest = initial.copy(
            artwork = initial.artwork.copy(shape = ModernArtworkShape.SQUARE),
            seekbar = initial.seekbar.copy(waveformDensity = ModernWaveformDensity.DETAILED)
        )
        var savedAppearance = latest
        var edits = 0
        composeRule.setContent {
            MaterialTheme {
                DefaultPlayerCustomizationScreen(
                    presetName = "My waveform",
                    appearance = renderedAppearance.value,
                    previewSong = null,
                    onAppearanceEdited = { transform ->
                        savedAppearance = transform(savedAppearance)
                        renderedAppearance.value = savedAppearance
                        edits++
                    },
                    onReset = {},
                    onBackClick = {}
                )
            }
        }
        val tall = composeRule.activity.getString(ModernWaveformSize.TALL.labelRes)
        composeRule.onNodeWithText(tall).performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(1, edits)
            assertEquals(latest.copy(seekbar = latest.seekbar.copy(waveformSize = ModernWaveformSize.TALL)), savedAppearance)
        }
        composeRule.onNodeWithText(tall).assertIsSelected()
        // The existing preview remains a single compact appearance preview, without a live viewer.
        composeRule.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(0)
    }

    @Test
    fun inlineColorEditsUseLatestAppearanceAndLegacyResetStillConfirms() {
        val defaults = ModernPlayerAppearance.Default
        val initial = defaults.copy(background = defaults.background.copy(style = ModernBackgroundStyle.SOLID_COLOR))
        val renderedAppearance = mutableStateOf(initial)
        val latest = initial.copy(
            background = initial.background.copy(solidColorArgb = 0xFF55AA44),
            artwork = initial.artwork.copy(shape = ModernArtworkShape.SQUARE)
        )
        var savedAppearance = latest
        var resets = 0
        composeRule.setContent {
            MaterialTheme {
                DefaultPlayerCustomizationScreen(
                    presetName = "Custom color",
                    appearance = renderedAppearance.value,
                    previewSong = null,
                    onAppearanceEdited = { transform ->
                        savedAppearance = transform(savedAppearance)
                        renderedAppearance.value = savedAppearance
                    },
                    onReset = { resets++ },
                    onBackClick = {}
                )
            }
        }

        val hue = 260f
        composeRule.onNodeWithTag("default_player_appearance_background_color_hue")
            .performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(hue)) }
        val color = modernHsvToArgb(modernArgbToHsv(latest.background.solidColorArgb).copy(hue = hue))
        composeRule.runOnIdle {
            assertEquals(latest.copy(background = latest.background.copy(solidColorArgb = color)), savedAppearance)
        }

        val reset = composeRule.onNodeWithText(composeRule.activity.getString(R.string.modern_reset_default_appearance))
        reset.performScrollTo().performClick()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.modern_cancel)).performClick()
        composeRule.runOnIdle { assertEquals(0, resets) }

        reset.performClick()
        val confirm = hasAnyAncestor(isDialog()) and hasClickAction() and
            hasText(composeRule.activity.getString(R.string.modern_reset))
        composeRule.onNode(confirm).performClick()
        composeRule.runOnIdle { assertEquals(1, resets) }
    }

    @Test
    fun previewArtworkWithARealUriHasNoLiveViewerAction() {
        val song = Song(1, "Preview", "Artist", "Album", 1, 120_000,
            Uri.parse("content://media/1"), "/music/1.flac", "/music", Uri.parse("content://art/1"))
        composeRule.setContent { MaterialTheme { ModernPlayerAppearancePreview(ModernPlayerAppearance.Default, song) } }
        composeRule.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(0)
    }

    @Test
    fun previewContainsExactlyOneQueueAction() {
        composeRule.setContent {
            MaterialTheme {
                ModernPlayerAppearancePreview(
                    appearance = ModernPlayerAppearance.Default,
                    previewSong = null
                )
            }
        }

        composeRule.onAllNodesWithContentDescription("Open queues").assertCountEquals(1)
        composeRule.onNodeWithText("Sazanami").assertHasNoClickAction()
        composeRule.onNodeWithText("FLAC / 24-bit").assertHasNoClickAction()
    }
}
