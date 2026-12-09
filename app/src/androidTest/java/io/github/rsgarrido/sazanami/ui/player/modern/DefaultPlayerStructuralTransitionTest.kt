package io.github.rsgarrido.sazanami.ui.player.modern

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.data.Song
import io.github.rsgarrido.sazanami.player.RepeatMode
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.normalizeDefaultPlayerLayout
import io.github.rsgarrido.sazanami.ui.player.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Uses the real expanded visual adapter and holds its actual placement callbacks before publishing. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalTestApi::class)
class DefaultPlayerStructuralTransitionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val song = Song(1, "Fixture title", "Fixture artist", "Fixture album", 1, 180_000,
        Uri.parse("content://fixture/1"), "/fixture/1.flac", "/fixture", Uri.parse("content://art/1"))
    private val legacy = DefaultPlayerConfigurationSnapshot.fromLegacy(ModernPlayerAppearance.Default.copy(
        background = ModernBackgroundAppearance(style = ModernBackgroundStyle.PURE_BLACK),
        artwork = ModernArtworkAppearance(fit = ModernArtworkFit.SHOW_FULL)))
    private val committed = mutableStateOf(legacy)
    private val wide = mutableStateOf(false)
    private val calls = mutableListOf<String>()
    private val held = mutableMapOf<String, () -> Unit>()
    private var holdMeasurements = false
    private lateinit var morph: PlayerMorphState
    private lateinit var endpointBounds: PlayerEndpointBounds
    private lateinit var morphBounds: DefaultPlayerMorphBounds
    private lateinit var carousel: ModernArtworkCarouselPresentation
    private lateinit var applied: DefaultPlayerConfigurationSnapshot
    private lateinit var publisher: DefaultPlayerMorphBounds.ExpandedMeasurements
    private var geometry: DefaultPlayerMorphGeometry? = null
    private var ownsExpandedWhilePending = false

    @Test fun delayedRevisionsKeepOneVisibleAndInteractiveOwnerUntilCurrentMeasurementsArrive() {
        content()
        awaitGeometry()
        val (firstPublisher, firstGeometry, endpointOwner) = compose.runOnIdle {
            Triple(publisher, requireNotNull(geometry), endpointBounds)
        }
        val carouselOwner = compose.runOnIdle { carousel.state }

        val albumOnly = request("artwork", "title", "artist", reorder = true, badge = false)
        applyHolding(albumOnly)
        assertPending(albumOnly, artwork = false, metadata = false)
        assertExpandedOwners(artwork = false, title = false, artist = false)
        assertFalse("Hidden artwork must not draw while the new structure is pending",
            hasArtworkPixels(compose.onNodeWithTag("expanded-content")))
        compose.onNodeWithText(song.album).assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription(text(R.string.player_play)).performClick()
        compose.onNodeWithContentDescription(text(R.string.player_more_actions)).performClick()
        compose.onNodeWithContentDescription(text(R.string.player_open_queues)).performClick()
        compose.runOnIdle {
            firstPublisher.artwork(firstGeometry.artwork)
            firstPublisher.metadata(firstGeometry.text)
            firstPublisher.playPause(firstGeometry.playPause)
            assertEquals(DefaultMorphDestination.Pending, morphBounds.playPauseDestination)
            assertEquals(listOf("album", "play", "more", "queue"), calls)
        }
        releaseMeasurements()
        awaitGeometry()
        assertExpandedOwners(artwork = false, title = false, artist = false)

        val titleOnly = request("artist", reorder = true)
        applyHolding(titleOnly, resize = true)
        assertPending(titleOnly, artwork = true, metadata = true)
        assertExpandedOwners(artwork = true, title = true, artist = false)
        assertArtworkDrawn()
        // Advance with measurements still withheld, independently of Compose's normal layout timing.
        compose.mainClock.advanceTimeBy(96)
        assertPending(titleOnly, artwork = true, metadata = true)
        compose.onNodeWithTag(ArtworkViewerEntryTag).performClick()
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(45_000f) }
        releaseMeasurements()
        awaitGeometry()
        assertExpandedOwners(artwork = true, title = true, artist = false)
        assertArtworkDrawn()
        compose.onNodeWithTag(ArtworkViewerEntryTag).performClick()

        applyHolding(legacy)
        assertPending(legacy, artwork = true, metadata = true)
        compose.runOnIdle {
            // Returning to the same structure value does not renew an old callback lease.
            firstPublisher.artwork(firstGeometry.artwork)
            firstPublisher.metadata(firstGeometry.text)
            firstPublisher.playPause(firstGeometry.playPause)
            assertEquals(DefaultMorphDestination.Pending, morphBounds.playPauseDestination)
            assertSame(endpointOwner, endpointBounds)
            assertSame(carouselOwner, carousel.state)
        }
        assertExpandedOwners(artwork = true, title = true, artist = true)
        compose.onNode(hasText(song.artist) and hasClickAction()).performClick()
        releaseMeasurements()
        awaitGeometry()
        assertExpandedOwners(artwork = true, title = true, artist = true)
        compose.onNodeWithContentDescription(text(R.string.player_play)).performClick()
        compose.runOnIdle {
            assertEquals(listOf("album", "play", "more", "queue", "artwork", "seek:45000", "artwork",
                "artist", "play"), calls)
        }
    }

    @Test fun reversalDefersTheLatestRequestUntilCollapseAndAppliesWithTheExpandedSubtreeGone() {
        content()
        awaitGeometry()
        val endpointOwner = compose.runOnIdle { endpointBounds }
        val first = request("artwork")
        val latest = request("title", "artist", "album", reorder = true) // badge-only metadata
        compose.runOnIdle { morph.updateProgressFromDrag(.65f); committed.value = first }
        compose.runOnIdle { assertEquals(legacy, applied); morph.updateProgressFromDrag(.85f) }
        compose.runOnIdle { committed.value = latest; wide.value = true }
        compose.runOnIdle {
            assertEquals(legacy, applied)
            assertTrue(morph.isDragging)
            morph.collapse()
        }
        compose.waitUntil(5_000) { applied == latest && morph.isCollapsedAndIdle }
        compose.onNodeWithTag("expanded-content").assertDoesNotExist()
        compose.runOnIdle {
            assertSame(endpointOwner, endpointBounds)
            assertEquals(DefaultMorphDestination.Absent, morphBounds.metadataDestination)
            assertTrue(calls.isEmpty())
            morph.expand()
        }
        awaitGeometry()
        assertExpandedOwners(artwork = true, title = false, artist = false)
        compose.onNodeWithText(song.album).assertDoesNotExist()
        compose.runOnIdle { assertTrue(calls.isEmpty()); assertEquals(latest, applied) }
    }

    @Test fun activeCarouselDefersARequestUsingTheExistingOwnerAndAppliesWhenItSettles() {
        content()
        awaitGeometry()
        val next = request("artwork")
        compose.runOnIdle { carousel.state.startDrag(); committed.value = next }
        compose.runOnIdle {
            assertEquals(legacy, applied)
            carousel.state.resetForSongChange()
        }
        compose.waitUntil(5_000) { applied == next }
        awaitGeometry()
        assertExpandedOwners(artwork = false, title = true, artist = true)
        compose.runOnIdle { assertTrue(calls.isEmpty()) }
    }

    private fun content() = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(.25f)) {
            MaterialTheme {
                val player = rememberPlayerMorphState(PlayerPresentation.Expanded)
                val lyrics = rememberPlayerLyricsTransitionState(false) {}
                val pages = rememberModernArtworkCarouselPresentation(song, null, null,
                    { calls += "previous" }, { calls += "next" })
                val snapshot = rememberAppliedDefaultPlayerConfiguration(committed.value, player) {
                    !player.shouldComposeExpanded || pages.state.isIdle
                }
                val structure = remember(snapshot) { DefaultPlayerMorphStructure.from(snapshot) }
                val width = if (wide.value) 1280.dp else 412.dp
                val height = if (wide.value) 720.dp else 850.dp
                val layout = resolveDefaultPlayerLayout(width, height, appearance = snapshot.appearance,
                    preferredLandscapeLayout = ModernLandscapeLayout.WIDE_WAVEFORM, layoutConfiguration = snapshot.layout)
                val plan = DefaultPlayerRuntimePlan.from(snapshot, layout.arrangement)
                SideEffect { morph = player; carousel = pages; applied = snapshot }
                Box(Modifier.requiredSize(width, height)
                    .consumeWindowInsets(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout))) {
                    PlayerMorphHost(player, Modifier.fillMaxSize(), layoutBoundary = layout to structure) { endpoints ->
                        val elements = remember(endpoints) { DefaultPlayerMorphBounds { endpoints.layoutFrame } }
                        elements.configure(structure)
                        val currentGeometry = if (player.shouldComposeExpanded) {
                            resolveDefaultPlayerMorphGeometry(player.progress, endpoints, elements)
                        } else null
                        SideEffect {
                            endpointBounds = endpoints
                            morphBounds = elements
                            geometry = currentGeometry
                        }
                        MiniMeasurements(width, height, endpoints, elements)
                        if (player.shouldComposeExpanded) {
                            DisposableEffect(elements) { onDispose { elements.clearExpanded() } }
                            val currentPublisher = elements.expandedMeasurements()
                            val delivery = remember(currentPublisher) { delayedPublisher(currentPublisher) }
                            SideEffect {
                                publisher = currentPublisher
                                currentGeometry?.carouselFallbackWidthPx?.let {
                                    pages.state.updateArtworkWidth(it.toInt().coerceAtLeast(1))
                                }
                            }
                            val style = ModernPlayerDefaults.style().copy(artworkContainerColor = Color.Magenta)
                            val palette = ModernArtworkPalette.fallback(style.accentColor)
                            DefaultPlayerMorph(player.progress, currentGeometry, pages,
                                ModernArtworkTransitionStyle.SLIDE, false, { calls += "play" },
                                style, snapshot.appearance, palette, null,
                                onOpenArtistClick = { calls += "artist" },
                                onViewArtwork = { calls += "artwork" },
                                showExpandedWhileMeasuring = player.settledPresentation == PlayerPresentation.Expanded,
                                persistentContentPadding = layout.takeIf { it.scrollVertical }?.foregroundPadding
                            ) { visual ->
                                SideEffect { ownsExpandedWhilePending = visual.expandedOwnsPersistentContent }
                                ModernExpandedPlayer(
                                    currentSong = song, appearance = snapshot.appearance, artworkPalette = palette,
                                    isPlaying = false, isShuffleEnabled = false, repeatMode = RepeatMode.OFF,
                                    currentPosition = 20_000, duration = 180_000, isCurrentSongFavorite = false,
                                    onPlayPauseClick = { calls += "play" }, onPreviousClick = {}, onNextClick = {},
                                    onSeekChange = { calls += "seek:$it" }, onShuffleClick = {}, onRepeatClick = {},
                                    onCollapseClick = player::collapse,
                                    onOpenArtistClick = { calls += "artist" }, onOpenAlbumClick = { calls += "album" },
                                    onViewArtwork = { calls += "artwork" },
                                    playerMorphState = player, lyricsTransitionState = lyrics,
                                    onOpenUpNextClick = { calls += "queue" },
                                    onToggleFavoriteClick = {}, onOpenMoreClick = { calls += "more" },
                                    modifier = Modifier.testTag("expanded-content"), style = style,
                                    defaultPlayerLayout = layout, expandedMeasurements = delivery,
                                    defaultMorphVisualState = visual, carouselPresentation = pages, runtimePlan = plan
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable private fun MiniMeasurements(width: Dp, height: Dp, endpoints: PlayerEndpointBounds,
        elements: DefaultPlayerMorphBounds) {
        Box(Modifier.offset(y = height - 72.dp).size(width, 72.dp).onGloballyPositioned {
            val rect = it.defaultPlayerDestinationBounds(true)
            endpoints.updateMini(rect)
            elements.updateMiniSurface(rect)
        })
        Box(Modifier.offset(8.dp, height - 64.dp).size(56.dp).onGloballyPositioned {
            elements.updateMiniArtwork(it.defaultPlayerDestinationBounds(true))
        })
        Box(Modifier.offset(76.dp, height - 62.dp).size(200.dp, 44.dp).onGloballyPositioned {
            elements.updateMiniText(it.defaultPlayerDestinationBounds(true))
        })
        Box(Modifier.offset(width - 60.dp, height - 60.dp).size(48.dp).onGloballyPositioned {
            elements.updateMiniPlayPause(it.defaultPlayerDestinationBounds(true))
        })
    }

    private fun delayedPublisher(current: DefaultPlayerMorphBounds.ExpandedMeasurements):
        DefaultPlayerMorphBounds.ExpandedMeasurements {
        fun deliver(name: String, update: () -> Unit) {
            if (holdMeasurements) held[name] = update else update()
        }
        return DefaultPlayerMorphBounds.ExpandedMeasurements(current.identity,
            { rect -> deliver("artwork") { current.artwork(rect) } },
            { rect -> deliver("metadata") { current.metadata(rect) } },
            { rect -> deliver("playPause") { current.playPause(rect) } })
    }

    private fun applyHolding(value: DefaultPlayerConfigurationSnapshot, resize: Boolean = false) {
        compose.runOnIdle {
            holdMeasurements = true
            held.clear()
            committed.value = value
            if (resize) wide.value = true
        }
        compose.waitUntil(5_000) { applied == value && ownsExpandedWhilePending }
    }

    private fun assertPending(value: DefaultPlayerConfigurationSnapshot, artwork: Boolean, metadata: Boolean) {
        compose.runOnIdle {
            assertEquals(DefaultPlayerMorphStructure.from(value), morphBounds.structure)
            assertNull(geometry)
            assertTrue(ownsExpandedWhilePending)
            assertEquals(if (artwork) DefaultMorphDestination.Pending else DefaultMorphDestination.Absent,
                morphBounds.artworkDestination)
            assertEquals(if (metadata) DefaultMorphDestination.Pending else DefaultMorphDestination.Absent,
                morphBounds.metadataDestination)
            assertEquals(DefaultMorphDestination.Pending, morphBounds.playPauseDestination)
        }
    }

    private fun releaseMeasurements() = compose.runOnIdle {
        assertTrue("The fixture must have measured the protected play/pause destination", "playPause" in held)
        if (morphBounds.structure.artworkVisible) assertTrue("artwork" in held)
        if (morphBounds.structure.metadata.hasDestination) assertTrue("metadata" in held)
        holdMeasurements = false
        held.values.forEach { it() }
        held.clear()
    }

    private fun awaitGeometry() {
        compose.waitUntil(5_000) { geometry != null && morphBounds.hasRequiredElements && !ownsExpandedWhilePending }
        compose.waitForIdle()
    }

    private fun assertExpandedOwners(artwork: Boolean, title: Boolean, artist: Boolean) {
        compose.onAllNodesWithTag(ArtworkViewerEntryTag).assertCountEquals(if (artwork) 1 else 0)
        compose.onAllNodesWithContentDescription(compose.activity.getString(R.string.player_album_art_for, song.title),
            useUnmergedTree = true).assertCountEquals(if (artwork) 1 else 0)
        compose.onAllNodes(hasText(song.title), useUnmergedTree = false).assertCountEquals(if (title) 1 else 0)
        compose.onAllNodes(hasText(song.artist) and hasClickAction()).assertCountEquals(if (artist) 1 else 0)
        compose.onAllNodesWithContentDescription(text(R.string.player_play), useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithContentDescription(text(R.string.player_play)).assertIsDisplayed().assertHasClickAction()
    }

    private fun assertArtworkDrawn() {
        assertTrue("The artwork surface must draw while the action is offered",
            hasArtworkPixels(compose.onNodeWithTag(ArtworkViewerEntryTag)))
    }

    private fun hasArtworkPixels(node: SemanticsNodeInteraction): Boolean {
        val pixels = node.captureToImage().toPixelMap()
        return (0 until pixels.height).any { y ->
            (0 until pixels.width).any { x ->
                val color = pixels[x, y]
                color.red > .8f && color.blue > .8f && color.green < .2f
            }
        }
    }

    private fun request(vararg hidden: String, reorder: Boolean = false, badge: Boolean = true):
        DefaultPlayerConfigurationSnapshot {
        val defaults = DefaultPlayerLayoutRequest()
        return legacy.copy(
            appearance = legacy.appearance.copy(layout = ModernLayoutAppearance(showAudioQualityBadge = badge)),
            layout = normalizeDefaultPlayerLayout(defaults.copy(hiddenElementIds = hidden.toList(),
                sections = if (reorder) defaults.sections.reversed() else defaults.sections)).configuration
        )
    }

    private fun text(id: Int) = compose.activity.getString(id)
}
