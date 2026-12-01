package io.github.rsgarrido.sazanami.ui.player.modern

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.data.Song
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.normalizeDefaultPlayerLayout
import io.github.rsgarrido.sazanami.ui.player.ArtworkViewerEntryTag
import io.github.rsgarrido.sazanami.ui.player.PlayerEndpointBounds
import io.github.rsgarrido.sazanami.ui.player.PlayerMorphHost
import io.github.rsgarrido.sazanami.ui.player.PlayerMorphState
import io.github.rsgarrido.sazanami.ui.player.rememberPlayerMorphState
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Dedicated fixture only: optional/rearranged production layouts remain disabled until Session 5. */
class DefaultPlayerMorphVisibilityTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val structure = mutableStateOf(DefaultPlayerMorphStructure.Legacy)
    private val arrangement = mutableStateOf(DefaultPlayerArrangement.Vertical)
    private val progress = mutableFloatStateOf(1f)
    private val fixtureAppearance = mutableStateOf(ModernPlayerAppearance.Default)
    private var geometry: DefaultPlayerMorphGeometry? = null
    private lateinit var morph: PlayerMorphState
    private lateinit var endpoints: PlayerEndpointBounds
    private lateinit var elements: DefaultPlayerMorphBounds
    private lateinit var carousel: ModernArtworkCarouselPresentation
    private val calls = mutableListOf<String>()
    // Viewer eligibility needs a URI; these ownership assertions do not depend on image decoding.
    private val song = Song(1, "Fixture title", "Fixture artist", "Fixture album", 1, 180_000,
        Uri.parse("content://fixture/1"), "/fixture/1.flac", "/fixture", Uri.parse("content://art/1"))

    @Test fun absentArtworkAndMetadataLeaveNoExpandedGhostsWhilePlayPauseRetainsOneOwner() {
        content()
        awaitGeometry()
        val owners = Triple(morph, endpoints, carousel.state)
        for (profile in DefaultPlayerArrangement.entries) {
            for (hiddenIds in listOf(listOf("artwork"), listOf("title", "artist"), listOf("artwork", "title", "artist"))) {
                compose.runOnIdle {
                    arrangement.value = profile
                    structure.value = hidden(*hiddenIds.toTypedArray())
                    progress.floatValue = 1f
                }
                awaitGeometry()
                compose.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(if ("artwork" in hiddenIds) 0 else 1)
                compose.onAllNodesWithText(song.title).assertCountEquals(if ("title" in hiddenIds) 0 else 1)
                compose.onAllNodesWithText(song.artist).assertCountEquals(if ("artist" in hiddenIds) 0 else 1)
                compose.onAllNodesWithContentDescription(text(R.string.player_play)).assertCountEquals(1)
                if (hiddenIds.size == 3) compose.onAllNodes(hasClickAction()).assertCountEquals(1)
                compose.onNodeWithContentDescription(text(R.string.player_play)).performClick()
                compose.runOnIdle {
                    assertSame(owners.first, morph); assertSame(owners.second, endpoints)
                    assertSame(owners.third, carousel.state)
                    assertEquals("play", calls.last())
                    assertTrue(calls.all { it == "play" })
                }
            }
        }
    }

    @Test fun partialMetadataHasOneCombinedOwnerAndOnlyVisibleArtistCanNavigate() {
        content()
        for (child in listOf("title", "artist")) {
            compose.runOnIdle { structure.value = hidden(child); progress.floatValue = 1f }
            awaitGeometry()
            if (child == "title") {
                compose.runOnIdle { progress.floatValue = .99f }
                val before = compose.onNodeWithText(song.artist).fetchSemanticsNode().boundsInRoot.top
                compose.runOnIdle { progress.floatValue = 1f }
                val after = compose.onNodeWithText(song.artist).fetchSemanticsNode().boundsInRoot.top
                assertTrue("The removed title must not leave a final-frame position jump", kotlin.math.abs(after - before) <= 2f)
            }
            compose.onAllNodesWithText(song.title).assertCountEquals(if (child == "title") 0 else 1)
            compose.onAllNodesWithText(song.artist).assertCountEquals(if (child == "artist") 0 else 1)
            if (child == "title") compose.onNode(hasText(song.artist) and hasClickAction()).performClick()
            else compose.onAllNodes(hasText(song.artist) and hasClickAction()).assertCountEquals(0)
        }
        compose.runOnIdle { assertEquals(listOf("artist"), calls) }
    }

    @Test fun sourceOnlyFallbackSurvivesReversalResizeAndBecomingVisibleAgainWithoutReplacingOwners() {
        content()
        awaitGeometry()
        compose.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(1)
        val owner = morph
        compose.runOnIdle { structure.value = hidden("artwork", "title", "artist") }
        awaitGeometry()
        repeat(2) {
            for (p in listOf(0f, .3f, .8f, .4f, 1f, .6f, 0f)) {
                compose.runOnIdle { progress.floatValue = p }
                compose.runOnIdle {
                    val g = geometry!!
                    assertFalse(g.artworkHasDestination)
                    assertEquals(1f - p, defaultMorphSourceAlpha(false, p), 0f)
                    assertSame(owner, morph)
                    assertTrue(calls.isEmpty())
                }
                // No viewer action is appropriate even while the source is still fading visually.
                compose.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(0)
            }
        }
        compose.runOnIdle { arrangement.value = DefaultPlayerArrangement.WideWaveform; progress.floatValue = .5f }
        awaitGeometry()
        compose.runOnIdle { structure.value = DefaultPlayerMorphStructure.Legacy; progress.floatValue = 1f }
        awaitGeometry()
        compose.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(1)
        compose.onAllNodesWithText(song.title).assertCountEquals(1)
        compose.onNodeWithTag(ArtworkViewerEntryTag).performClick()
        compose.runOnIdle { assertEquals(listOf("artwork"), calls); assertSame(owner, morph) }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun decoratedArtworkFadesWithTheFloatingOwnerAndLeavesNoBorderWhenAbsent() {
        fixtureAppearance.value = ModernPlayerAppearance.Default.let { base ->
            base.copy(artwork = base.artwork.copy(
                cornerRounding = ModernArtworkCornerRounding.GENEROUS,
                borderThickness = ModernArtworkBorderThickness.THICK,
                borderColorMode = ModernArtworkBorderColorMode.CUSTOM,
                borderColorArgb = 0xFFFF00FFL
            ))
        }
        content()
        awaitGeometry()
        fun strongestBorderChroma(): Float {
            val pixels = compose.onNodeWithTag("morph-visibility-host").captureToImage().toPixelMap()
            var strongest = 0f
            for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
                val color = pixels[x, y]
                strongest = maxOf(strongest, minOf(color.red, color.blue) - color.green)
            }
            return strongest
        }
        val expanded = strongestBorderChroma()
        assertTrue("The expanded floating artwork draws the selected border", expanded > .85f)
        compose.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(1)
        compose.runOnIdle { progress.floatValue = .5f }
        val intermediate = strongestBorderChroma()
        assertTrue(intermediate > .20f && intermediate < expanded)
        compose.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(0)
        compose.runOnIdle { progress.floatValue = 0f }
        assertTrue("The mini artwork has the original untreated edge", strongestBorderChroma() < .15f)
        compose.runOnIdle { progress.floatValue = .5f }
        assertEquals(intermediate, strongestBorderChroma(), .03f)

        compose.runOnIdle { progress.floatValue = 1f }
        val middle = compose.runOnIdle { geometry!!.artwork.center.x.toInt() }
        compose.runOnIdle {
            carousel.state.startDrag()
            carousel.state.dragBy(-carousel.state.artworkWidthPx / 2f)
        }
        val pages = compose.onNodeWithTag("morph-visibility-host").captureToImage().toPixelMap()
        fun hasBorder(fromX: Int, toX: Int): Boolean = (0 until pages.height).any { y ->
            (fromX until toX).any { x ->
                val color = pages[x, y]
                minOf(color.red, color.blue) - color.green > .25f
            }
        }
        assertTrue("The outgoing artwork keeps the preset border", hasBorder(0, middle))
        assertTrue("The incoming artwork uses the same preset border", hasBorder(middle, pages.width))
        compose.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(0)
        compose.runOnIdle {
            carousel.state.resetForSongChange()
            progress.floatValue = .5f
        }

        compose.runOnIdle { structure.value = hidden("artwork") }
        awaitGeometry()
        assertTrue("The source-only fade draws no expanded border", strongestBorderChroma() < .15f)
        compose.runOnIdle { progress.floatValue = 1f }
        assertTrue("An absent destination draws no border", strongestBorderChroma() < .15f)
        compose.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(0)
    }

    @Test fun clearingMeasurementsRefreshesUnmovedPlaceholdersWithoutReplacingTheHost() {
        content()
        awaitGeometry()
        val owner = endpoints
        val before = geometry
        repeat(2) {
            compose.runOnIdle { elements.clearExpanded() }
            awaitGeometry()
            compose.runOnIdle {
                assertSame(owner, endpoints)
                assertEquals(before, geometry)
                assertTrue(calls.isEmpty())
            }
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    private fun content() = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(.25f)) {
            MaterialTheme {
                morph = rememberPlayerMorphState()
                val width = if (arrangement.value == DefaultPlayerArrangement.Vertical) 412.dp else 1200.dp
                val height = if (arrangement.value == DefaultPlayerArrangement.Vertical) 850.dp else 720.dp
                val appearance = fixtureAppearance.value
                val layout = resolveDefaultPlayerLayout(width, height, appearance = appearance,
                    preferredLandscapeLayout = if (arrangement.value == DefaultPlayerArrangement.WideWaveform)
                        ModernLandscapeLayout.WIDE_WAVEFORM else ModernLandscapeLayout.BALANCED)
                Box(Modifier.requiredSize(width, height)
                    .consumeWindowInsets(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout))) {
                    PlayerMorphHost(morph, Modifier.fillMaxSize().testTag("morph-visibility-host"),
                        layoutBoundary = layout to structure.value) { bounds ->
                        endpoints = bounds
                        elements = remember(bounds) { DefaultPlayerMorphBounds { bounds.layoutFrame } }
                        elements.configure(structure.value)
                        val measurements = elements.expandedMeasurements()
                        // Real onGloballyPositioned callbacks, in the host's root-coordinate frame.
                        Box(Modifier.offset(y = height - 72.dp).size(width, 72.dp).onGloballyPositioned {
                            bounds.updateMini(it.boundsInRoot()); elements.updateMiniSurface(it.boundsInRoot())
                        })
                        Box(Modifier.offset(8.dp, height - 64.dp).size(56.dp).onGloballyPositioned {
                            elements.updateMiniArtwork(it.boundsInRoot())
                        })
                        Box(Modifier.offset(76.dp, height - 62.dp).size(200.dp, 44.dp).onGloballyPositioned {
                            elements.updateMiniText(it.boundsInRoot())
                        })
                        Box(Modifier.offset(width - 60.dp, height - 60.dp).size(48.dp).onGloballyPositioned {
                            elements.updateMiniPlayPause(it.boundsInRoot())
                        })
                        val next = song.copy(id = 2L, title = "Neighbor", albumArtUri = null)
                            .takeIf { appearance.artwork.borderThickness != ModernArtworkBorderThickness.OFF }
                        carousel = rememberModernArtworkCarouselPresentation(song, null, next,
                            { calls += "previous" }, { calls += "next" })
                        geometry = resolveDefaultPlayerMorphGeometry(progress.floatValue, bounds, elements)
                        SideEffect {
                            geometry?.carouselFallbackWidthPx?.let { carousel.state.updateArtworkWidth(it.toInt().coerceAtLeast(1)) }
                        }
                        val style = ModernPlayerDefaults.style()
                        DefaultPlayerMorph(progress.floatValue, geometry, carousel, ModernArtworkTransitionStyle.SLIDE,
                            false, { calls += "play" }, style, appearance, ModernArtworkPalette.fallback(style.accentColor), null,
                            onOpenArtistClick = { calls += "artist" }, onViewArtwork = { calls += "artwork" }) { visual ->
                            DefaultPlayerPresentation(appearance, layout,
                                artwork = {
                                    if (structure.value.artworkVisible) Box(Modifier.size(layout.artworkSize)
                                        .onGloballyPositioned {
                                            carousel.state.updateArtworkWidth(it.size.width)
                                            measurements.artwork(it.boundsInRoot())
                                        }.hiddenFromDefaultMorph(visual.isReady))
                                },
                                metadata = {
                                    if (structure.value.metadata.hasDestination) Box(Modifier.fillMaxWidth().height(64.dp)
                                        .onGloballyPositioned { measurements.metadata(it.boundsInRoot()) }
                                        .hiddenFromDefaultMorph(visual.isReady))
                                },
                                utilityActions = {}, progress = {},
                                controls = { Box(Modifier.size(80.dp)
                                    .onGloballyPositioned { measurements.playPause(it.boundsInRoot()) }
                                    .hiddenFromDefaultMorph(visual.isReady)) }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun awaitGeometry() {
        compose.waitUntil(5_000) {
            geometry?.let { it.artworkHasDestination == structure.value.artworkVisible &&
                it.metadataVisibility == structure.value.metadata && elements.hasRequiredElements } == true
        }
        compose.waitForIdle()
        compose.runOnIdle {
            if (structure.value.artworkVisible) {
                assertTrue("Visible artwork requires a current measured destination",
                    elements.artworkDestination is DefaultMorphDestination.Measured)
            } else {
                assertEquals(DefaultMorphDestination.Absent, elements.artworkDestination)
            }
        }
    }
    private fun text(id: Int) = compose.activity.getString(id)
    private fun hidden(vararg ids: String) = DefaultPlayerMorphStructure(
        normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(hiddenElementIds = ids.toList())).configuration)
}
