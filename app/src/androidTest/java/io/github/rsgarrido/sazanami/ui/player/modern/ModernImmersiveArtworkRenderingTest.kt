package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class ModernImmersiveArtworkRenderingTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun scrolledDetailsDoNotPaintIntoTheReservedStatusBand() {
        val base = ModernPlayerAppearance.Default
        val appearance = base.copy(showStatusBar = false,
            artwork = base.artwork.copy(presentation = ModernArtworkPresentation.IMMERSIVE))
        val layout = resolveDefaultPlayerLayout(200.dp, 156.dp, DefaultPlayerInsets(top = 24.dp),
            appearance = appearance)
        val plan = DefaultPlayerRuntimePlan.from(DefaultPlayerConfigurationSnapshot.fromLegacy(appearance),
            layout.arrangement)
        compose.setContent {
            Box(Modifier.size(200.dp, 156.dp).background(Color.Blue).testTag("immersive_scroll_band")) {
                DefaultPlayerPresentation(
                    appearance = appearance,
                    layout = layout,
                    scrollState = rememberScrollState(Int.MAX_VALUE),
                    runtimePlan = plan,
                    artwork = { Box(Modifier.fillMaxWidth().height(requireNotNull(layout.immersiveArtworkHeight))
                        .background(Color.Green)) },
                    metadata = {},
                    utilityActions = {},
                    progress = { Box(Modifier.fillMaxWidth().height(200.dp).background(Color.Red)) },
                    controls = { Box(Modifier.fillMaxWidth().height(36.dp)) }
                )
            }
        }
        val node = compose.onNodeWithTag("immersive_scroll_band")
        val density = node.fetchSemanticsNode().layoutInfo.density
        val image = node.captureToImage().toPixelMap()
        assertTrue(image[image.width / 2, with(density) { 12.dp.roundToPx() }].blue > .95f)
        assertTrue(image[image.width / 2, with(density) { 32.dp.roundToPx() }].red > .95f)
    }

    @Test fun trackDetailsDrawAboveTheArtworkWhileLocalAttenuationProtectsBothForegrounds() {
        val base = ModernPlayerAppearance.Default
        val appearance = base.copy(artwork = base.artwork.copy(presentation = ModernArtworkPresentation.IMMERSIVE,
            immersiveTrackDetailsPlacement = ModernImmersiveTrackDetailsPlacement.OVER_FADE))
        val layout = resolveDefaultPlayerLayout(200.dp, 620.dp, appearance = appearance)
        val plan = DefaultPlayerRuntimePlan.from(DefaultPlayerConfigurationSnapshot.fromLegacy(appearance),
            layout.arrangement)
        val darkBackground = mutableStateOf(true)
        val artworkHeight = requireNotNull(layout.immersiveArtworkHeight)
        val inset = layout.immersiveTrackDetailsInset
        assertTrue(inset > 12.dp)
        compose.setContent {
            val insetPx = with(LocalDensity.current) { inset.toPx() }
            val painter = remember(insetPx) {
                val artwork = object : Painter() {
                    override val intrinsicSize = Size(200f, 200f)
                    override fun DrawScope.onDraw() = drawRect(if (darkBackground.value) Color.White else Color.Black)
                }
                ImmersiveArtworkPainter(artwork, { ModernArtworkFit.CROP },
                    { appearance.artwork.immersiveFade }, { 1f },
                    { insetPx })
            }
            Box(Modifier.size(200.dp, 620.dp).background(if (darkBackground.value) Color.Black else Color.White)
                .testTag("immersive_details_pixels")) {
                DefaultPlayerPresentation(appearance, layout, runtimePlan = plan,
                    artwork = {
                        Image(painter, null, Modifier.fillMaxWidth().height(artworkHeight),
                            contentScale = ContentScale.FillBounds)
                    },
                    metadata = {
                        Box(Modifier.fillMaxWidth().height(76.dp).testTag("immersive_details_marker")) {
                            Box(Modifier.width(26.dp).height(9.dp).background(Color.Magenta))
                        }
                    },
                    utilityActions = {},
                    progress = {},
                    controls = {})
            }
        }
        val root = compose.onNodeWithTag("immersive_details_pixels")
        val density = root.fetchSemanticsNode().layoutInfo.density
        for (dark in listOf(true, false)) {
            compose.runOnIdle { darkBackground.value = dark }
            val frame = root.captureToImage().toPixelMap()
            val marker = compose.onNodeWithTag("immersive_details_marker").fetchSemanticsNode().boundsInRoot
            val top = (marker.top - root.fetchSemanticsNode().boundsInRoot.top).toInt()
            val y = top + with(density) { 3.dp.roundToPx() }
            val artworkEnd = with(density) { artworkHeight.roundToPx() }
            assertTrue(y < artworkEnd)
            val markerPixel = frame[with(density) { 22.dp.roundToPx() }, y]
            assertTrue(markerPixel.red > .95f && markerPixel.green < .05f && markerPixel.blue > .95f)
            assertTrue(if (dark) frame[frame.width / 2, y].red < .16f else frame[frame.width / 2, y].red > .84f)
            assertTrue(if (dark) frame[frame.width / 2, artworkEnd / 3].red > .95f
                else frame[frame.width / 2, artworkEnd / 3].red < .05f)
            val step = with(density) { 8.dp.roundToPx() }
            val middle = frame.width / 2
            val above = frame[middle, top - step].red
            val atDetails = frame[middle, top].red
            val below = frame[middle, top + step].red
            assertTrue("Abrupt opacity change at the details boundary for dark background=$dark",
                abs((atDetails - above) - (below - atDetails)) < .12f)
        }
    }

    @Test fun foregroundMaskRevealsBothSidesOfTheActualBackgroundAndTracksMorphProgress() {
        val fade = mutableStateOf(ModernImmersiveArtworkFade.SHORT)
        val progress = mutableStateOf(1f)
        val fit = mutableStateOf(ModernArtworkFit.CROP)
        compose.setContent {
            val painter = remember {
                val artwork = object : Painter() {
                    override val intrinsicSize = Size(300f, 100f)
                    override fun DrawScope.onDraw() = drawRect(Color.Red)
                }
                ImmersiveArtworkPainter(artwork, { fit.value }, { fade.value }, { progress.value })
            }
            Box(Modifier.size(160.dp, 120.dp)
                .background(Brush.horizontalGradient(listOf(Color.Blue, Color.Green)))
                .testTag("immersive_artwork_pixels")) {
                Image(painter, null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
            }
        }
        fun frame() = compose.onNodeWithTag("immersive_artwork_pixels").captureToImage().toPixelMap()
        val intermediatePixels = ModernImmersiveArtworkFade.entries.map {
            compose.runOnIdle { fade.value = it }
            val image = frame()
            val left = image[image.width / 4, image.height - 1]
            val right = image[3 * image.width / 4, image.height - 1]
            assertTrue("Opaque upper artwork for $it", image[image.width / 2, image.height / 8].red > .95f)
            assertTrue("Actual colored background for $it", left.red < .1f && right.red < .1f)
            assertTrue(left.blue > left.green && right.green > right.blue)
            image[image.width / 2, image.height * 3 / 4].red
        }
        assertTrue(intermediatePixels.zipWithNext().all { (shorter, longer) -> shorter > longer + .1f })
        compose.runOnIdle { progress.value = 0f }
        val collapsed = frame()
        assertTrue(collapsed[collapsed.width / 2, collapsed.height - 1].red > .95f)
        compose.runOnIdle { progress.value = .5f }
        val morph = frame()
        assertTrue(morph[morph.width / 2, morph.height - 1].red in 0.45f..0.60f)
        compose.runOnIdle { progress.value = 1f; fit.value = ModernArtworkFit.SHOW_FULL }
        val contained = frame()
        // The wide image is centered and ends at approximately 72% of the allocation.
        assertTrue(contained[contained.width / 2, contained.height / 2].red > .75f)
        assertTrue(contained[contained.width / 2, (contained.height * .716f).toInt()].red < .12f)
        assertTrue(contained[contained.width / 2, contained.height * 4 / 5].red < .05f)
    }
}
