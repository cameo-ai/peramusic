package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.normalizeDefaultPlayerLayout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModernTransportPresentationTest {
    @Test fun emphasisKeepsLegacySizesAndFitsFiveReachableTargetsWhenWidthPermits() {
        for (size in ModernControlSize.entries) {
            val base = ModernControlAppearance(size = size)
            val standard = resolveModernControlRowLayout(base, 380f)
            assertEquals(size.primarySizeDp.toFloat(), standard.primarySizeDp, 0f)
            assertEquals(size.modeContainerSizeDp.toFloat(), standard.secondarySizeDp, 0f)
            val uniform = resolveModernControlRowLayout(base.copy(emphasis = ModernPlayPauseEmphasis.UNIFORM), 380f)
            assertEquals(uniform.secondarySizeDp, uniform.primarySizeDp, 0f)
            assertEquals(uniform.navigationIconSizeDp, uniform.primaryIconSizeDp, 0f)
            val prominent = base.copy(emphasis = ModernPlayPauseEmphasis.PROMINENT,
                distribution = ModernControlDistribution.COMPACT)
            assertEquals(standard.primarySizeDp * 1.20f,
                resolveModernControlRowLayout(prominent, 500f).primarySizeDp, .01f)
            for (width in listOf(240f, 276f, 328f)) {
                val constrained = resolveModernControlRowLayout(prominent, width)
                assertTrue(constrained.primarySizeDp >= 48f)
                assertTrue(constrained.secondarySizeDp >= 48f)
                assertTrue(constrained.requiredWidthDp <= width + .001f)
                assertTrue(constrained.rowWidthDp <= width)
            }
        }
    }

    @Test fun horizontalDistributionUsesBoundedGapsAndRetainsStandardWidths() {
        val standard = ModernControlAppearance()
        val compact = standard.copy(distribution = ModernControlDistribution.COMPACT)
        val spread = standard.copy(distribution = ModernControlDistribution.SPREAD)
        fun tabletWidth(appearance: ModernControlAppearance) =
            resolveModernControlRowLayout(appearance, minOf(700f, appearance.horizontalRegionCapDp())).rowWidthDp
        assertEquals(standard.preferredControlWidthDp + 8f, tabletWidth(compact), 0f)
        assertEquals(standard.preferredControlWidthDp + 96f, tabletWidth(standard), 0f)
        assertEquals(standard.preferredControlWidthDp + 144f, tabletWidth(spread), 0f)
        assertEquals(328f, resolveModernControlRowLayout(spread, 328f).rowWidthDp, 0f)
    }

    @Test fun distributionsSeparateControlsWhenRoomExistsAndConvergeWhenItDoesNot() {
        val sizes = intArrayOf(52, 52, 98, 52, 52)
        fun positions(arrangement: Arrangement.Horizontal, width: Int, direction: LayoutDirection) =
            IntArray(sizes.size).also { positions ->
                with(arrangement) { Density(1f).arrange(width, sizes, direction, positions) }
            }
        val standard = positions(Arrangement.SpaceBetween, 380, LayoutDirection.Ltr)
        val spread = positions(SpreadControlArrangement, 380, LayoutDirection.Ltr)
        val compactWidth = resolveModernControlRowLayout(
            ModernControlAppearance(emphasis = ModernPlayPauseEmphasis.PROMINENT,
                distribution = ModernControlDistribution.COMPACT),
            380f
        ).rowWidthDp
        assertEquals(314.4f, compactWidth, .01f)
        val margins = (380 - 314) / 2
        val compact = positions(Arrangement.SpaceBetween, 314, LayoutDirection.Ltr)
            .map { it + margins }.toIntArray()
        assertArrayEquals(intArrayOf(33, 87, 141, 241, 295), compact)
        assertEquals(margins, 380 - compact.last() - sizes.last())
        assertArrayEquals(intArrayOf(0, 71, 141, 258, 328), standard)
        assertArrayEquals(intArrayOf(0, 66, 141, 262, 328), spread)
        assertArrayEquals(spread.mapIndexed { i, x -> 380 - x - sizes[i] }.toIntArray(),
            positions(SpreadControlArrangement, 380, LayoutDirection.Rtl))
        assertArrayEquals(
            positions(Arrangement.SpaceBetween, sizes.sum(), LayoutDirection.Ltr),
            positions(SpreadControlArrangement, sizes.sum(), LayoutDirection.Ltr)
        )
        assertTrue((0 until sizes.lastIndex).all { spread[it] + sizes[it] <= spread[it + 1] })
    }

    @Test fun remainingTimeFollowsClampedEffectivePositionAndLegacyFormatting() {
        fun remaining(position: Int, duration: Int = 324_000) =
            resolveModernSeekbarValues(position, duration).durationLabel(ModernDurationDisplay.REMAINING)
        assertEquals("−5:24", remaining(0))
        assertEquals("−3:39", remaining(105_000))
        assertEquals("−0:01", remaining(323_000))
        assertEquals("0:00", remaining(323_001))
        assertEquals("0:00", remaining(350_000))
        assertEquals("−5:24", remaining(-1))
        assertEquals("0:00", remaining(1, Int.MIN_VALUE))
        assertEquals("0:00", remaining(1, 0))
        assertEquals("−76:01", remaining(0, 4_561_000))
        assertEquals("5:24", resolveModernSeekbarValues(105_000, 324_000).durationLabel(ModernDurationDisplay.TOTAL))
    }

    @Test fun timingRowsHaveAResponsiveBudgetAndNoGapWhenAbsent() {
        assertEquals(20.dp, timingLabelsHeight(360.dp, 1f, ModernTimingSize.STANDARD, true, true))
        assertEquals(17.dp, timingLabelsHeight(360.dp, 1f, ModernTimingSize.COMPACT, true, true))
        assertEquals(24.dp, timingLabelsHeight(360.dp, 1f, ModernTimingSize.LARGE, true, true))
        assertEquals(96.dp, timingLabelsHeight(260.dp, 2f, ModernTimingSize.LARGE, true, true))
        assertEquals(48.dp, timingLabelsHeight(260.dp, 2f, ModernTimingSize.LARGE, false, true))
        assertEquals(0.dp, timingLabelsHeight(260.dp, 2f, ModernTimingSize.LARGE, false, false))
        val above = resolveModernSeekbarVerticalLayout(48f, 24f, placement = ModernTimingPlacement.ABOVE)
        assertEquals(above.timingBottom, above.trackTop, 0f)
        val hidden = resolveModernSeekbarVerticalLayout(48f, 0f, 8f, ModernTimingPlacement.ABOVE)
        assertEquals(0f, hidden.trackTop, 0f)
        assertEquals(48f, hidden.trackBottom, 0f)
    }

    @Test fun timingAndEmphasisBudgetsCanAddOverflowAndExpandTheDedicatedWideRegion() {
        val baseline = ModernPlayerAppearance.Default
        val large = baseline.copy(
            controls = baseline.controls.copy(size = ModernControlSize.LARGE, emphasis = ModernPlayPauseEmphasis.PROMINENT),
            seekbar = baseline.seekbar.copy(timingSize = ModernTimingSize.LARGE, waveformSize = ModernWaveformSize.TALL)
        )
        val widths = 412.dp
        val heights = (500..900).map { it.dp }
        val appearanceOnlyOverflow = heights.any { height ->
            !resolveDefaultPlayerLayout(widths, height, fontScale = 1.35f, appearance = baseline).scrollVertical &&
                resolveDefaultPlayerLayout(widths, height, fontScale = 1.35f, appearance = large).scrollVertical
        }
        assertTrue(appearanceOnlyOverflow)
        val wide = resolveDefaultPlayerLayout(1280.dp, 820.dp, appearance = large,
            preferredLandscapeLayout = ModernLandscapeLayout.WIDE_WAVEFORM)
        assertEquals(DefaultPlayerArrangement.WideWaveform, wide.arrangement)
        assertEquals(88.dp, wide.progressRegionHeight)
    }

    @Test fun geometryDistinguishesVisibleSizingAndIgnoresDrawOnlyAndHiddenChanges() {
        val base = DefaultPlayerConfigurationSnapshot.fromLegacy(ModernPlayerAppearance.Default)
        val appearance = base.appearance
        val decorative = appearance.copy(controls = appearance.controls.copy(style = ModernControlStyle.KEYCAPS),
            seekbar = appearance.seekbar.copy(durationDisplay = ModernDurationDisplay.REMAINING))
        assertEquals(DefaultPlayerMorphStructure.from(base), DefaultPlayerMorphStructure.from(base.copy(appearance = decorative)))
        val moved = decorative.copy(seekbar = decorative.seekbar.copy(timingPlacement = ModernTimingPlacement.ABOVE))
        assertNotEquals(DefaultPlayerMorphStructure.from(base), DefaultPlayerMorphStructure.from(base.copy(appearance = moved)))
        val larger = appearance.copy(seekbar = appearance.seekbar.copy(timingSize = ModernTimingSize.LARGE))
        val spaced = appearance.copy(controls = appearance.controls.copy(distribution = ModernControlDistribution.SPREAD))
        val emphasized = appearance.copy(controls = appearance.controls.copy(emphasis = ModernPlayPauseEmphasis.PROMINENT))
        for (geometryChange in listOf(larger, spaced, emphasized)) {
            assertNotEquals(DefaultPlayerMorphStructure.from(base),
                DefaultPlayerMorphStructure.from(base.copy(appearance = geometryChange)))
        }
        val hidden = base.copy(layout = normalizeDefaultPlayerLayout(
            DefaultPlayerLayoutRequest(hiddenElementIds = listOf("elapsed_time", "total_time"))
        ).configuration)
        assertEquals(DefaultPlayerMorphStructure.from(hidden), DefaultPlayerMorphStructure.from(hidden.copy(appearance = moved)))
    }

    @Test fun newTrackMarksAreBoundedAndPlayedPixelsFollowTheContinuousSliderAxis() {
        assertEquals(1, progressMarkCount(1f, 10f, 64))
        assertEquals(23, progressMarkCount(230f, 10f, 64))
        assertEquals(64, progressMarkCount(1_600f, 10f, 64))
        assertEquals(0f to 43.25f, modernProgressClip(100f, .4325f, rtl = false))
        assertEquals(56.75f to 100f, modernProgressClip(100f, .4325f, rtl = true))
        assertEquals(100f to 100f, modernProgressClip(100f, -1f, rtl = true))
        assertEquals(0f to 100f, modernProgressClip(100f, 2f, rtl = false))
        assertTrue(ModernSeekbarStyle.WAVEFORM_HORIZON.usesWaveformData)
        assertFalse(ModernSeekbarStyle.STEPPED_RAIL.usesWaveformData)
        assertFalse(ModernSeekbarStyle.DOT_TRAIL.usesWaveformData)
    }
}
