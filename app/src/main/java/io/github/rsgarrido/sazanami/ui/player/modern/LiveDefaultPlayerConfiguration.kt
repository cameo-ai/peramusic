package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import io.github.rsgarrido.sazanami.data.PlayerTheme
import io.github.rsgarrido.sazanami.data.Song
import io.github.rsgarrido.sazanami.ui.player.PlayerMorphState
import io.github.rsgarrido.sazanami.ui.player.PlayerPresentation
import io.github.rsgarrido.sazanami.ui.player.PlayerPresentationIdentity
import io.github.rsgarrido.sazanami.ui.state.LocalDirectSeekGestureEnvironment

/** One revision for the screen, shared foreground, resource policy and both morph endpoints. */
internal data class LiveDefaultPlayerConfiguration(
    val applied: DefaultPlayerConfigurationSnapshot,
    val layout: DefaultPlayerLayout,
    val carousel: ModernArtworkCarouselPresentation?
) {
    val plan = DefaultPlayerRuntimePlan.from(applied, layout.arrangement)
    val hasCustomVerticalFlow = layout.arrangement == DefaultPlayerArrangement.Vertical &&
        plan.isCustomFlow(applied.appearance)
    val structure = DefaultPlayerMorphStructure.from(applied)
    val layoutBoundary = layout to structure
}

/** Retain the coordinator across collapse. The carousel still follows the expanded content lifetime. */
@Composable
internal fun rememberLiveDefaultPlayerConfiguration(
    identity: PlayerPresentationIdentity,
    committed: DefaultPlayerConfigurationSnapshot,
    morph: PlayerMorphState,
    width: Dp,
    height: Dp,
    preferredLandscapeLayout: ModernLandscapeLayout,
    insets: DefaultPlayerInsets,
    currentSong: Song?,
    previousSong: Song?,
    nextSong: Song?,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    composePlayerOverlays: Boolean
): LiveDefaultPlayerConfiguration? {
    if (identity != PlayerPresentationIdentity.Existing(PlayerTheme.DEFAULT)) return null
    val carousel = if (composePlayerOverlays && morph.shouldComposeExpanded && currentSong != null) {
        rememberModernArtworkCarouselPresentation(currentSong, previousSong, nextSong, onPreviousClick, onNextClick)
    } else null
    val seekEnvironment = LocalDirectSeekGestureEnvironment.current
    val applied = rememberAppliedDefaultPlayerConfiguration(
        committed, morph,
        seekActive = { carousel != null && seekEnvironment?.hasActiveDirectSeek == true },
        carouselIdle = { carousel?.state?.isIdle != false }
    )
    val fontScale = LocalDensity.current.fontScale
    val layout = remember(width, height, insets, fontScale, applied, preferredLandscapeLayout) {
        resolveDefaultPlayerLayout(width, height, insets, fontScale, applied.appearance,
            preferredLandscapeLayout = preferredLandscapeLayout, layoutConfiguration = applied.layout)
    }
    return remember(applied, layout, carousel) { LiveDefaultPlayerConfiguration(applied, layout, carousel) }
}

/** Keep both endpoint owners in agreement during the opt-in pending-measurement handoff. */
internal fun shouldShowExpandedWhileMeasuring(
    liveDefault: LiveDefaultPlayerConfiguration?,
    morph: PlayerMorphState
): Boolean = liveDefault != null && morph.progress > 0f &&
    morph.settledPresentation == PlayerPresentation.Expanded
