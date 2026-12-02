package io.github.rsgarrido.sazanami.player.customization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class DefaultPlayerStructuralApplicationTest {
    private val idle = DefaultPlayerStructuralActivity(true, false, true, false)

    @Test fun everyInputOwnerDefersChangesAndOnlyTheLatestRequestAppliesWhenIdle() {
        val busyStates = listOf(idle.copy(morphAtEndpoint = false), idle.copy(morphMoving = true),
            idle.copy(carouselIdle = false), idle.copy(seekActive = true), idle.copy(lyricsMoving = true))
        for (busy in busyStates) {
            val gate = DefaultPlayerStructuralApplication("original")
            assertEquals("original", gate.request("first", busy))
            assertEquals("original", gate.request("latest", busy))
            assertEquals("original", gate.advance(busy))
            assertEquals("latest", gate.advance(idle))
            assertEquals("latest", gate.advance(idle))
        }
    }

    @Test fun requestingTheAppliedValueCancelsAnEarlierPendingRequest() {
        val gate = DefaultPlayerStructuralApplication("original")
        val dragging = idle.copy(morphMoving = true)
        gate.request("other", dragging)
        gate.request("original", dragging)
        assertEquals("original", gate.advance(idle))
        assertEquals("new", gate.request("new", idle))
    }

    @Test fun reversingMotionOrChangingBusyOwnersCannotApplyThePendingRequestEarly() {
        val gate = DefaultPlayerStructuralApplication(1)
        gate.request(2, idle.copy(morphAtEndpoint = false, morphMoving = true))
        assertEquals(1, gate.advance(idle.copy(morphAtEndpoint = false)))
        assertEquals(1, gate.advance(idle.copy(carouselIdle = false)))
        assertEquals(1, gate.advance(idle.copy(seekActive = true)))
        assertEquals(2, gate.advance(idle))
    }

    @Test fun reSendingAnEqualValueKeepsTheAppliedSnapshotAndDiscardsPendingWork() {
        data class Snapshot(val value: String)
        val initial = Snapshot("original")
        val gate = DefaultPlayerStructuralApplication(initial)
        gate.request(Snapshot("pending"), idle.copy(morphMoving = true))
        assertSame(initial, gate.request(Snapshot("original"), idle.copy(morphMoving = true)))
        assertSame(initial, gate.advance(DefaultPlayerStructuralActivity(morphAtEndpoint = true, morphMoving = false)))
    }
}
