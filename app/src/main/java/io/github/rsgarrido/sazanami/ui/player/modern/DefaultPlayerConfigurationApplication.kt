package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerStructuralActivity
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerStructuralApplication
import io.github.rsgarrido.sazanami.ui.player.PlayerMorphState
import io.github.rsgarrido.sazanami.ui.player.PlayerPresentation
import kotlinx.coroutines.flow.collect

/** A target mismatch also covers the interval before the animation coroutine starts. */
internal fun defaultPlayerStructuralActivity(
    progress: Float,
    target: PlayerPresentation,
    settled: PlayerPresentation,
    dragging: Boolean,
    animating: Boolean,
    carouselIdle: Boolean = true,
    seekActive: Boolean = false
): DefaultPlayerStructuralActivity = DefaultPlayerStructuralActivity(
    morphAtEndpoint = progress == (if (settled == PlayerPresentation.Expanded) 1f else 0f),
    morphMoving = dragging || animating || target != settled,
    carouselIdle = carouselIdle,
    seekActive = seekActive
)

/**
 * Keep this at presentation scope, outside the expanded subtree. [committed] comes from
 * the normalized request boundary, never the editor draft. Recreating this scope seeds a fresh
 * coordinator from the latest committed input. Geometry and host resize are derived downstream.
 *
 * A host that already has a carousel owner can supply its observable idle state, or true
 * after disposal. A participating seek environment supplies its actual direct transaction state.
 */
@Composable
internal fun rememberAppliedDefaultPlayerConfiguration(
    committed: DefaultPlayerConfigurationSnapshot,
    morph: PlayerMorphState,
    seekActive: () -> Boolean = { false },
    carouselIdle: () -> Boolean = { true }
): DefaultPlayerConfigurationSnapshot {
    val latestRequest by rememberUpdatedState(committed)
    val latestCarouselIdle by rememberUpdatedState(carouselIdle)
    val latestSeekActive by rememberUpdatedState(seekActive)
    val coordinator = remember(morph) { DefaultPlayerStructuralApplication(committed) }
    var applied by remember(coordinator) { mutableStateOf(coordinator.applied) }
    LaunchedEffect(coordinator) {
        fun activity() = defaultPlayerStructuralActivity(
            morph.progress, morph.targetPresentation, morph.settledPresentation,
            morph.isDragging, morph.isAnimating, latestCarouselIdle(), latestSeekActive()
        )
        snapshotFlow { latestRequest to activity() }.collect {
            // The collection may resume after a newer request or drag starts.
            applied = coordinator.request(latestRequest, activity())
        }
    }
    return applied
}
