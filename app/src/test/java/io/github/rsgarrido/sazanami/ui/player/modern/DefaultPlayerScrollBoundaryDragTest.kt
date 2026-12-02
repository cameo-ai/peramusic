package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlayerScrollBoundaryDragTest {
    @Test fun fittingContentAllowsBothVerticalDirections() {
        assertTrue(defaultPlayerDragAtScrollBoundary(Offset(0f, 40f), false, false))
        assertTrue(defaultPlayerDragAtScrollBoundary(Offset(0f, -40f), false, false))
    }

    @Test fun overflowYieldsToScrollInTheDirectionContentCanMove() {
        val down = Offset(0f, 40f)
        val up = Offset(0f, -40f)
        assertFalse(defaultPlayerDragAtScrollBoundary(down, true, true))
        assertFalse(defaultPlayerDragAtScrollBoundary(up, true, true))

        assertTrue(defaultPlayerDragAtScrollBoundary(down, false, true))
        assertFalse(defaultPlayerDragAtScrollBoundary(up, false, true))
        assertFalse(defaultPlayerDragAtScrollBoundary(down, true, false))
        assertTrue(defaultPlayerDragAtScrollBoundary(up, true, false))
    }

    @Test fun horizontalAndUndecidedMotionStayAvailableToChildInput() {
        assertFalse(defaultPlayerDragAtScrollBoundary(Offset(60f, -40f), false, false))
        assertFalse(defaultPlayerDragAtScrollBoundary(Offset(-40f, 40f), false, false))
        assertFalse(defaultPlayerDragAtScrollBoundary(Offset.Zero, false, false))
    }
}
