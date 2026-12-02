package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.ui.state.*
import kotlin.math.abs
import kotlin.math.ceil
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Real Material3 gestures and production adapter, fake seek sink; no USB or decoder execution. Instrumentation only. */
class DirectSeekSliderGestureTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private var authority=DirectScrubAuthority(true,1,0,true)
    private val style=mutableStateOf(ModernSeekbarStyle.WAVEFORM_PREVIEW)
    private val requests=mutableListOf<Int>()
    private lateinit var environment: DirectSeekGestureEnvironment
    private val publishedPreviews = mutableListOf<Int>()
    private fun content(customPositionBar: Boolean=false, showRemaining: Boolean = false) {
        compose.setContent {
            val preview=remember {mutableStateOf<Int?>(null)}
            val committed = remember { mutableStateOf(0) }
            environment=remember {DirectSeekGestureEnvironment({authority}) {
                preview.value = it
                if (showRemaining && it != null) publishedPreviews += it
            }}
            MaterialTheme {
                CompositionLocalProvider(LocalDirectSeekGestureEnvironment provides environment) {
                    Box(Modifier.width(360.dp)) {
                        val seek: (Int)->Unit={
                            requests += it
                            if (showRemaining) committed.value = it
                            authority = authority.copy(seekSerial = authority.seekSerial + 1)
                        }
                        if(customPositionBar) {
                            val control=rememberDirectSeekGestureControl(seek)
                            Box(Modifier.width(360.dp).height(48.dp).testTag("customSeek").directSeekPositionInput(control,180000))
                        } else ModernPlayerSeekBar(currentPosition=preview.value ?: committed.value,duration=180000,
                            onSeekChange=seek,appearance=ModernPlayerAppearance.Default.seekbar.copy(
                                style = style.value,
                                durationDisplay = if (showRemaining) ModernDurationDisplay.REMAINING else ModernDurationDisplay.TOTAL,
                                timingPlacement = if (showRemaining) ModernTimingPlacement.ABOVE else ModernTimingPlacement.BELOW
                            ),
                            waveformSeed="gesture-test",style=ModernPlayerDefaults.style())
                    }
                }
            }
        }
    }
    private fun slider()=compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
    @Test fun newStylesSeekContinuouslyAndRemainingTimeFollowsPreviewCancelAndCommit() {
        content(showRemaining = true)
        val duration = 180_000
        val styles = listOf(ModernSeekbarStyle.STEPPED_RAIL, ModernSeekbarStyle.DOT_TRAIL, ModernSeekbarStyle.WAVEFORM_HORIZON)
        for (value in styles) {
            compose.runOnIdle { style.value = value }
            val slider = slider().assertIsDisplayed()
            slider.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(0f)) }
            val node = slider.fetchSemanticsNode()
            val root = compose.onRoot()
            val rootOrigin = root.fetchSemanticsNode().boundsInRoot.topLeft
            val inputBounds = compose.runOnIdle { node.layoutInfo.coordinates.boundsInRoot() }
            val sliderWidth = inputBounds.width
            val thumbWidth = with(node.layoutInfo.density) { 1.dp.roundToPx() }
            val trackWidth = sliderWidth - thumbWidth
            assertTrue("$value slider must have a positive seek span", trackWidth > 0)
            val rtl = node.layoutInfo.layoutDirection == LayoutDirection.Rtl
            // Inject relative to the real Slider layout. TalkBack bounds extend to either side.
            fun touchAt(fraction: Float): Offset {
                val fromStart = thumbWidth / 2f + fraction * trackWidth
                val localX = if (rtl) sliderWidth - fromStart else fromStart
                return Offset(inputBounds.left + localX, inputBounds.center.y) - rootOrigin
            }
            val millisPerPixel = ceil(duration.toDouble() / trackWidth).toInt()
            fun matches(position: Int, fraction: Float): Boolean =
                abs(position - (duration * fraction).toInt()) <= millisPerPixel
            fun details(phase: String, fraction: Float) =
                "$value $phase at ${touchAt(fraction)}, slider=$inputBounds, thumb=${thumbWidth}px, " +
                    "semantics=${node.boundsInRoot}, rtl=$rtl, expected ${(duration * fraction).toInt()}ms ± ${millisPerPixel}ms, " +
                    "requests=$requests, previews=$publishedPreviews"

            compose.runOnIdle { requests.clear(); publishedPreviews.clear() }
            root.performTouchInput {
                down(touchAt(.11f))
                moveTo(touchAt(.437f))
                cancel()
            }
            compose.onNodeWithText("−3:00", useUnmergedTree = true).assertIsDisplayed()
            compose.runOnIdle {
                assertTrue(details("canceled drag committed", .437f), requests.isEmpty())
                assertTrue(details("canceled drag preview", .437f), publishedPreviews.any { matches(it, .437f) })
                assertFalse("$value canceled drag must release the transaction", environment.hasActiveDirectSeek)
                publishedPreviews.clear()
            }
            root.performTouchInput {
                down(touchAt(.17f))
                moveTo(touchAt(.613f))
                up()
            }
            val committed = compose.runOnIdle {
                assertEquals(details("drag commit count", .613f), 1, requests.size)
                assertTrue(details("drag target", .613f), matches(requests.single(), .613f))
                publishedPreviews.clear()
                requests.single()
            }
            compose.onNodeWithText(resolveModernSeekbarValues(committed, duration)
                .durationLabel(ModernDurationDisplay.REMAINING), useUnmergedTree = true).assertIsDisplayed()
            root.performTouchInput { click(touchAt(.287f)) }
            val tapped = compose.runOnIdle {
                assertEquals(details("tap commit count", .287f), 2, requests.size)
                assertTrue(details("tap target", .287f), matches(requests.last(), .287f))
                assertFalse("$value completed tap must release the transaction", environment.hasActiveDirectSeek)
                requests.last()
            }
            compose.onNodeWithText(resolveModernSeekbarValues(tapped, duration)
                .durationLabel(ModernDurationDisplay.REMAINING), useUnmergedTree = true).assertIsDisplayed()
        }
    }
    @Test fun realWaveformAndClassicDragCommitOnlyTheFinalValueOncePerGesture() {
        content()
        for(value in listOf(ModernSeekbarStyle.WAVEFORM_PREVIEW,ModernSeekbarStyle.CLASSIC_BAR,ModernSeekbarStyle.WAVEFORM_PEAKS)) {
            compose.runOnIdle {style.value=value;requests.clear()}
            slider().performTouchInput {down(Offset(width*.2f,centerY));moveTo(Offset(width*.4f,centerY))}
            compose.runOnIdle {assertTrue("Intermediate drag dispatched a seek",requests.isEmpty())}
            // No idle boundary between the final delta and up: Material3 may still have a queued value callback.
            slider().performTouchInput {moveTo(Offset(width*.8f,centerY));up()}
            compose.runOnIdle {
                assertEquals(1,requests.size)
                assertTrue("The final target must follow the last move, not the earlier 40% preview",requests.single() in 126000..162000)
            }
        }
    }
    @OptIn(ExperimentalTestApi::class)
    @Test fun independentTapsAccessibilityAndKeyboardReachTheSinkOnceEach() {
        content()
        // Adjacent taps are injected together; the second must not overwrite an unfinished first interaction.
        slider().performTouchInput {click(Offset(width*.3f,centerY));click(Offset(width*.6f,centerY))}
        compose.runOnIdle {assertEquals(2,requests.size)}
        slider().performSemanticsAction(SemanticsActions.SetProgress) {it(90000f)}
        compose.runOnIdle {assertEquals(3,requests.size);assertEquals(90000,requests.last())}
        slider().performSemanticsAction(SemanticsActions.RequestFocus) {it()}
        slider().performKeyInput {pressKey(Key.DirectionRight)}
        compose.runOnIdle {assertEquals(4,requests.size)}
    }
    @Test fun cancellationAndNewGenerationDoNotCommitOldTouchButNextTapStillWorks() {
        content()
        slider().performTouchInput {down(center);moveTo(Offset(width*.6f,centerY));cancel()}
        compose.runOnIdle {assertTrue(requests.isEmpty())}
        slider().performTouchInput {down(center);moveTo(Offset(width*.7f,centerY))}
        compose.runOnIdle {authority=authority.copy(generation=2);environment.observe()}
        slider().performTouchInput {moveTo(Offset(width*.8f,centerY));up()}
        compose.runOnIdle {assertTrue(requests.isEmpty())}
        slider().performTouchInput {click(Offset(width*.5f,centerY))}
        compose.runOnIdle {assertEquals(1,requests.size)}
    }
    @Test fun twoFingersCancelWithoutACommitAndModeDisableDoesNotLeakIntoNormalPlayback() {
        content()
        slider().performTouchInput {
            down(0,Offset(width*.3f,centerY));moveTo(0,Offset(width*.4f,centerY))
            down(1,Offset(width*.7f,centerY));moveTo(0,Offset(width*.5f,centerY));up(1);up(0)
        }
        compose.runOnIdle {assertTrue(requests.isEmpty())}
        slider().performTouchInput {down(center);moveTo(Offset(width*.6f,centerY))}
        compose.runOnIdle {authority=authority.copy(enabled=false);environment.observe()}
        slider().performTouchInput {moveTo(Offset(width*.8f,centerY));up()}
        compose.runOnIdle {assertTrue(requests.isEmpty())}
        slider().performTouchInput {click(Offset(width*.5f,centerY))}
        compose.runOnIdle {assertEquals(1,requests.size)}
    }
    @Test fun sharedFlipRackCassettePositionHandlerCommitsOnceAndRetainsNormalImmediateChanges() {
        content(customPositionBar=true)
        val bar=compose.onNodeWithTag("customSeek")
        bar.performTouchInput {down(Offset(width*.2f,centerY));moveTo(Offset(width*.4f,centerY))}
        compose.runOnIdle {assertTrue(requests.isEmpty())}
        bar.performTouchInput {moveTo(Offset(width*.8f,centerY));up()}
        compose.runOnIdle {assertEquals(1,requests.size);assertTrue(requests.single() in 143990..144010)}
        compose.runOnIdle {authority=authority.copy(enabled=false);environment.observe();requests.clear()}
        bar.performTouchInput {down(Offset(width*.2f,centerY));moveTo(Offset(width*.4f,centerY))}
        compose.runOnIdle {assertTrue(requests.size>=2)}
        bar.performTouchInput {up()}
        compose.runOnIdle {assertTrue(requests.size>=2)}
    }
}
