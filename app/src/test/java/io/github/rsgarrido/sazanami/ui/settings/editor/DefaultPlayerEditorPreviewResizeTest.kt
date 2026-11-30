package io.github.rsgarrido.sazanami.ui.settings.editor

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlayerEditorPreviewResizeTest {
    private val vertical = DefaultPlayerEditorPreviewArrangement.Vertical
    private val width = 412.dp

    @Test fun normalCompactRangeKeepsAUsefulPreviewAtBothEndsAndReservesSettingsSpace() {
        val availableAfterChrome = 560.dp
        val minimumSettings = compactEditorMinimumControlsHeight(1f)
        val bounds = requireNotNull(vertical.compactPreviewScaleRange(width, availableAfterChrome - minimumSettings))
        val lowest = vertical.viewport.height * bounds.start
        val default = vertical.viewport.height * DEFAULT_COMPACT_EDITOR_PREVIEW_SCALE.coerceIn(bounds)
        val highest = vertical.viewport.height * bounds.endInclusive
        assertTrue(lowest in 150.dp..180.dp)
        assertTrue(lowest < default && default < highest)
        assertTrue(default in 220.dp..285.dp)
        assertTrue(availableAfterChrome - default >= 260.dp)
        assertTrue(availableAfterChrome - highest >= minimumSettings - .01.dp)
    }

    @Test fun largerTextAndShortOrNarrowConstraintsCanRemoveTheCompactResizeRange() {
        val availableAfterChrome = 330.dp
        val normalBudget = availableAfterChrome - compactEditorMinimumControlsHeight(1f)
        val largeTextBudget = availableAfterChrome - compactEditorMinimumControlsHeight(1.8f)
        assertTrue(largeTextBudget < normalBudget)
        assertTrue(vertical.compactPreviewScaleRange(width, normalBudget) != null)
        assertNull(vertical.compactPreviewScaleRange(width, largeTextBudget))
        assertNull(DefaultPlayerEditorPreviewArrangement.WideWaveform.compactPreviewScaleRange(240.dp, 360.dp))
        assertNull(vertical.compactPreviewScaleRange(width, 0.dp))
    }

    @Test fun boundsAndCollapseKeepThePreferredScaleUntilAnEffectiveSizeChange() {
        val draft = DefaultPlayerEditorInspectionFixture("Resize sample").draft
        val session = DefaultPlayerEditorSession(draft)
        val wideBounds = requireNotNull(vertical.compactPreviewScaleRange(width, 410.dp))
        assertEquals(DEFAULT_COMPACT_EDITOR_PREVIEW_SCALE, session.preferredPreviewScale, 0f)
        assertFalse(session.resizePreview(Float.NaN, wideBounds))
        assertTrue(session.resizePreview(1f, wideBounds))
        val preferred = session.preferredPreviewScale
        assertEquals(wideBounds.endInclusive, preferred, 0f)

        val tightBounds = requireNotNull(vertical.compactPreviewScaleRange(width, 175.dp))
        assertTrue(tightBounds.endInclusive < preferred)
        assertFalse(session.resizePreview(1f, tightBounds))
        session.togglePreview(DefaultPlayerEditorShell.Compact)
        assertFalse(session.isPreviewExpanded(DefaultPlayerEditorShell.Compact))
        session.previewArrangement = DefaultPlayerEditorPreviewArrangement.Balanced
        session.togglePreview(DefaultPlayerEditorShell.Compact)
        assertTrue(session.isPreviewExpanded(DefaultPlayerEditorShell.Compact))
        assertEquals(preferred, session.preferredPreviewScale, 0f)

        assertTrue(session.resizePreview(0f, tightBounds))
        assertEquals(tightBounds.start, session.preferredPreviewScale, 0f)
        assertFalse(session.resizePreview(0f, tightBounds))
        assertSame(draft, session.draft)
        assertFalse(draft.isDirty)
    }
}
