package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.LayoutDirection
import io.github.rsgarrido.sazanami.ui.state.rememberDirectSeekGestureControl

/** Material slider inputs supplied to visuals; no renderer needs to discover a live seek environment. */
@OptIn(ExperimentalMaterial3Api::class)
internal class ModernSeekbarInput(
    val state: SliderState,
    val interactions: MutableInteractionSource,
    val modifier: Modifier,
    val onThumbWidthChanged: (Int) -> Unit = {}
)

/** Called inside the selected slider branch, retaining style-disposal and cancellation lifetimes. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun rememberLiveModernSeekbarInput(
    safePosition: Int,
    safeDuration: Int,
    onSeekChange: (Int) -> Unit
): ModernSeekbarInput {
    val gesture = rememberDirectSeekGestureControl(onSeekChange)
    gesture.sliderDuration = safeDuration
    var thumbWidth by remember { mutableIntStateOf(0) }
    val reverse = LocalLayoutDirection.current == LayoutDirection.Rtl
    val sliderState = remember(safeDuration) {
        SliderState(safePosition.toFloat(), valueRange = 0f..safeDuration.toFloat())
    }
    sliderState.value = safePosition.toFloat()
    sliderState.onValueChange = { gesture.change(it.toInt()) }
    sliderState.onValueChangeFinished = gesture::finish
    val interactions = remember(gesture, sliderState) {
        gesture.interactions(MutableInteractionSource()) { sliderState.isDragging }
    }
    return ModernSeekbarInput(
        state = sliderState,
        interactions = interactions,
        modifier = Modifier.fillMaxWidth()
            .then(gesture.sliderPointerModifier({ thumbWidth }, reverse))
            .then(gesture.keyboardModifier())
            .semantics {
                setProgress { gesture.immediate(it.coerceIn(0f, safeDuration.toFloat()).toInt()); true }
            },
        onThumbWidthChanged = { thumbWidth = it }
    )
}

/** No direct-seek owner, ambient reads, commands, or seeking semantics in a display-only preview. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun rememberReadOnlyModernSeekbarInput(safePosition: Int, safeDuration: Int): ModernSeekbarInput {
    val sliderState = remember(safeDuration) {
        SliderState(safePosition.toFloat(), valueRange = 0f..safeDuration.toFloat())
    }
    sliderState.value = safePosition.toFloat()
    sliderState.onValueChange = {}
    sliderState.onValueChangeFinished = {}
    return ModernSeekbarInput(
        state = sliderState,
        interactions = remember { MutableInteractionSource() },
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }
    )
}
