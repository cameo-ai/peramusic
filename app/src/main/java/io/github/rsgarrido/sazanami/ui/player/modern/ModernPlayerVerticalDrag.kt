package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.Velocity
import io.github.rsgarrido.sazanami.ui.player.PlayerLyricsTransitionState
import io.github.rsgarrido.sazanami.ui.player.PlayerMorphState
import io.github.rsgarrido.sazanami.ui.player.PlayerPresentation
import io.github.rsgarrido.sazanami.ui.state.LocalDirectSeekGestureEnvironment
import kotlin.math.abs
import kotlin.math.sign

/** Shared with the visible morph metadata so an artist tap never blocks existing vertical drags. */
@Composable
internal fun rememberModernPlayerVerticalDragModifier(
    playerMorphState: PlayerMorphState,
    lyricsTransitionState: PlayerLyricsTransitionState,
    containerHeightPx: Float,
    defaultMorphDragRangePx: Float?
): Modifier {
    var isMorphDrag by remember { mutableStateOf(false) }
    val verticalDragState = rememberDraggableState { deltaY ->
        if (playerMorphState.progress < 1f && lyricsTransitionState.progress == 0f) {
            isMorphDrag = true
            playerMorphState.dragBy(deltaY)
        } else if (deltaY < 0f || lyricsTransitionState.progress > 0f) {
            if (lyricsTransitionState.progress == 0f) {
                lyricsTransitionState.beginOpeningDrag()
            }
            lyricsTransitionState.dragOpeningBy(deltaY, containerHeightPx)
            playerMorphState.updateProgressFromDrag(1f)
        } else {
            isMorphDrag = true
            playerMorphState.dragBy(deltaY)
        }
    }
    return Modifier.draggable(
        state = verticalDragState,
        orientation = Orientation.Vertical,
        onDragStarted = {
            isMorphDrag = playerMorphState.progress < 1f
            if (defaultMorphDragRangePx != null) {
                playerMorphState.beginDragWithRange(defaultMorphDragRangePx)
            } else {
                playerMorphState.beginDrag(containerHeightPx)
            }
        },
        enabled = !lyricsTransitionState.lyricsInteractive,
        onDragStopped = { velocityY ->
            if (!isMorphDrag && (
                lyricsTransitionState.progress > 0f ||
                        playerMorphState.progress >= 1f &&
                        velocityY <= PlayerLyricsTransitionState.OPEN_VELOCITY_PX_PER_SECOND
                )
            ) {
                playerMorphState.snapTo(PlayerPresentation.Expanded)
                lyricsTransitionState.settleOpening(velocityY)
            } else {
                playerMorphState.endDrag(velocityY)
            }
            isMorphDrag = false
        }
    )
}

/**
 * Settle ownership at touch slop, before the scrollable's Main-pass detector. A drag that can
 * scroll stays with the scrollable even if it later reaches an edge. Keep this modifier on the
 * stationary expanded host, ahead of the lyrics input fence, for the lifetime of a captured drag.
 */
@Composable
internal fun rememberDefaultPlayerScrollBoundaryDrag(
    scrollState: ScrollState,
    player: PlayerMorphState,
    lyrics: PlayerLyricsTransitionState,
    inputEnabled: Boolean,
    morphRangePx: () -> Float
): Modifier {
    if (!inputEnabled) return Modifier
    val range by rememberUpdatedState(morphRangePx)
    val seek = LocalDirectSeekGestureEnvironment.current
    return Modifier.pointerInput(scrollState, player, lyrics, seek) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.isConsumed || lyrics.lyricsOwnsInput || lyrics.isDragging ||
                player.progress <= 0f || scrollState.isScrollInProgress) return@awaitEachGesture

            val tracker = VelocityTracker().apply { addPointerInputChange(down) }
            var travel = Offset.Zero
            val slop = viewConfiguration.touchSlop
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (!change.pressed || change.isConsumed || event.changes.count { it.pressed } != 1 ||
                    lyrics.lyricsOwnsInput || lyrics.isDragging ||
                    seek?.hasActiveDirectSeek == true) return@awaitEachGesture
                travel += change.positionChange()
                tracker.addPointerInputChange(change)
                if (maxOf(abs(travel.x), abs(travel.y)) < slop) {
                    awaitPointerEvent(PointerEventPass.Final)
                    if (change.isConsumed) return@awaitEachGesture
                    continue
                }
                val touchScroll = down.type != PointerType.Mouse
                if (scrollState.isScrollInProgress || !defaultPlayerDragAtScrollBoundary(
                        travel, touchScroll && scrollState.canScrollBackward,
                        touchScroll && scrollState.canScrollForward
                    )) return@awaitEachGesture

                change.consume()
                val openingLyrics = travel.y < 0f && player.progress >= 1f
                player.beginDragWithRange(range())
                if (openingLyrics) lyrics.beginOpeningDrag()
                val height = size.height.toFloat()
                fun move(deltaY: Float) {
                    if (openingLyrics) lyrics.dragOpeningBy(deltaY, height) else player.dragBy(deltaY)
                }
                var released = false
                try {
                    move(travel.y - sign(travel.y) * slop)
                    while (true) {
                        val dragEvent = awaitPointerEvent(PointerEventPass.Initial)
                        val pointer = dragEvent.changes.firstOrNull { it.id == down.id } ?: break
                        if (pointer.isConsumed || dragEvent.changes.count { it.pressed } > 1) break
                        tracker.addPointerInputChange(pointer)
                        if (!pointer.pressed) {
                            val maxVelocity = viewConfiguration.maximumFlingVelocity
                            val velocityY = tracker.calculateVelocity(Velocity(maxVelocity, maxVelocity)).y
                            if (openingLyrics) {
                                player.snapTo(PlayerPresentation.Expanded)
                                lyrics.settleOpening(velocityY)
                            } else {
                                player.endDrag(velocityY)
                            }
                            pointer.consume()
                            released = true
                            break
                        }
                        move(pointer.positionChange().y)
                        pointer.consume()
                    }
                } finally {
                    if (!released) {
                        player.cancelDrag()
                        if (openingLyrics) lyrics.returnToExpanded()
                    }
                }
                break
            }
        }
    }
}

/** Pointer displacement and ScrollState use opposite directions. */
internal fun defaultPlayerDragAtScrollBoundary(
    travel: Offset,
    canScrollBackward: Boolean,
    canScrollForward: Boolean
): Boolean {
    if (abs(travel.y) <= abs(travel.x)) return false
    return if (travel.y > 0f) !canScrollBackward else !canScrollForward
}
