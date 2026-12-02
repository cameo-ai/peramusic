package io.github.rsgarrido.sazanami.ui.player.modern

import io.github.rsgarrido.sazanami.ui.player.PlayerPresentation.Collapsed
import io.github.rsgarrido.sazanami.ui.player.PlayerPresentation.Expanded
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlayerConfigurationApplicationTest {
    @Test fun reachingAnEndpointDoesNotApplyUntilTheOwnerSettlesThere() {
        assertFalse(defaultPlayerStructuralActivity(0f, Expanded, Collapsed, false, false).canApply)
        assertFalse(defaultPlayerStructuralActivity(1f, Expanded, Collapsed, false, false).canApply)
        assertFalse(defaultPlayerStructuralActivity(1f, Collapsed, Expanded, false, false).canApply)
        assertFalse(defaultPlayerStructuralActivity(0f, Collapsed, Expanded, false, false).canApply)
        assertTrue(defaultPlayerStructuralActivity(1f, Expanded, Expanded, false, false).canApply)
        assertTrue(defaultPlayerStructuralActivity(0f, Collapsed, Collapsed, false, false).canApply)
    }

    @Test fun clampedDragsReversalsAndRunningAnimationsHoldAtEitherEndpoint() {
        assertFalse(defaultPlayerStructuralActivity(1f, Expanded, Expanded, true, false).canApply)
        assertFalse(defaultPlayerStructuralActivity(.4f, Expanded, Expanded, false, false).canApply)
        assertFalse(defaultPlayerStructuralActivity(0f, Collapsed, Collapsed, false, true).canApply)
        assertFalse(defaultPlayerStructuralActivity(1f, Expanded, Expanded, false, false, carouselIdle = false).canApply)
    }
}
