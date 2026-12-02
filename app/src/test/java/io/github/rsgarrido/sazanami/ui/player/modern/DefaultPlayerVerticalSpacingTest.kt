package io.github.rsgarrido.sazanami.ui.player.modern

import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection.*
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultPlayerVerticalSpacingTest {
    @Test fun establishedAdjacenciesKeepTheirDistinctLegacyPolicies() {
        assertEquals(VerticalPlayerGap.ARTWORK_METADATA, verticalPlayerGap(ARTWORK, METADATA))
        assertEquals(VerticalPlayerGap.NONE, verticalPlayerGap(METADATA, UTILITY_ACTIONS))
        assertEquals(VerticalPlayerGap.UTILITY_PROGRESS, verticalPlayerGap(UTILITY_ACTIONS, PROGRESS))
        assertEquals(VerticalPlayerGap.PROGRESS_CONTROLS, verticalPlayerGap(PROGRESS, PLAYBACK_CONTROLS))
    }

    @Test fun allNewAdjacenciesUseTheBoundedStandardPolicyIncludingAcrossRemovedSections() {
        val established = setOf(ARTWORK to METADATA, METADATA to UTILITY_ACTIONS,
            UTILITY_ACTIONS to PROGRESS, PROGRESS to PLAYBACK_CONTROLS)
        for (before in DefaultPlayerSection.entries) for (after in DefaultPlayerSection.entries) {
            if (before != after && (before to after) !in established) {
                assertEquals("$before -> $after", VerticalPlayerGap.STANDARD, verticalPlayerGap(before, after))
            }
        }
    }
}
