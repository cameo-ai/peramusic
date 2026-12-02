package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.player.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ModernTransportRenderingTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @OptIn(ExperimentalTestApi::class)
    @Test fun allNewSliderStylesPaintAContinuousPlayedBoundaryWithDistinctProfiles() {
        val kind = mutableStateOf(ModernSeekbarStyle.DOT_TRAIL)
        val position = mutableStateOf(50_000)
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(.75f),
                    LocalLayoutDirection provides LayoutDirection.Ltr
                ) {
                    // At this width the midpoint runs through the center dot, rather than a gap.
                    Box(Modifier.width(316.dp).background(Color.Black).testTag("transport-track-viewport")) {
                        ModernPlayerSeekBar(position.value, 100_000, {},
                            ModernSeekbarAppearance(style = kind.value, waveformSize = ModernWaveformSize.TALL),
                            waveformSeed = "sample coast", showElapsedTime = false, showTotalTime = false,
                            style = ModernPlayerDefaults.style().copy(inactiveTrackColor = Color(0xFF777777)))
                    }
                }
            }
        }
        val slider = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        val viewport = compose.onNodeWithTag("transport-track-viewport")
        val heights = listOf(ModernSeekbarStyle.DOT_TRAIL,
            ModernSeekbarStyle.STEPPED_RAIL, ModernSeekbarStyle.WAVEFORM_HORIZON).map { style ->
            fun capture(at: Int) = run {
                compose.runOnIdle { kind.value = style; position.value = at }
                val node = slider.fetchSemanticsNode()
                assertEquals("$style effective position in the slider", at.toFloat(),
                    node.config[SemanticsProperties.ProgressBarRangeInfo].current, 0f)
                // The slider's accessibility crop includes horizontal padding outside this surface.
                viewport.captureToImage().toPixelMap()
            }
            val half = capture(50_000)
            val empty = capture(0)
            val full = capture(100_000)
            val node = slider.fetchSemanticsNode()
            val sliderWidth = compose.runOnIdle { node.layoutInfo.coordinates.size.width }
            assertEquals("$style slider fills the black fixture", sliderWidth, half.width)
            val thumbWidth = with(node.layoutInfo.density) { 1.dp.roundToPx() }
            // Material places the track at thumbWidth / 2 and measures it at sliderWidth - thumbWidth.
            val trackLeft = thumbWidth / 2
            val trackRight = trackLeft + sliderWidth - thumbWidth
            val split = trackLeft + (trackRight - trackLeft) / 2f
            val playedRows = mutableSetOf<Int>()
            val playedColumns = mutableSetOf<Int>()
            val unplayedColumns = mutableSetOf<Int>()
            for (y in 0 until half.height) for (x in trackLeft until trackRight) {
                val played = full[x, y]
                val unplayed = empty[x, y]
                // Endpoint screenshots identify track pixels that actually switch from gray to bright.
                val trackPixel = played.red > .8f && unplayed.red in 0.30f..0.55f
                assertTrue("$style zero-progress track pixel ($x, $y) must not be bright: $unplayed",
                    unplayed.red <= .8f)
                when {
                    x + 1 <= split -> {
                        assertEquals("$style played pixel ($x, $y), clip x=$split", played, half[x, y])
                        if (trackPixel) {
                            playedRows += y
                            playedColumns += x
                        }
                    }
                    x >= split -> {
                        assertEquals("$style unplayed pixel ($x, $y), clip x=$split", unplayed, half[x, y])
                        if (trackPixel) unplayedColumns += x
                    }
                    // A pixel straddling a fractional clip can contain both colors.
                }
            }
            assertTrue("$style must paint a played region", playedRows.isNotEmpty())
            assertTrue("$style must paint an unplayed region", unplayedColumns.isNotEmpty())
            if (style == ModernSeekbarStyle.DOT_TRAIL) {
                assertTrue("The Dot Trail clip must cut a painted dot at x=$split",
                    split.toInt() - 1 in playedColumns && split.toInt() in unplayedColumns)
            }
            playedRows.size
        }
        assertTrue("Dots, raised steps and the waveform have distinct profiles", heights[0] < heights[1] && heights[1] < heights[2])
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun capsulePaintsTheGapOnlyWhenRevealedAndBothStylesKeepFiveActions() {
        val kind = mutableStateOf(ModernControlStyle.CAPSULE)
        val reveal = mutableFloatStateOf(1f)
        val calls = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalDensity provides Density(.75f)) {
                    Box(Modifier.width(480.dp).background(Color.Black)) {
                        ModernPlayerControlsContent(false, true, RepeatMode.ONE,
                            { calls += "play" }, { calls += "previous" }, { calls += "next" },
                            { calls += "shuffle" }, { calls += "repeat" }, ModernPlayerDefaults.style(),
                            appearance = ModernControlAppearance(style = kind.value,
                                distribution = ModernControlDistribution.SPREAD),
                            modifier = Modifier.testTag("transport"), expandedControlsAlpha = reveal.floatValue)
                    }
                }
            }
        }
        val labels = listOf(R.string.player_shuffle_on, R.string.player_previous_song, R.string.player_play,
            R.string.player_next_song, R.string.player_repeat_one)
        fun button(label: Int) = compose.onNode(hasClickAction() and hasContentDescription(compose.activity.getString(label)))
        fun gapColor() = compose.onNodeWithTag("transport").captureToImage().toPixelMap().let {
            // The spread layout leaves a gap between the 52 dp previous cell and the 82 dp center.
            it[it.width * 36 / 100, it.height / 2].red
        }
        val shown = gapColor()
        compose.runOnIdle { reveal.floatValue = 0f }
        val hidden = gapColor()
        assertTrue(shown > hidden + .07f)
        compose.runOnIdle { reveal.floatValue = 1f }
        for (value in listOf(ModernControlStyle.CAPSULE, ModernControlStyle.KEYCAPS)) {
            compose.runOnIdle { kind.value = value; calls.clear() }
            if (value == ModernControlStyle.KEYCAPS) assertEquals(hidden, gapColor(), .02f)
            compose.onAllNodes(hasClickAction()).assertCountEquals(5)
            val targets = labels.map { button(it).fetchSemanticsNode().boundsInRoot }
            assertTrue("$value ordered action bounds must not overlap: $targets",
                targets.zipWithNext().all { (before, after) -> before.right <= after.left })
            for (label in labels) button(label).performClick()
            compose.runOnIdle { assertEquals(listOf("shuffle", "previous", "play", "next", "repeat"), calls) }
        }
    }
}
