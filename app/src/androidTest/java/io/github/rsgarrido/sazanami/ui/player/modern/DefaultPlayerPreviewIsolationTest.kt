package io.github.rsgarrido.sazanami.ui.player.modern

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.data.Song
import io.github.rsgarrido.sazanami.player.audioquality.AudioQualityInfo
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSectionRequest
import io.github.rsgarrido.sazanami.player.customization.normalizeDefaultPlayerLayout
import io.github.rsgarrido.sazanami.ui.formatDuration
import io.github.rsgarrido.sazanami.ui.player.ArtworkViewerEntryTag
import io.github.rsgarrido.sazanami.ui.player.PlayerBoundsMeasurement
import io.github.rsgarrido.sazanami.ui.player.PlayerEndpointBounds
import io.github.rsgarrido.sazanami.ui.player.PlayerMorphHost
import io.github.rsgarrido.sazanami.ui.player.PlayerMorphState
import io.github.rsgarrido.sazanami.ui.player.PlayerPresentation
import io.github.rsgarrido.sazanami.ui.player.rememberPlayerMorphState
import io.github.rsgarrido.sazanami.ui.state.DirectScrubAuthority
import io.github.rsgarrido.sazanami.ui.state.DirectSeekGestureControl
import io.github.rsgarrido.sazanami.ui.state.DirectSeekGestureEnvironment
import io.github.rsgarrido.sazanami.ui.state.LocalDirectSeekGestureEnvironment
import io.github.rsgarrido.sazanami.ui.state.LocalDirectSeekPreview
import io.github.rsgarrido.sazanami.ui.state.LocalPlaybackPlayPauseIntent
import io.github.rsgarrido.sazanami.ui.state.LocalPlaybackStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DefaultPlayerPreviewIsolationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun everyReadOnlySeekStyleLeavesAnActiveLiveScrubAndItsPublicationUntouched() {
        val style = mutableStateOf(ModernSeekbarStyle.WAVEFORM_PREVIEW)
        val publications = mutableListOf<Int?>()
        val commits = mutableListOf<Int>()
        val environment = DirectSeekGestureEnvironment({ DirectScrubAuthority(true, 1, 0, true) }) { publications += it }
        val live = DirectSeekGestureControl(environment) { commits += it }
        compose.setContent {
            MaterialTheme {
                // Deliberately no preview-environment wrapper: the visual leaf itself must be safe by default.
                CompositionLocalProvider(LocalDirectSeekGestureEnvironment provides environment) {
                    Box(Modifier.width(360.dp)) {
                        ModernPlayerSeekBarContent(
                            currentPosition = 20_000, duration = 180_000,
                            appearance = ModernPlayerAppearance.Default.seekbar.copy(style = style.value),
                            waveformSeed = "isolated", style = ModernPlayerDefaults.style(),
                            modifier = Modifier.testTag("read-only-seek")
                        )
                    }
                }
            }
        }
        for ((index, value) in ModernSeekbarStyle.entries.withIndex()) {
            compose.runOnIdle { style.value = value }
            val target = 60_000 + index
            val before = compose.runOnIdle {
                live.beginDirectTouch()
                live.sampleDirectTouch(target)
                publications.toList()
            }
            compose.onNodeWithTag("read-only-seek").performTouchInput {
                click(center)
                swipe(Offset(width * 0.2f, centerY), Offset(width * 0.8f, centerY))
            }
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).assertCountEquals(0)
            compose.runOnIdle {
                assertEquals(before, publications)
                live.completeDirectTouch()
                assertEquals(target, commits.last())
                assertEquals(index + 1, commits.size)
            }
        }
        compose.runOnIdle { live.dispose() }
    }

    @Test
    fun previewEnvironmentNeutralizesEveryLiveLocalWithoutChangingSiblingInputs() {
        val environment = DirectSeekGestureEnvironment({ DirectScrubAuthority(true, 1, 0, true) }) {}
        var inside = emptyList<Any?>()
        var outside = emptyList<Any?>()
        compose.setContent {
            CompositionLocalProvider(
                LocalDirectSeekGestureEnvironment provides environment,
                LocalDirectSeekPreview provides 90_000,
                LocalPlaybackPlayPauseIntent provides true,
                LocalPlaybackStatus provides "live status"
            ) {
                DefaultPlayerPreviewEnvironment {
                    val values = listOf(LocalDirectSeekGestureEnvironment.current, LocalDirectSeekPreview.current,
                        LocalPlaybackPlayPauseIntent.current, LocalPlaybackStatus.current)
                    SideEffect { inside = values }
                }
                val values = listOf(LocalDirectSeekGestureEnvironment.current, LocalDirectSeekPreview.current,
                    LocalPlaybackPlayPauseIntent.current, LocalPlaybackStatus.current)
                SideEffect { outside = values }
            }
        }
        compose.runOnIdle {
            assertEquals(listOf(null, null, null, null), inside)
            assertEquals(listOf(environment, 90_000, true, "live status"), outside)
        }
    }

    @Test
    @OptIn(ExperimentalLayoutApi::class)
    fun fullPreviewCannotDriveAncestorPlayerInputOrPublishMorphDestinations() {
        val preset = mutableStateOf(ModernAppearancePreset.DEFAULT)
        val arrangement = mutableStateOf(DefaultPlayerArrangement.Vertical)
        var ancestorInput = 0
        lateinit var morph: PlayerMorphState
        lateinit var endpoints: PlayerEndpointBounds
        lateinit var destinations: DefaultPlayerMorphBounds
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(0.25f)) {
                MaterialTheme {
                    morph = rememberPlayerMorphState()
                    val appearance = preset.value.appearance()
                    val width = if (arrangement.value == DefaultPlayerArrangement.Vertical) 412.dp else 1200.dp
                    val height = if (arrangement.value == DefaultPlayerArrangement.Vertical) 850.dp else 720.dp
                    val layout = resolveDefaultPlayerLayout(width, height, appearance = appearance,
                        preferredLandscapeLayout = if (arrangement.value == DefaultPlayerArrangement.WideWaveform)
                            ModernLandscapeLayout.WIDE_WAVEFORM else ModernLandscapeLayout.BALANCED)
                    val drag = rememberDraggableState { ancestorInput++; morph.dragBy(it) }
                    Box(Modifier.requiredSize(width, height).testTag("preview-host")
                        .consumeWindowInsets(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                        .clickable { ancestorInput++; morph.expand() }
                        .draggable(drag, Orientation.Vertical,
                            onDragStarted = { ancestorInput++; morph.beginDrag(500f) },
                            onDragStopped = { morph.endDrag(it) })) {
                        PlayerMorphHost(morph) { bounds ->
                            endpoints = bounds
                            destinations = remember(bounds) { DefaultPlayerMorphBounds { bounds.layoutFrame } }
                            DefaultPlayerPreview(
                                DefaultPlayerPreviewData(song(), 20_000, 180_000,
                                    audioQualityInfo = AudioQualityInfo("FLAC", 16, 44_100, 830)),
                                appearance, layout
                            )
                        }
                    }
                }
            }
        }
        val owner = morph
        val measurementOwner = endpoints
        for (recipe in ModernAppearancePreset.entries) {
            for (target in DefaultPlayerArrangement.entries) {
                compose.runOnIdle { preset.value = recipe; arrangement.value = target }
                compose.onNodeWithTag("preview-host").performTouchInput { click(center); swipeUp() }
                compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag("preview-host"))).assertCountEquals(0)
                compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).assertCountEquals(0)
                compose.runOnIdle {
                    assertEquals(0, ancestorInput)
                    assertTrue(owner === morph && measurementOwner === endpoints)
                    assertEquals(PlayerPresentation.Collapsed, morph.targetPresentation)
                    assertEquals(0f, morph.progress, 0f)
                    assertFalse(morph.isDragging)
                    assertTrue(endpoints.mini is PlayerBoundsMeasurement.Missing)
                    assertNull(destinations.expandedArtwork)
                    assertNull(destinations.expandedText)
                    assertNull(destinations.expandedPlayPause)
                }
            }
        }
    }

    @Test
    fun sharedPreviewKeepsSampleStateAndCannotRetireAnActiveLiveScrubOnDisposal() {
        val visible = mutableStateOf(true)
        val sample = song().copy(albumArtUri = Uri.parse("content://preview/artwork/1"))
        val commits = mutableListOf<Int>()
        val publications = mutableListOf<Int?>()
        val environment = DirectSeekGestureEnvironment({ DirectScrubAuthority(true, 1, 0, true) }) { publications += it }
        val live = DirectSeekGestureControl(environment) { commits += it }
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalDensity provides Density(0.5f),
                    LocalDirectSeekGestureEnvironment provides environment,
                    LocalDirectSeekPreview provides 90_000, LocalPlaybackPlayPauseIntent provides false) {
                    if (visible.value) {
                        Box(Modifier.requiredSize(412.dp, 850.dp)) {
                            DefaultPlayerPreview(
                                DefaultPlayerPreviewData(sample, 74_000, 180_000),
                                ModernPlayerAppearance.Default
                            )
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.player_pause),
            useUnmergedTree = true).assertExists()
        compose.onNodeWithText(formatDuration(74_000), useUnmergedTree = true).assertExists()
        compose.onNodeWithText(formatDuration(90_000), useUnmergedTree = true).assertDoesNotExist()
        compose.onAllNodesWithTag(ArtworkViewerEntryTag, useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).assertCountEquals(0)
        val before = compose.runOnIdle {
            live.beginDirectTouch(); live.sampleDirectTouch(45_000); publications.toList()
        }
        compose.runOnIdle { visible.value = false }
        compose.runOnIdle {
            assertEquals(before, publications)
            live.completeDirectTouch()
            assertEquals(listOf(45_000), commits)
            live.dispose()
        }
    }

    private fun song() = Song(1, "Preview title", "Preview artist", "Preview album", 1, 180_000,
        Uri.parse("content://preview/1"), "/preview/1.flac", "/preview", null)

    @Test
    fun customVerticalPreviewReordersAndHidesWithoutRetiringAnActiveSiblingSeek() {
        val hidden = mutableStateOf(emptyList<String>())
        val visible = mutableStateOf(true)
        val commits = mutableListOf<Int>()
        val publications = mutableListOf<Int?>()
        val environment = DirectSeekGestureEnvironment({ DirectScrubAuthority(true, 1, 0, true) }) { publications += it }
        val live = DirectSeekGestureControl(environment) { commits += it }
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalDensity provides Density(0.5f),
                    LocalDirectSeekGestureEnvironment provides environment) {
                    if (visible.value) {
                        val snapshot = DefaultPlayerConfigurationSnapshot(ModernPlayerAppearance.Default,
                            normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(
                                sections = DefaultPlayerSection.entries.reversed().map { DefaultPlayerSectionRequest(it.id) },
                                hiddenElementIds = hidden.value)).configuration)
                        Box(Modifier.requiredSize(412.dp, 850.dp).testTag("custom-preview")) {
                            DefaultPlayerPreview(DefaultPlayerPreviewData(song(), 20_000, 180_000),
                                snapshot.appearance, runtimePlan = DefaultPlayerRuntimePlan.from(snapshot,
                                    DefaultPlayerArrangement.Vertical))
                        }
                    }
                }
            }
        }
        val before = compose.runOnIdle {
            live.beginDirectTouch(); live.sampleDirectTouch(45_000); publications.toList()
        }
        compose.runOnIdle { hidden.value = DefaultPlayerElement.entries.map { it.id } }
        compose.onNodeWithTag("custom-preview").performTouchInput { click(center); swipeUp() }
        compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag("custom-preview"))).assertCountEquals(0)
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).assertCountEquals(0)
        compose.runOnIdle { visible.value = false }
        compose.runOnIdle {
            assertEquals(before, publications)
            assertTrue(commits.isEmpty())
            live.completeDirectTouch()
            assertEquals(listOf(45_000), commits)
            live.dispose()
        }
    }
}
