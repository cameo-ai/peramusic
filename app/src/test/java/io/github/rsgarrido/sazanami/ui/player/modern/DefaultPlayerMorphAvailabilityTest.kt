package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import io.github.rsgarrido.sazanami.player.customization.*
import io.github.rsgarrido.sazanami.ui.player.PlayerEndpointBounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test

class DefaultPlayerMorphAvailabilityTest {
    @Test fun expectedArtworkAndMetadataStayPendingUntilMeasuredAndPlayPauseIsAlwaysRequired() {
        val f = Fixture()
        assertEquals(DefaultMorphDestination.Pending, f.elements.artworkDestination)
        f.publisher.playPause(play)
        f.publisher.metadata(text)
        assertNull(f.geometry())
        f.publisher.artwork(art)
        assertTrue(f.elements.artworkDestination is DefaultMorphDestination.Measured)
        assertNotNull(f.geometry())

        val hidden = Fixture(structure("artwork", "title", "artist", "play_pause"))
        assertEquals(DefaultMorphDestination.Absent, hidden.elements.artworkDestination)
        assertEquals(DefaultMorphDestination.Absent, hidden.elements.metadataDestination)
        assertEquals(DefaultMorphDestination.Pending, hidden.elements.playPauseDestination)
        assertNull(hidden.geometry())
        hidden.publisher.playPause(play)
        assertTrue(hidden.elements.hasRequiredElements)
        assertNotNull(hidden.geometry())
    }

    @Test fun absentDestinationsDoNotBlockOtherEndpointsOrAcceptMeasurements() {
        for (hidden in listOf(listOf("artwork"), listOf("title", "artist"), listOf("artwork", "title", "artist"))) {
            val f = Fixture(structure(*hidden.toTypedArray()))
            f.publish()
            val geometry = f.geometry()!!
            assertEquals("artwork" !in hidden, geometry.artworkHasDestination)
            assertEquals("title" !in hidden || "artist" !in hidden, geometry.metadataVisibility.hasDestination)
            if ("artwork" in hidden) {
                f.publisher.artwork(art)
                assertNull(f.elements.expandedArtwork)
                assertEquals(DefaultMorphDestination.Absent, f.elements.artworkDestination)
            }
            if ("title" in hidden && "artist" in hidden) {
                f.publisher.metadata(text)
                assertNull(f.elements.expandedText)
                assertEquals(DefaultMorphDestination.Absent, f.elements.metadataDestination)
            }
            assertEquals(geometry, f.geometry())
        }
    }

    @Test fun invalidRectsArePendingAndOnlyCompatibleCompleteSnapshotsCanBeRetained() {
        val f = Fixture()
        f.publish()
        val previous = f.geometry()
        for (invalid in listOf(Rect.Zero, Rect(Float.NaN, 0f, 10f, 10f),
            Rect(-Float.MAX_VALUE, 0f, Float.MAX_VALUE, 10f))) {
            f.publisher.artwork(invalid)
            assertEquals(DefaultMorphDestination.Pending, f.elements.artworkDestination)
            assertFalse(f.elements.hasRequiredElements)
            assertEquals(previous, f.geometry())
        }
        f.elements.configure(structure("artwork"))
        assertNull(f.geometry()) // A structurally incompatible cache is never a pending fallback.
        val current = f.elements.expandedMeasurements()
        current.playPause(play)
        current.metadata(text)
        val hidden = f.geometry()!!
        assertEquals(miniArt, hidden.artwork)
        assertFalse(hidden.artworkHasDestination)
        f.elements.configure(DefaultPlayerMorphStructure.Legacy)
        val restored = f.elements.expandedMeasurements()
        restored.metadata(text)
        restored.playPause(play)
        assertEquals(DefaultMorphDestination.Pending, f.elements.artworkDestination)
        assertNull(f.geometry())
        restored.artwork(art)
        assertEquals(previous, f.geometry())
    }

    @Test fun oldPublishersAreRejectedAcrossConfigurationChangesAndReturningToAnEarlierIdentity() {
        val f = Fixture()
        f.publish()
        val old = f.publisher
        f.elements.configure(structure("artwork"))
        val hidden = f.elements.expandedMeasurements()
        assertNotEquals(old.identity, hidden.identity)
        old.artwork(art); old.metadata(text); old.playPause(play)
        assertEquals(DefaultMorphDestination.Pending, f.elements.metadataDestination)
        assertNull(f.geometry())
        hidden.metadata(text); hidden.playPause(play)
        assertNotNull(f.geometry())
        f.elements.configure(DefaultPlayerMorphStructure.Legacy)
        old.artwork(art); old.metadata(text); old.playPause(play)
        hidden.metadata(text); hidden.playPause(play)
        assertEquals(DefaultMorphDestination.Pending, f.elements.playPauseDestination)
        assertNull(f.geometry())
        f.elements.expandedMeasurements().apply { artwork(art); metadata(text); playPause(play) }
        assertTrue(f.geometry()!!.artworkHasDestination)
    }

    @Test fun typographyRevisionRetiresOldMetadataPublishers() {
        val f = Fixture()
        f.publish()
        assertNotNull(f.geometry())
        val appearance = ModernPlayerAppearance.Default.copy(
            metadata = ModernMetadataAppearance(size = ModernMetadataSize.LARGE, spacing = ModernMetadataSpacing.SPACIOUS)
        )
        f.elements.configure(DefaultPlayerMorphStructure.from(DefaultPlayerConfigurationSnapshot.fromLegacy(appearance)))
        val current = f.elements.expandedMeasurements()
        assertNotEquals(f.publisher.identity, current.identity)
        current.artwork(art)
        current.playPause(play)
        f.publisher.metadata(text)
        assertEquals(DefaultMorphDestination.Pending, f.elements.metadataDestination)
        assertNull(f.geometry())
        val tallerText = Rect(text.left, text.top, text.right, text.bottom + 24f)
        current.metadata(tallerText)
        assertEquals(tallerText, f.geometry(1f)?.text)
    }

    @Test fun clearingTheExpandedLifetimeRetiresItsCallbacksWithoutChangingTheStructure() {
        val f = Fixture()
        f.publish()
        assertNotNull(f.geometry())
        f.elements.clearExpanded()
        f.publish() // The old composition can no longer refill the cleared snapshot.
        assertNull(f.geometry())
        f.elements.expandedMeasurements().apply { artwork(art); metadata(text); playPause(play) }
        assertNotNull(f.geometry())
    }

    @Test fun reorderedAndRelocatedSectionsRequireFreshDestinationsEvenWithUnchangedHostGeometry() {
        val f = Fixture()
        f.publish()
        val legacy = DefaultPlayerLayoutConfiguration.legacyEquivalent().toRequest()
        val alternatives = listOf(
            legacy.copy(sections = legacy.sections.reversed()),
            legacy.copy(sections = legacy.sections.map {
                if (it.sectionId == "artwork") it.copy(regionId = "artwork_trailing") else it
            })
        )
        for (request in alternatives) {
            val frame = f.endpoints.layoutFrame
            f.elements.configure(DefaultPlayerMorphStructure(normalizeDefaultPlayerLayout(request).configuration))
            assertSame(frame, f.endpoints.layoutFrame)
            assertNull(f.geometry())
            val publisher = f.elements.expandedMeasurements()
            val movedArt = Rect(570f, 16f, 970f, 416f)
            publisher.artwork(movedArt); publisher.metadata(Rect(16f, 200f, 536f, 280f))
            assertNull(f.geometry())
            publisher.playPause(Rect(230f, 450f, 310f, 530f))
            assertEquals(movedArt, f.geometry(1f)!!.artwork)
            assertEquals(interpolateMorphRect(miniArt, movedArt, .5f), f.geometry()!!.artwork)
        }
    }

    @Test fun structuralIdentityIsValueBasedAndExcludesPureColorAndPresetSelectionData() {
        val snapshot = DefaultPlayerConfigurationSnapshot.fromLegacy(ModernPlayerAppearance.Default)
        val first = DefaultPlayerMorphStructure.from(snapshot)
        assertEquals(DefaultPlayerMorphStructure.Legacy, first)
        val colorOnly = snapshot.copy(appearance = snapshot.appearance.copy(
            background = snapshot.appearance.background.copy(style = ModernBackgroundStyle.PURE_BLACK),
            controls = snapshot.appearance.controls.copy(accent = ModernControlAccent.ALBUM_DERIVED),
            seekbar = snapshot.appearance.seekbar.copy(colorMode = ModernSeekbarColorMode.APP_ACCENT)
        ))
        assertEquals(first, DefaultPlayerMorphStructure.from(colorOnly))
        val equivalent = normalizeDefaultPlayerLayout(snapshot.layout.toRequest().copy(
            hiddenElementIds = listOf("unknown", "play_pause")
        )).configuration
        assertEquals(first, DefaultPlayerMorphStructure.from(snapshot.copy(layout = equivalent)))
        assertNotEquals(first, DefaultPlayerMorphStructure.from(snapshot.copy(appearance =
            snapshot.appearance.copy(layout = snapshot.appearance.layout.copy(metadataAlignment = ModernMetadataAlignment.CENTER)))))
        val f = Fixture(first)
        f.publish()
        val publisher = f.elements.expandedMeasurements()
        f.elements.configure(DefaultPlayerMorphStructure.from(colorOnly))
        assertEquals(publisher.identity, f.elements.expandedMeasurements().identity)
        publisher.metadata(text.translate(0f, 10f))
        assertEquals(text.translate(0f, 10f), f.geometry(1f)!!.text)
    }

    @Test fun unknownSchemasUseLegacyExpectationsAndPartialMetadataKeepsTheCombinedDestination() {
        val unknown = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(schemaVersion = Int.MAX_VALUE,
            hiddenElementIds = listOf("artwork", "title", "artist"))).configuration
        assertEquals(DefaultPlayerMorphStructure.Legacy, DefaultPlayerMorphStructure(unknown))
        for (child in listOf("title", "artist")) {
            val f = Fixture(structure(child))
            f.publisher.artwork(art); f.publisher.playPause(play)
            assertEquals(DefaultMorphDestination.Pending, f.elements.metadataDestination)
            assertNull(f.geometry())
            f.publisher.metadata(text)
            val visibility = f.geometry()!!.metadataVisibility
            assertEquals(child != "title", visibility.title)
            assertEquals(child != "artist", visibility.artist)
            assertTrue(visibility.hasDestination)
        }
    }

    @Test fun sourceOnlyRectanglesAndFadeAreDeterministicThroughReversalAndRepeatedTransitions() {
        val f = Fixture(structure("artwork", "title", "artist"))
        f.publish()
        repeat(3) {
            for (p in listOf(0f, 0.25f, 0.7f, 0.4f, 1f, 0.6f, 0f)) {
                val g = f.geometry(p)!!
                assertEquals(miniArt, g.artwork)
                assertEquals(miniText, g.text)
                assertEquals(interpolateMorphRect(miniPlay, play, p), g.playPause)
                assertEquals(1f - p, defaultMorphSourceAlpha(g.artworkHasDestination, p), 0f)
                assertEquals(1f - p, defaultMorphSourceAlpha(g.metadataVisibility.hasDestination, p), 0f)
            }
        }
        assertEquals(0f, defaultMorphSourceAlpha(false, 2f), 0f)
        assertEquals(1f, defaultMorphSourceAlpha(false, -2f), 0f)
        val legacy = Fixture().apply { publish() }
        for (p in listOf(0f, .5f, 1f)) {
            assertEquals(interpolateMorphRect(miniArt, art, p), legacy.geometry(p)!!.artwork)
            assertEquals(1f, defaultMorphSourceAlpha(true, p), 0f)
        }
    }

    @Test fun absentArtworkUsesMeasuredHostWidthForExistingCarouselNormalization() {
        val f = Fixture(structure("artwork"))
        f.publish()
        val width = f.geometry()!!.carouselFallbackWidthPx!!
        assertEquals(1000f, width, 0f)
        val carousel = ModernArtworkCarouselState(CoroutineScope(Dispatchers.Unconfined), {}, {})
        carousel.updateArtworkWidth(width.toInt())
        carousel.startDrag(); carousel.dragBy(-width / 2)
        assertEquals(.5f, carousel.dragProgress, 0f)
        assertEquals(-.5f, normalizedModernCarouselOffset(carousel.offsetX, carousel.artworkWidthPx), 0f)
        assertNull(Fixture().apply { publish() }.geometry()!!.carouselFallbackWidthPx)
    }

    @Test fun responsiveFramesStillRequireCoherentFreshMeasurementsWithOptionalDestinations() {
        val f = Fixture(structure("artwork"))
        f.publish()
        val previous = f.geometry()
        f.endpoints.updateLayoutFrame(Rect(20f, 10f, 1020f, 810f), Offset(20f, 10f), IntSize(1100, 900),
            1f, 1f, DefaultPlayerArrangement.WideWaveform)
        val publisher = f.elements.expandedMeasurements()
        f.publisher.metadata(text.translate(90f, 90f))
        assertEquals(DefaultMorphDestination.Pending, f.elements.metadataDestination)
        publisher.metadata(text.translate(20f, 10f)); publisher.playPause(play.translate(20f, 10f))
        assertEquals(previous, f.geometry())
        f.mini(Offset(20f, 10f))
        assertEquals(previous, f.geometry()) // Same local geometry, now promoted under the fresh frame.
        assertTrue(f.elements.hasRequiredElements)
    }

    private class Fixture(structure: DefaultPlayerMorphStructure = DefaultPlayerMorphStructure.Legacy) {
        val endpoints = PlayerEndpointBounds().apply {
            updateLayoutFrame(Rect(0f, 0f, 1000f, 800f), Offset.Zero, IntSize(1000, 800), 1f, 1f)
        }
        val elements = DefaultPlayerMorphBounds { endpoints.layoutFrame }
        val publisher: DefaultPlayerMorphBounds.ExpandedMeasurements
        init { elements.configure(structure); mini(); publisher = elements.expandedMeasurements() }
        fun mini(origin: Offset = Offset.Zero) {
            val surface = Rect(0f, 720f, 1000f, 800f).translate(origin)
            endpoints.updateMini(surface); elements.updateMiniSurface(surface)
            elements.updateMiniArtwork(miniArt.translate(origin))
            elements.updateMiniText(miniText.translate(origin))
            elements.updateMiniPlayPause(miniPlay.translate(origin))
        }
        fun publish() { publisher.artwork(art); publisher.metadata(text); publisher.playPause(play) }
        fun geometry(progress: Float = .5f) = resolveDefaultPlayerMorphGeometry(progress, endpoints, elements)
    }

    companion object {
        private val miniArt = Rect(8f, 728f, 64f, 784f)
        private val miniText = Rect(76f, 735f, 850f, 777f)
        private val miniPlay = Rect(930f, 732f, 978f, 780f)
        private val art = Rect(16f, 16f, 416f, 416f)
        private val text = Rect(460f, 200f, 980f, 280f)
        private val play = Rect(680f, 450f, 760f, 530f)
        private fun structure(vararg hidden: String) = DefaultPlayerMorphStructure(
            normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(hiddenElementIds = hidden.toList())).configuration)
    }
}
