package io.github.rsgarrido.sazanami.ui.player.modern

import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement.*
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerRegion
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerRegion.*
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSectionRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerVisibilityRule
import io.github.rsgarrido.sazanami.player.customization.normalizeDefaultPlayerLayout
import org.junit.Assert.*
import org.junit.Test

class DefaultPlayerRuntimePlanTest {
    @Test fun everyExistingChoiceKeepsLegacyInventoryRegionsAndAppearanceValues() {
        val saved = ModernPlayerAppearance.Default.copy(
            seekbar = ModernPlayerAppearance.Default.seekbar.copy(style = ModernSeekbarStyle.WAVEFORM_GLOW),
            layout = ModernLayoutAppearance(metadataAlignment = ModernMetadataAlignment.CENTER)
        )
        for (choice in ModernAppearanceChoice.entries) {
            val appearance = choice.effectiveAppearance(saved)
            val snapshot = DefaultPlayerConfigurationSnapshot.fromLegacy(appearance)
            val original = snapshot.layout.toRequest()
            for (arrangement in DefaultPlayerArrangement.entries) {
                val plan = DefaultPlayerRuntimePlan.from(snapshot, arrangement)
                assertEquals(legacyOrder, plan.sections.map { it.section })
                assertEquals(arrangement, plan.arrangement)
                assertTrue(plan.hasArtwork && plan.hasMetadata && plan.hasMetadataDestination)
                for (placement in plan.sections) {
                    val expected = when {
                        arrangement == DefaultPlayerArrangement.Vertical -> CONTENT
                        placement.section == DefaultPlayerSection.ARTWORK -> ARTWORK_LEADING
                        arrangement == DefaultPlayerArrangement.WideWaveform &&
                            placement.section == DefaultPlayerSection.PROGRESS -> LOWER_PROGRESS
                        else -> CONTENT
                    }
                    assertEquals(expected, placement.region)
                }
                assertEquals(appearance.layout.showAudioQualityBadge, plan.isVisible(AUDIO_QUALITY))
                assertSame(appearance, snapshot.appearance)
                assertEquals(choice.effectiveAppearance(saved), snapshot.appearance)
                assertEquals(original, snapshot.layout.toRequest())
            }
        }
        assertEquals(ModernSeekbarStyle.WAVEFORM_GLOW, saved.seekbar.style)
    }

    @Test fun representativeCanonicalOrdersMapToRegionsWithoutRewritingIntent() {
        val orders = listOf(
            listOf(DefaultPlayerSection.PROGRESS, DefaultPlayerSection.ARTWORK, DefaultPlayerSection.METADATA,
                DefaultPlayerSection.UTILITY_ACTIONS, DefaultPlayerSection.PLAYBACK_CONTROLS),
            listOf(DefaultPlayerSection.PLAYBACK_CONTROLS, DefaultPlayerSection.UTILITY_ACTIONS,
                DefaultPlayerSection.METADATA, DefaultPlayerSection.PROGRESS, DefaultPlayerSection.ARTWORK),
            listOf(DefaultPlayerSection.UTILITY_ACTIONS, DefaultPlayerSection.METADATA, DefaultPlayerSection.ARTWORK,
                DefaultPlayerSection.PLAYBACK_CONTROLS, DefaultPlayerSection.PROGRESS)
        )
        for (order in orders) for (side in listOf(ARTWORK_LEADING, ARTWORK_TRAILING)) {
            val snapshot = snapshot(order = order, side = side)
            val original = snapshot.layout.toRequest()
            val vertical = DefaultPlayerRuntimePlan.from(snapshot, DefaultPlayerArrangement.Vertical)
            val balanced = DefaultPlayerRuntimePlan.from(snapshot, DefaultPlayerArrangement.Balanced)
            val wide = DefaultPlayerRuntimePlan.from(snapshot, DefaultPlayerArrangement.WideWaveform)
            assertEquals(order, vertical.sectionsIn(CONTENT))
            assertEquals(order.filter { it != DefaultPlayerSection.ARTWORK }, balanced.sectionsIn(CONTENT))
            assertEquals(listOf(DefaultPlayerSection.ARTWORK), balanced.sectionsIn(side))
            assertEquals(order.filter { it != DefaultPlayerSection.ARTWORK && it != DefaultPlayerSection.PROGRESS },
                wide.sectionsIn(CONTENT))
            assertEquals(listOf(DefaultPlayerSection.ARTWORK), wide.sectionsIn(side))
            assertEquals(listOf(DefaultPlayerSection.PROGRESS), wide.sectionsIn(LOWER_PROGRESS))
            assertEquals(order, wide.sections.map { it.section })
            assertEquals(vertical, DefaultPlayerRuntimePlan.from(snapshot, DefaultPlayerArrangement.Vertical))
            assertEquals(original, snapshot.layout.toRequest())
            for (region in DefaultPlayerRegion.entries) {
                assertEquals(vertical.sectionsIn(region).isEmpty(), vertical.isRegionEmpty(region))
                assertEquals(wide.sectionsIn(region).isEmpty(), wide.isRegionEmpty(region))
            }
        }
    }

    @Test fun hiddenArtworkLeavesNoSectionOrArtificialArtworkRegion() {
        for (side in listOf(ARTWORK_LEADING, ARTWORK_TRAILING)) {
            val snapshot = snapshot(hidden = listOf(ARTWORK), side = side)
            for (arrangement in DefaultPlayerArrangement.entries) {
                val plan = DefaultPlayerRuntimePlan.from(snapshot, arrangement)
                assertFalse(plan.hasArtwork)
                assertFalse(plan.isVisible(ARTWORK))
                assertTrue(plan.visibleElements(DefaultPlayerSection.ARTWORK).isEmpty())
                assertTrue(plan.isRegionEmpty(ARTWORK_LEADING))
                assertTrue(plan.isRegionEmpty(ARTWORK_TRAILING))
                assertEquals(legacyOrder.filter { it != DefaultPlayerSection.ARTWORK }, plan.sections.map { it.section })
                assertFalse(plan.isRegionEmpty(CONTENT))
            }
        }
    }

    @Test fun metadataSectionAndCombinedMorphDestinationHaveDistinctExistenceRules() {
        val cases = listOf(
            MetadataCase(emptyList(), true, listOf(TITLE, ARTIST, ALBUM, AUDIO_QUALITY)),
            MetadataCase(listOf(TITLE), false, listOf(ARTIST, ALBUM)),
            MetadataCase(listOf(ARTIST), false, listOf(TITLE, ALBUM)),
            MetadataCase(listOf(ARTIST, ALBUM), false, listOf(TITLE)),
            MetadataCase(listOf(TITLE, ALBUM), false, listOf(ARTIST)),
            MetadataCase(listOf(TITLE, ARTIST), false, listOf(ALBUM)),
            MetadataCase(listOf(TITLE, ARTIST, ALBUM), true, listOf(AUDIO_QUALITY)),
            MetadataCase(listOf(TITLE, ARTIST, ALBUM), false, emptyList())
        )
        for (case in cases) for (arrangement in DefaultPlayerArrangement.entries) {
            val snapshot = snapshot(hidden = case.hidden, badge = case.badge)
            val plan = DefaultPlayerRuntimePlan.from(snapshot, arrangement)
            val message = "$arrangement: $case"
            assertEquals(message, case.visible, plan.visibleElements(DefaultPlayerSection.METADATA))
            assertEquals(message, case.visible.isNotEmpty(), plan.hasMetadata)
            assertEquals(message, TITLE in case.visible, plan.metadataVisibility.title)
            assertEquals(message, ARTIST in case.visible, plan.metadataVisibility.artist)
            assertEquals(message, TITLE in case.visible || ARTIST in case.visible, plan.hasMetadataDestination)
            assertEquals(message, DefaultPlayerMorphStructure.from(snapshot).metadata, plan.metadataVisibility)
            assertEquals(message, case.visible.isNotEmpty(),
                plan.sections.any { it.section == DefaultPlayerSection.METADATA })
        }
    }

    @Test fun timingLabelsAreIndependentAndCannotRemoveOrDisableSeeking() {
        for (hidden in listOf(listOf(ELAPSED_TIME), listOf(TOTAL_TIME), listOf(ELAPSED_TIME, TOTAL_TIME))) {
            for (arrangement in DefaultPlayerArrangement.entries) {
                val plan = DefaultPlayerRuntimePlan.from(snapshot(hidden = hidden), arrangement)
                assertTrue(plan.contains(DefaultPlayerSection.PROGRESS))
                assertTrue(plan.isVisible(SEEK_BAR))
                assertEquals(listOf(SEEK_BAR, ELAPSED_TIME, TOTAL_TIME).filter { it !in hidden },
                    plan.visibleElements(DefaultPlayerSection.PROGRESS))
            }
        }
    }

    @Test fun requestsToHideEveryElementRetainTheEstablishedProtectedGroups() {
        val snapshot = snapshot(hidden = DefaultPlayerElement.entries, badge = false)
        val required = DefaultPlayerElement.entries.filter { it.visibilityRule == DefaultPlayerVisibilityRule.REQUIRED }
        for (arrangement in DefaultPlayerArrangement.entries) {
            val plan = DefaultPlayerRuntimePlan.from(snapshot, arrangement)
            assertEquals(required, plan.visibleElements)
            assertEquals(listOf(DefaultPlayerSection.UTILITY_ACTIONS, DefaultPlayerSection.PROGRESS,
                DefaultPlayerSection.PLAYBACK_CONTROLS), plan.sections.map { it.section })
            assertEquals(listOf(SHUFFLE, PREVIOUS, PLAY_PAUSE, NEXT, REPEAT),
                plan.visibleElements(DefaultPlayerSection.PLAYBACK_CONTROLS))
            assertEquals(listOf(MORE, QUEUE_HUB), plan.visibleElements(DefaultPlayerSection.UTILITY_ACTIONS))
            assertFalse(plan.hasMetadata || plan.hasArtwork || plan.hasMetadataDestination)
        }
    }

    @Test fun qualityVisibilityUsesOnlyAppearanceAndCosmeticValuesDoNotChangeSemanticPlans() {
        val enabled = snapshot(hidden = listOf(TITLE, ARTIST, ALBUM, AUDIO_QUALITY))
        val disabled = enabled.copy(appearance = enabled.appearance.copy(layout =
            enabled.appearance.layout.copy(showAudioQualityBadge = false)))
        val cosmetic = enabled.copy(appearance = enabled.appearance.copy(background =
            enabled.appearance.background.copy(style = ModernBackgroundStyle.PURE_BLACK)))
        for (arrangement in DefaultPlayerArrangement.entries) {
            val plan = DefaultPlayerRuntimePlan.from(enabled, arrangement)
            assertEquals(listOf(AUDIO_QUALITY), plan.visibleElements(DefaultPlayerSection.METADATA))
            assertEquals(plan, DefaultPlayerRuntimePlan.from(cosmetic, arrangement))
            val noBadge = DefaultPlayerRuntimePlan.from(disabled, arrangement)
            assertFalse(noBadge.hasMetadata)
            assertFalse(noBadge.isVisible(AUDIO_QUALITY))
            assertNotEquals(plan, noBadge)
        }
        assertSame(enabled.layout, disabled.layout)
        assertTrue(enabled.appearance.layout.showAudioQualityBadge)
    }

    @Test fun equivalentNormalizedRequestsProduceDeterministicValueEqualPlans() {
        val base = snapshot(hidden = listOf(ARTIST), order = legacyOrder.reversed(), side = ARTWORK_TRAILING)
        val request = base.layout.toRequest()
        val noisy = request.copy(
            sections = listOf(DefaultPlayerSectionRequest("unknown", "unknown")) + request.sections + request.sections,
            hiddenElementIds = listOf("unknown", "play_pause") + request.hiddenElementIds + request.hiddenElementIds
        )
        val equivalent = base.copy(layout = normalizeDefaultPlayerLayout(noisy).configuration)
        assertEquals(base, equivalent)
        for (arrangement in DefaultPlayerArrangement.entries) {
            val first = DefaultPlayerRuntimePlan.from(base, arrangement)
            val second = DefaultPlayerRuntimePlan.from(equivalent, arrangement)
            assertEquals(first, second)
            assertEquals(first.hashCode(), second.hashCode())
            assertEquals(first, DefaultPlayerRuntimePlan.from(base, arrangement))
        }
        assertEquals(request, base.layout.toRequest())
    }

    @Test fun plansAndTheirRegionAndChildViewsAreImmutableAndSnapshotsStayIndependent() {
        val sections = legacyOrder.map { DefaultPlayerSectionRequest(it.id) }.toMutableList()
        val hidden = mutableListOf("artist")
        val request = DefaultPlayerLayoutRequest(sections = sections, hiddenElementIds = hidden)
        val original = DefaultPlayerConfigurationSnapshot(ModernPlayerAppearance.Default,
            normalizeDefaultPlayerLayout(request).configuration)
        val plan = DefaultPlayerRuntimePlan.from(original, DefaultPlayerArrangement.Vertical)
        val before = original.layout.toRequest()
        sections.reverse(); hidden += "artwork"
        val independent = original.copy(layout = normalizeDefaultPlayerLayout(request).configuration)
        assertNotEquals(plan, DefaultPlayerRuntimePlan.from(independent, DefaultPlayerArrangement.Vertical))
        assertEquals(before, original.layout.toRequest())
        assertEquals(plan, DefaultPlayerRuntimePlan.from(original, DefaultPlayerArrangement.Vertical))
        assertUnmodifiable { (plan.sections as MutableList<*>).clear() }
        assertUnmodifiable { (plan.visibleElements as MutableList<*>).clear() }
        assertUnmodifiable { (plan.sectionsIn(CONTENT) as MutableList<*>).clear() }
        assertUnmodifiable { (plan.visibleElements(DefaultPlayerSection.PLAYBACK_CONTROLS) as MutableList<*>).clear() }
        assertTrue(plan.hasArtwork)
        assertFalse(plan.isVisible(ARTIST))
    }

    private data class MetadataCase(
        val hidden: List<DefaultPlayerElement>, val badge: Boolean, val visible: List<DefaultPlayerElement>
    )

    private fun snapshot(
        hidden: List<DefaultPlayerElement> = emptyList(),
        order: List<DefaultPlayerSection> = legacyOrder,
        side: DefaultPlayerRegion = ARTWORK_LEADING,
        badge: Boolean = true
    ): DefaultPlayerConfigurationSnapshot = DefaultPlayerConfigurationSnapshot(
        appearance = ModernPlayerAppearance.Default.copy(layout = ModernLayoutAppearance(showAudioQualityBadge = badge)),
        layout = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest(
            sections = order.map { DefaultPlayerSectionRequest(it.id,
                if (it == DefaultPlayerSection.ARTWORK) side.id else CONTENT.id) },
            hiddenElementIds = hidden.map { it.id }
        )).configuration
    )

    private fun assertUnmodifiable(mutate: () -> Unit) {
        try { mutate(); fail("Plan collections must reject mutation") }
        catch (_: UnsupportedOperationException) { }
    }

    companion object {
        private val legacyOrder = listOf(DefaultPlayerSection.ARTWORK, DefaultPlayerSection.METADATA,
            DefaultPlayerSection.UTILITY_ACTIONS, DefaultPlayerSection.PROGRESS, DefaultPlayerSection.PLAYBACK_CONTROLS)
    }
}
