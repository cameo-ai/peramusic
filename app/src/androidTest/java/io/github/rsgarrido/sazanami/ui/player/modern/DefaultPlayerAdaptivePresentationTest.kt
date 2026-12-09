package io.github.rsgarrido.sazanami.ui.player.modern

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.data.Song
import io.github.rsgarrido.sazanami.player.RepeatMode
import io.github.rsgarrido.sazanami.player.customization.*
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement.*
import io.github.rsgarrido.sazanami.ui.formatDuration
import io.github.rsgarrido.sazanami.ui.player.ArtworkViewerEntryTag
import io.github.rsgarrido.sazanami.ui.state.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalLayoutApi::class)
class DefaultPlayerAdaptivePresentationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val snapshot = mutableStateOf(configuration())
    private val preference = mutableStateOf(ModernLandscapeLayout.BALANCED)
    private val direction = mutableStateOf(LayoutDirection.Ltr)
    private val viewport = mutableStateOf(1280 to 720)
    private val fontScale = mutableStateOf(1f)
    private val planned = mutableStateOf(true)
    private val bounds = mutableMapOf<DefaultPlayerSection, Rect>()
    private val owners = mutableMapOf<DefaultPlayerSection, Any>()
    private val calls = mutableListOf<String>()
    private val seeks = mutableListOf<Int>()
    private lateinit var layout: DefaultPlayerLayout
    private lateinit var carousel: ModernArtworkCarouselPresentation
    private var host = Rect.Zero

    private fun content() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(0.25f, fontScale.value),
                LocalLayoutDirection provides direction.value) {
                MaterialTheme {
                    val current = snapshot.value
                    val (width, height) = viewport.value
                    layout = resolveDefaultPlayerLayout(width.dp, height.dp, fontScale = fontScale.value,
                        appearance = current.appearance, preferredLandscapeLayout = preference.value,
                        layoutConfiguration = current.layout)
                    val plan = DefaultPlayerRuntimePlan.from(current, layout.arrangement)
                    val style = ModernPlayerDefaults.style()
                    carousel = rememberModernArtworkCarouselPresentation(song, null, null, {}, {})
                    val scroll = rememberScrollState()
                    Box(Modifier.requiredSize(width.dp, height.dp).testTag("host")
                        .consumeWindowInsets(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout))
                        .onGloballyPositioned { host = it.defaultPlayerDestinationBounds(true) }) {
                        DefaultPlayerPresentation(current.appearance, layout, scrollState = scroll,
                            runtimePlan = plan.takeIf { planned.value },
                            artwork = { Slot(DefaultPlayerSection.ARTWORK) {
                                ModernPlayerArtwork(carousel.songs, carousel.state, layout.artworkSize,
                                    ModernArtworkTransitionStyle.SLIDE, style, gesturesEnabled = false,
                                    onViewArtwork = { calls += "artwork" })
                            } },
                            metadata = { Slot(DefaultPlayerSection.METADATA) {
                                ModernPlayerMetadataContent(song, null, style, current.appearance.layout,
                                    runtimePlan = plan, onOpenArtistClick = { calls += "artist" },
                                    onOpenAlbumClick = { calls += "album" })
                            } },
                            utilityActions = { Slot(DefaultPlayerSection.UTILITY_ACTIONS) {
                                ModernPlayerUtilityActions({ calls += "more" }, { calls += "queue" }, style.contentColor)
                            } },
                            progress = { Slot(DefaultPlayerSection.PROGRESS) {
                                ModernPlayerSeekBar(20_000, 180_000, { seeks += it }, current.appearance.seekbar,
                                    "adaptive-fixture", style = style, showElapsedTime = plan.isVisible(ELAPSED_TIME),
                                    showTotalTime = plan.isVisible(TOTAL_TIME))
                            } },
                            controls = { Slot(DefaultPlayerSection.PLAYBACK_CONTROLS) {
                                ModernPlayerControlsContent(false, false, RepeatMode.OFF,
                                    { calls += "play" }, { calls += "previous" }, { calls += "next" },
                                    { calls += "shuffle" }, { calls += "repeat" }, style,
                                    appearance = current.appearance.controls)
                            } })
                    }
                }
            }
        }
    }

    @Composable private fun Slot(section: DefaultPlayerSection, content: @Composable () -> Unit) {
        val owner = remember { Any() }
        SideEffect { owners[section] = owner }
        DisposableEffect(Unit) { onDispose { bounds.remove(section); owners.remove(section) } }
        Column(Modifier.testTag(section.id).onGloballyPositioned {
            bounds[section] = it.defaultPlayerDestinationBounds(true)
        }) { content() }
    }

    @Test fun legacyHorizontalPlansMatchExistingBoundsAcrossRecipesAndDensities() {
        content()
        for (preset in ModernAppearancePreset.entries) for (density in ModernLayoutDensity.entries)
            for (choice in ModernLandscapeLayout.entries) {
                compose.runOnIdle {
                    val appearance = preset.appearance()
                    snapshot.value = DefaultPlayerConfigurationSnapshot.fromLegacy(appearance.copy(
                        layout = appearance.layout.copy(density = density)))
                    preference.value = choice; planned.value = false
                }
                val legacy = compose.runOnIdle { bounds.toMap() }
                compose.runOnIdle { planned.value = true }
                compose.runOnIdle {
                    assertTrue(layout.arrangement != DefaultPlayerArrangement.Vertical)
                    assertEquals(legacy.keys, bounds.keys)
                    legacy.forEach { (section, old) -> assertRect(old, bounds.getValue(section)) }
                }
            }
    }

    @Test fun artworkSidesFollowLogicalDirectionWithoutReplacingTheCarouselOwner() {
        content()
        val owner = compose.runOnIdle { carousel.state }
        for (choice in ModernLandscapeLayout.entries) for (rtl in LayoutDirection.entries)
            for (side in listOf(DefaultPlayerRegion.ARTWORK_LEADING, DefaultPlayerRegion.ARTWORK_TRAILING)) {
                compose.runOnIdle { preference.value = choice; direction.value = rtl; snapshot.value = configuration(side = side) }
                compose.runOnIdle {
                    val artwork = bounds.getValue(DefaultPlayerSection.ARTWORK)
                    val metadata = bounds.getValue(DefaultPlayerSection.METADATA)
                    val artworkIsLeft = (side == DefaultPlayerRegion.ARTWORK_LEADING) == (rtl == LayoutDirection.Ltr)
                    val gap = layout.regionGap.value * 0.25f
                    if (artworkIsLeft) assertEquals(artwork.right + gap, metadata.left, 1f)
                    else assertEquals(metadata.right + gap, artwork.left, 1f)
                    assertSame(owner, carousel.state)
                    assertTrue(calls.isEmpty() && seeks.isEmpty())
                }
                compose.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(1)
            }
        compose.onNodeWithTag(ArtworkViewerEntryTag).performClick()
        compose.runOnIdle { assertEquals(listOf("artwork"), calls) }
    }

    @Test fun artworkFreeRegionsAreCenteredBoundedAndContainNoColumnGapOrViewer() {
        compose.runOnIdle { snapshot.value = configuration(hidden = listOf(ARTWORK)) }
        content()
        for (choice in ModernLandscapeLayout.entries) for (size in listOf(1280 to 720, 800 to 600)) {
            compose.runOnIdle { preference.value = choice; viewport.value = size }
            compose.onNodeWithTag(DefaultPlayerSection.ARTWORK.id).assertDoesNotExist()
            compose.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(0)
            compose.onNodeWithContentDescription(compose.activity.getString(R.string.player_album_art_for, song.title))
                .assertDoesNotExist()
            compose.runOnIdle {
                val metadata = bounds.getValue(DefaultPlayerSection.METADATA)
                assertEquals(0.dp, layout.artworkSize)
                assertEquals(520.dp, layout.detailsWidth)
                assertEquals(host.center.x, metadata.center.x, 1f)
                assertEquals(layout.detailsWidth.value * 0.25f, metadata.width, 1f)
                assertTrue(bounds.getValue(DefaultPlayerSection.PLAYBACK_CONTROLS).width <= metadata.width)
                if (choice == ModernLandscapeLayout.WIDE_WAVEFORM) {
                    val progress = bounds.getValue(DefaultPlayerSection.PROGRESS)
                    assertEquals(host.left + 4f, progress.left, 1f)
                    assertEquals(host.right - 4f, progress.right, 1f)
                    assertTrue(progress.top >= bounds.getValue(DefaultPlayerSection.PLAYBACK_CONTROLS).bottom)
                }
            }
            assertProtectedActions()
        }
    }

    @Test fun regionOrderingRetainsSiblingIdentityAndWideProgressWhileVerticalRestoresCanonicalOrder() {
        content()
        val order = listOf(DefaultPlayerSection.PROGRESS, DefaultPlayerSection.PLAYBACK_CONTROLS,
            DefaultPlayerSection.METADATA, DefaultPlayerSection.UTILITY_ACTIONS, DefaultPlayerSection.ARTWORK)
        for (choice in ModernLandscapeLayout.entries) {
            compose.runOnIdle { preference.value = choice; snapshot.value = configuration() }
            val previous = compose.runOnIdle { owners.toMap() }
            compose.runOnIdle { snapshot.value = configuration(order = order) }
            compose.runOnIdle {
                val content = order.filter { it != DefaultPlayerSection.ARTWORK &&
                    (choice != ModernLandscapeLayout.WIDE_WAVEFORM || it != DefaultPlayerSection.PROGRESS) }
                assertOrder(content)
                content.forEach { assertSame(previous[it], owners[it]) }
                if (choice == ModernLandscapeLayout.WIDE_WAVEFORM) {
                    assertTrue(bounds.getValue(DefaultPlayerSection.PROGRESS).top >=
                        bounds.getValue(DefaultPlayerSection.UTILITY_ACTIONS).bottom)
                }
                assertTrue(calls.isEmpty() && seeks.isEmpty())
            }
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).assertCountEquals(1)
            slider().performSemanticsAction(SemanticsActions.SetProgress) { it(90_000f) }
            compose.runOnIdle { assertEquals(listOf(90_000), seeks); seeks.clear() }
        }
        val intent = compose.runOnIdle { snapshot.value.layout.toRequest() }
        compose.runOnIdle { viewport.value = 412 to 850 }
        compose.runOnIdle {
            assertEquals(DefaultPlayerArrangement.Vertical, layout.arrangement)
            assertOrder(order)
            assertEquals(intent, snapshot.value.layout.toRequest())
        }
        slider().performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(60_000f) }
        compose.runOnIdle { assertEquals(listOf(60_000), seeks) }
    }

    @Test fun hiddenMetadataAndTimesLeaveOnlyRealSectionsAndSafeProtectedTargets() {
        content()
        val variants = listOf(listOf(ARTWORK, TITLE), listOf(ARTWORK, ARTIST), listOf(ARTWORK, TITLE, ARTIST),
            listOf(ARTWORK, TITLE, ARTIST, ALBUM, ELAPSED_TIME, TOTAL_TIME))
        for (choice in ModernLandscapeLayout.entries) for (hidden in variants) for (badge in listOf(false, true)) {
            compose.runOnIdle { preference.value = choice; snapshot.value = configuration(hidden = hidden, badge = badge) }
            for ((element, text) in listOf(TITLE to song.title, ARTIST to song.artist, ALBUM to song.album)) {
                if (element in hidden) compose.onNodeWithText(text).assertDoesNotExist()
                else compose.onNodeWithText(text).assertExists()
            }
            if (TITLE in hidden && ARTIST in hidden && ALBUM in hidden && !badge) {
                compose.onNodeWithTag(DefaultPlayerSection.METADATA.id).assertDoesNotExist()
            }
            assertProtectedActions()
            compose.runOnIdle {
                val controls = bounds.getValue(DefaultPlayerSection.PLAYBACK_CONTROLS)
                assertTrue(controls.height >= snapshot.value.appearance.controls.size.primarySizeDp * 0.25f - 1f)
                assertTrue(bounds.values.all { it.top >= host.top && it.bottom <= host.bottom + 1f })
            }
        }
    }

    @Test fun shortLargeFontWindowsFallBackToScrollingWithoutOverlappingControls() {
        compose.runOnIdle {
            fontScale.value = 1.8f; viewport.value = 1600 to 1000
            val current = configuration(hidden = listOf(ARTWORK, TITLE))
            snapshot.value = current.copy(appearance = current.appearance.copy(
                layout = current.appearance.layout.copy(density = ModernLayoutDensity.RELAXED)))
            preference.value = ModernLandscapeLayout.WIDE_WAVEFORM
        }
        content()
        compose.runOnIdle { assertEquals(DefaultPlayerArrangement.WideWaveform, layout.arrangement) }
        compose.runOnIdle { viewport.value = 800 to 250 }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.player_play))
            .performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(DefaultPlayerArrangement.Vertical, layout.arrangement)
            assertTrue(layout.scrollVertical)
            assertOrder(listOf(DefaultPlayerSection.METADATA, DefaultPlayerSection.UTILITY_ACTIONS,
                DefaultPlayerSection.PROGRESS, DefaultPlayerSection.PLAYBACK_CONTROLS))
        }
    }

    @Test fun wideTimingRowRemovalChangesActualBoundsWhileKeepingOneWorkingSeekAction() {
        compose.runOnIdle { preference.value = ModernLandscapeLayout.WIDE_WAVEFORM; snapshot.value = configuration(hidden = listOf(ARTWORK)) }
        content()
        val full = compose.runOnIdle { bounds.getValue(DefaultPlayerSection.PROGRESS).height }
        for (hidden in listOf(listOf(ELAPSED_TIME), listOf(TOTAL_TIME), listOf(ELAPSED_TIME, TOTAL_TIME))) {
            compose.runOnIdle { snapshot.value = configuration(hidden = listOf(ARTWORK) + hidden) }
            for ((element, value) in listOf(ELAPSED_TIME to 20_000, TOTAL_TIME to 180_000)) {
                if (element in hidden) compose.onNodeWithText(formatDuration(value)).assertDoesNotExist()
                else compose.onNodeWithText(formatDuration(value)).assertExists()
            }
            compose.runOnIdle {
                assertEquals(DefaultPlayerArrangement.WideWaveform, layout.arrangement)
                val actual = bounds.getValue(DefaultPlayerSection.PROGRESS).height
                if (hidden.size == 2) assertTrue(actual < full) else assertEquals(full, actual, 1f)
                assertTrue(layout.progressRegionHeight >= 48.dp)
            }
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).assertCountEquals(1)
            slider().performSemanticsAction(SemanticsActions.SetProgress) { it(80_000f) }
        }
        compose.runOnIdle { assertEquals(listOf(80_000, 80_000, 80_000), seeks) }
    }

    @Test fun customAdaptivePreviewRemainsReadOnlyAcrossRegionsAndHiddenArtwork() {
        val commits = mutableListOf<Int>()
        val publications = mutableListOf<Int?>()
        val environment = DirectSeekGestureEnvironment({ DirectScrubAuthority(true, 1, 0, true) }) { publications += it }
        val live = DirectSeekGestureControl(environment) { commits += it }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(0.25f), LocalDirectSeekGestureEnvironment provides environment) {
                MaterialTheme {
                    val current = snapshot.value
                    val resolved = resolveDefaultPlayerLayout(1280.dp, 720.dp, appearance = current.appearance,
                        preferredLandscapeLayout = preference.value, layoutConfiguration = current.layout)
                    Box(Modifier.requiredSize(1280.dp, 720.dp).testTag("preview")) {
                        DefaultPlayerPreview(DefaultPlayerPreviewData(song, 20_000, 180_000), current.appearance,
                            resolved, runtimePlan = DefaultPlayerRuntimePlan.from(current, resolved.arrangement))
                    }
                }
            }
        }
        val before = compose.runOnIdle { live.beginDirectTouch(); live.sampleDirectTouch(45_000); publications.toList() }
        for (choice in ModernLandscapeLayout.entries) for (hide in listOf(false, true)) {
            compose.runOnIdle {
                preference.value = choice
                snapshot.value = configuration(hidden = if (hide) listOf(ARTWORK, TITLE, ELAPSED_TIME, TOTAL_TIME) else emptyList(),
                    side = DefaultPlayerRegion.ARTWORK_TRAILING)
            }
            compose.onNodeWithTag("preview").performTouchInput { click(center); swipeUp() }
            compose.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag("preview"))).assertCountEquals(0)
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).assertCountEquals(0)
            compose.runOnIdle { assertEquals(before, publications); assertTrue(commits.isEmpty()) }
        }
        compose.runOnIdle { live.completeDirectTouch(); assertEquals(listOf(45_000), commits); live.dispose() }
    }

    private fun slider() = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
    private fun assertProtectedActions() {
        for (id in listOf(R.string.player_play, R.string.player_previous_song, R.string.player_next_song,
            R.string.player_shuffle_off, R.string.player_repeat_off, R.string.player_more_actions, R.string.player_open_queues)) {
            compose.onAllNodesWithContentDescription(compose.activity.getString(id)).assertCountEquals(1)
            compose.onNodeWithContentDescription(compose.activity.getString(id)).assertHasClickAction()
        }
    }
    private fun assertOrder(order: List<DefaultPlayerSection>) {
        order.zipWithNext().forEach { (before, after) ->
            assertTrue("$before -> $after", bounds.getValue(before).bottom <= bounds.getValue(after).top + 1f)
        }
    }
    private fun assertRect(old: Rect, current: Rect) {
        assertEquals(old.left, current.left, 1f); assertEquals(old.top, current.top, 1f)
        assertEquals(old.right, current.right, 1f); assertEquals(old.bottom, current.bottom, 1f)
    }
    companion object {
        private val song = Song(1, "A long title with enough words to wrap over two lines in a bounded details region",
            "Fixture artist", "Fixture album", 1, 180_000, Uri.parse("content://media/1"), "/fixture/1.flac", "/fixture",
            Uri.parse("content://art/1"))
        private fun configuration(hidden: List<DefaultPlayerElement> = emptyList(), badge: Boolean = true,
            side: DefaultPlayerRegion = DefaultPlayerRegion.ARTWORK_LEADING,
            order: List<DefaultPlayerSection> = DefaultPlayerSection.entries) = DefaultPlayerConfigurationSnapshot(
            ModernPlayerAppearance.Default.copy(layout = ModernLayoutAppearance(showAudioQualityBadge = badge)),
            normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(sections = order.map {
                DefaultPlayerSectionRequest(it.id, if (it == DefaultPlayerSection.ARTWORK) side.id else DefaultPlayerRegion.CONTENT.id)
            }, hiddenElementIds = hidden.map { it.id })).configuration)
    }
}
