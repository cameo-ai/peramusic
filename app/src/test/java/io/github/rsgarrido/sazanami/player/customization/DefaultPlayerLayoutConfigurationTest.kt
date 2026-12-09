package io.github.rsgarrido.sazanami.player.customization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlayerLayoutConfigurationTest {
    private val legacyOrder = listOf(
        DefaultPlayerSection.ARTWORK,
        DefaultPlayerSection.METADATA,
        DefaultPlayerSection.UTILITY_ACTIONS,
        DefaultPlayerSection.PROGRESS,
        DefaultPlayerSection.PLAYBACK_CONTROLS
    )

    @Test
    fun legacyDefaultsKeepTheFiveEstablishedSectionsAndEveryProtectedControl() {
        val layout = DefaultPlayerLayoutConfiguration.legacyEquivalent()
        assertEquals(legacyOrder, layout.sections.map { it.section })
        assertEquals(DefaultPlayerRegion.ARTWORK_LEADING, layout.sections.first().region)
        assertTrue(layout.sections.drop(1).all { it.region == DefaultPlayerRegion.CONTENT })
        assertTrue(layout.hiddenElements.isEmpty())
        DefaultPlayerElement.entries.forEach { assertTrue(layout.isVisible(it, true)) }
        assertEquals(layout, normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest()).configuration)
        assertTrue(normalizeDefaultPlayerLayout(layout.toRequest()).isSupportedSchema)
    }

    @Test
    fun stableIdsRoundTripAndUnknownLabelsCannotBecomeInstructions() {
        assertEquals(listOf("artwork", "metadata", "utility_actions", "progress", "playback_controls"),
            legacyOrder.map { it.id })
        assertEquals(listOf("content", "artwork_leading", "artwork_trailing", "lower_progress"),
            DefaultPlayerRegion.entries.map { it.id })
        assertEquals(listOf("artwork", "title", "artist", "album", "audio_quality", "more", "queue_hub",
            "seek_bar", "elapsed_time", "total_time", "shuffle", "previous", "play_pause", "next", "repeat"),
            DefaultPlayerElement.entries.map { it.id })
        DefaultPlayerSection.entries.forEach { assertEquals(it, DefaultPlayerSection.fromId(it.id)) }
        DefaultPlayerRegion.entries.forEach { assertEquals(it, DefaultPlayerRegion.fromId(it.id)) }
        DefaultPlayerElement.entries.forEach { assertEquals(it, DefaultPlayerElement.fromId(it.id)) }
        listOf(null, "favorite", "inline_lyrics", "background", "system_safe_area", "Title").forEach {
            assertNull(DefaultPlayerElement.fromId(it))
        }
        assertNull(DefaultPlayerSection.fromId("future_section"))
        assertNull(DefaultPlayerRegion.fromId("absolute_position"))
    }

    @Test
    fun metadataAndTransportChildrenKeepTheirEstablishedGroupingAndOrder() {
        assertEquals(listOf(DefaultPlayerElement.TITLE, DefaultPlayerElement.ARTIST,
            DefaultPlayerElement.ALBUM, DefaultPlayerElement.AUDIO_QUALITY), DefaultPlayerSection.METADATA.elements)
        assertEquals(listOf(DefaultPlayerElement.SHUFFLE, DefaultPlayerElement.PREVIOUS,
            DefaultPlayerElement.PLAY_PAUSE, DefaultPlayerElement.NEXT, DefaultPlayerElement.REPEAT),
            DefaultPlayerSection.PLAYBACK_CONTROLS.elements)
        assertEquals(listOf(DefaultPlayerElement.MORE, DefaultPlayerElement.QUEUE_HUB),
            DefaultPlayerSection.UTILITY_ACTIONS.elements)
    }

    @Test
    fun duplicateSectionsUseTheFirstOccurrenceAndMissingSectionsAppendInLegacyOrder() {
        val request = DefaultPlayerLayoutRequest(sections = listOf(
            DefaultPlayerSectionRequest("metadata", "artwork_trailing"),
            DefaultPlayerSectionRequest("artwork", "artwork_trailing"),
            DefaultPlayerSectionRequest("artwork", "artwork_leading"),
            DefaultPlayerSectionRequest("metadata", "content")
        ))
        val layout = normalizeDefaultPlayerLayout(request).configuration
        assertEquals(listOf(DefaultPlayerSection.METADATA, DefaultPlayerSection.ARTWORK,
            DefaultPlayerSection.UTILITY_ACTIONS, DefaultPlayerSection.PROGRESS,
            DefaultPlayerSection.PLAYBACK_CONTROLS), layout.sections.map { it.section })
        assertEquals(DefaultPlayerRegion.CONTENT, layout.sections[0].region)
        assertEquals(DefaultPlayerRegion.ARTWORK_TRAILING, layout.sections[1].region)
        assertEquals(5, layout.sections.map { it.section }.distinct().size)
    }

    @Test
    fun unknownSectionsAreIgnoredWithoutDroppingKnownReorderedSections() {
        val request = DefaultPlayerLayoutRequest(sections = listOf(
            DefaultPlayerSectionRequest("future_section", "future_region"),
            DefaultPlayerSectionRequest("progress"),
            DefaultPlayerSectionRequest("favorite"),
            DefaultPlayerSectionRequest("inline_lyrics"),
            DefaultPlayerSectionRequest("metadata")
        ), hiddenElementIds = listOf("future_element"))
        val original = request.copy(sections = request.sections.toList(), hiddenElementIds = request.hiddenElementIds.toList())
        val layout = normalizeDefaultPlayerLayout(request).configuration
        assertEquals(listOf(DefaultPlayerSection.PROGRESS, DefaultPlayerSection.METADATA,
            DefaultPlayerSection.ARTWORK, DefaultPlayerSection.UTILITY_ACTIONS,
            DefaultPlayerSection.PLAYBACK_CONTROLS), layout.sections.map { it.section })
        assertEquals(original, request)
    }

    @Test
    fun everyMissingRequiredSectionAndAllProtectedControlsRecoverFromAnEmptyLayout() {
        val layout = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(
            sections = emptyList(), hiddenElementIds = DefaultPlayerElement.entries.map { it.id }
        )).configuration
        assertEquals(legacyOrder, layout.sections.map { it.section })
        val visible = layout.sectionsFor(DefaultPlayerLayoutProfile.VERTICAL, false).flatMap {
            layout.visibleElements(it.section, false)
        }
        assertEquals(listOf(DefaultPlayerElement.MORE, DefaultPlayerElement.QUEUE_HUB,
            DefaultPlayerElement.SEEK_BAR, DefaultPlayerElement.SHUFFLE, DefaultPlayerElement.PREVIOUS,
            DefaultPlayerElement.PLAY_PAUSE, DefaultPlayerElement.NEXT, DefaultPlayerElement.REPEAT), visible)
    }

    @Test
    fun invalidRegionsAndUnsupportedPlacementCombinationsUseTheSectionsLegacyRegion() {
        DefaultPlayerSection.entries.forEach { section ->
            val regions = DefaultPlayerRegion.entries.map { it.id } + listOf(null, "future_region")
            regions.forEach { regionId ->
                val layout = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(sections = listOf(
                    DefaultPlayerSectionRequest(section.id, regionId)
                ))).configuration
                val requested = DefaultPlayerRegion.fromId(regionId)
                val expected = if (section == DefaultPlayerSection.ARTWORK &&
                    requested == DefaultPlayerRegion.ARTWORK_TRAILING) DefaultPlayerRegion.ARTWORK_TRAILING
                    else section.defaultRegion
                assertEquals("${section.id}/$regionId", expected, layout.sections.first().region)
            }
        }
    }

    @Test
    fun visibilityRequestsCannotHideModesTransportSeekingUtilitiesOrOwnTheBadge() {
        val layout = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(hiddenElementIds =
            DefaultPlayerElement.entries.map { it.id } + listOf("title", "future_element")
        )).configuration
        assertEquals(setOf(DefaultPlayerElement.ARTWORK, DefaultPlayerElement.TITLE,
            DefaultPlayerElement.ARTIST, DefaultPlayerElement.ALBUM,
            DefaultPlayerElement.ELAPSED_TIME, DefaultPlayerElement.TOTAL_TIME), layout.hiddenElements)
        DefaultPlayerElement.entries.filter { it.visibilityRule == DefaultPlayerVisibilityRule.REQUIRED }
            .forEach { assertTrue(layout.isVisible(it, false)) }
        assertTrue(layout.isVisible(DefaultPlayerElement.AUDIO_QUALITY, true))
        assertFalse(layout.isVisible(DefaultPlayerElement.AUDIO_QUALITY, false))
    }

    @Test
    fun emptyOptionalSectionsLeaveNoRegionEntriesWhilePartialMetadataStaysGrouped() {
        val layout = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(
            hiddenElementIds = listOf("artwork", "title", "artist", "album")
        )).configuration
        DefaultPlayerLayoutProfile.entries.forEach { profile ->
            val emptyMetadata = layout.sectionsFor(profile, false)
            assertFalse(emptyMetadata.any { it.section == DefaultPlayerSection.ARTWORK })
            assertFalse(emptyMetadata.any { it.section == DefaultPlayerSection.METADATA })
            assertFalse(emptyMetadata.any { it.region == DefaultPlayerRegion.ARTWORK_LEADING })
            assertEquals(listOf(DefaultPlayerElement.AUDIO_QUALITY),
                layout.visibleElements(DefaultPlayerSection.METADATA, true))
            assertTrue(layout.sectionsFor(profile, true).any { it.section == DefaultPlayerSection.METADATA })
        }
        val partial = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(
            hiddenElementIds = listOf("title", "artist")
        )).configuration
        assertEquals(listOf(DefaultPlayerElement.ALBUM),
            partial.visibleElements(DefaultPlayerSection.METADATA, false))
    }

    @Test
    fun legacyProfilesMatchVerticalBalancedAndWideSectionRegions() {
        val layout = DefaultPlayerLayoutConfiguration.legacyEquivalent()
        assertEquals(legacyOrder, layout.sectionsFor(DefaultPlayerLayoutProfile.VERTICAL, true).map { it.section })
        assertTrue(layout.sectionsFor(DefaultPlayerLayoutProfile.VERTICAL, true)
            .all { it.region == DefaultPlayerRegion.CONTENT })
        assertEquals(listOf(DefaultPlayerSection.METADATA, DefaultPlayerSection.UTILITY_ACTIONS,
            DefaultPlayerSection.PROGRESS, DefaultPlayerSection.PLAYBACK_CONTROLS),
            layout.sectionsFor(DefaultPlayerLayoutProfile.BALANCED, true)
                .filter { it.region == DefaultPlayerRegion.CONTENT }.map { it.section })
        val wide = layout.sectionsFor(DefaultPlayerLayoutProfile.WIDE_WAVEFORM, true)
        assertEquals(listOf(DefaultPlayerSection.METADATA, DefaultPlayerSection.UTILITY_ACTIONS,
            DefaultPlayerSection.PLAYBACK_CONTROLS),
            wide.filter { it.region == DefaultPlayerRegion.CONTENT }.map { it.section })
        assertEquals(listOf(DefaultPlayerSection.PROGRESS),
            wide.filter { it.region == DefaultPlayerRegion.LOWER_PROGRESS }.map { it.section })
    }

    @Test
    fun canonicalReorderingAndTrailingArtworkSurviveEveryResponsiveMapping() {
        val layout = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(sections = listOf(
            DefaultPlayerSectionRequest("playback_controls"),
            DefaultPlayerSectionRequest("progress", "lower_progress"),
            DefaultPlayerSectionRequest("artwork", "artwork_trailing"),
            DefaultPlayerSectionRequest("utility_actions"),
            DefaultPlayerSectionRequest("metadata")
        ))).configuration
        val before = layout.toRequest()
        DefaultPlayerLayoutProfile.entries.forEach { profile ->
            val sections = layout.sectionsFor(profile, true)
            assertEquals(before.sections.map { it.sectionId }, sections.map { it.section.id })
            val artwork = sections.single { it.section == DefaultPlayerSection.ARTWORK }
            assertEquals(if (profile == DefaultPlayerLayoutProfile.VERTICAL) DefaultPlayerRegion.CONTENT
                else DefaultPlayerRegion.ARTWORK_TRAILING, artwork.region)
            val progress = sections.single { it.section == DefaultPlayerSection.PROGRESS }
            assertEquals(if (profile == DefaultPlayerLayoutProfile.WIDE_WAVEFORM) DefaultPlayerRegion.LOWER_PROGRESS
                else DefaultPlayerRegion.CONTENT, progress.region)
            assertEquals(before, layout.toRequest())
        }
        assertEquals(DefaultPlayerRegion.CONTENT,
            layout.sections.single { it.section == DefaultPlayerSection.PROGRESS }.region)
        assertEquals(DefaultPlayerLayoutProfile.VERTICAL, DefaultPlayerLayoutProfile.fromId("future"))
        assertEquals(DefaultPlayerLayoutProfile.VERTICAL, DefaultPlayerLayoutProfile.fromId(null))
        DefaultPlayerLayoutProfile.entries.forEach { assertEquals(it, DefaultPlayerLayoutProfile.fromId(it.id)) }
    }

    @Test
    fun normalizationIsDeterministicIdempotentAndCanonicalizesEquivalentVisibilityInputs() {
        val orders = legacyOrder.indices.map { legacyOrder.drop(it) + legacyOrder.take(it) } +
            listOf(legacyOrder.reversed(), emptyList(), legacyOrder + legacyOrder)
        orders.forEach { order ->
            val request = DefaultPlayerLayoutRequest(
                sections = order.map { DefaultPlayerSectionRequest(it.id) },
                hiddenElementIds = listOf("artist", "future", "title", "artist", "seek_bar")
            )
            val first = normalizeDefaultPlayerLayout(request).configuration
            assertEquals(first, normalizeDefaultPlayerLayout(request).configuration)
            assertEquals(first, normalizeDefaultPlayerLayout(first.toRequest()).configuration)
            assertEquals(first.toRequest(), normalizeDefaultPlayerLayout(request.copy(
                hiddenElementIds = listOf("title", "artist")
            )).configuration.toRequest())
            assertEquals(legacyOrder.toSet(), first.sections.map { it.section }.toSet())
        }
    }

    @Test
    fun unsupportedSchemasAreFlaggedAndUseLegacyInterpretationWithoutChangingTheSource() {
        listOf(-1, 0, DEFAULT_PLAYER_LAYOUT_SCHEMA_VERSION + 1, Int.MAX_VALUE).forEach { version ->
            val request = DefaultPlayerLayoutRequest(version,
                listOf(DefaultPlayerSectionRequest("future", "future")), listOf("artwork", "future"))
            val before = request.copy(sections = request.sections.toList(), hiddenElementIds = request.hiddenElementIds.toList())
            val result = normalizeDefaultPlayerLayout(request)
            assertFalse(result.isSupportedSchema)
            assertEquals(version, result.sourceSchemaVersion)
            assertEquals(DefaultPlayerLayoutConfiguration.legacyEquivalent(), result.configuration)
            assertEquals(before, request)
        }
    }

    @Test
    fun normalizedSnapshotsDoNotAliasInputOrExposeMutableCollections() {
        val sections = mutableListOf(DefaultPlayerSectionRequest("artwork", "artwork_trailing"))
        val hidden = mutableListOf("title")
        val layout = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(sections = sections, hiddenElementIds = hidden))
            .configuration
        sections.clear()
        hidden.clear()
        assertEquals(DefaultPlayerRegion.ARTWORK_TRAILING, layout.sections.first().region)
        assertEquals(setOf(DefaultPlayerElement.TITLE), layout.hiddenElements)
        assertThrows(UnsupportedOperationException::class.java) {
            (layout.sections as MutableList<*>).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (layout.hiddenElements as MutableSet<*>).clear()
        }
    }
}
