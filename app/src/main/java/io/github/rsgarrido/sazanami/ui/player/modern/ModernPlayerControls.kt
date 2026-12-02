package io.github.rsgarrido.sazanami.ui.player.modern

import io.github.rsgarrido.sazanami.ui.state.playbackPlayPauseShowsPause

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.player.RepeatMode
import kotlin.math.roundToInt

@Composable
internal fun ModernPlayerControls(
    isPlaying: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onRepeatClick: () -> Unit,
    style: ModernPlayerStyle,
    appearance: ModernControlAppearance = ModernControlAppearance(),
    artworkPalette: ModernArtworkPalette? = null,
    modifier: Modifier = Modifier,
    primaryControlModifier: Modifier = Modifier,
    expandedControlsAlpha: Float = 1f,
    controlsEnabled: Boolean = true,
    showPrimaryControl: Boolean = true
) {
    // Only the live adapter reads optimistic playback intent. The visuals receive an explicit value.
    ModernPlayerControlsContent(
        isPlaying = playbackPlayPauseShowsPause(isPlaying),
        isShuffleEnabled = isShuffleEnabled,
        repeatMode = repeatMode,
        onPlayPauseClick = onPlayPauseClick,
        onPreviousClick = onPreviousClick,
        onNextClick = onNextClick,
        onShuffleClick = onShuffleClick,
        onRepeatClick = onRepeatClick,
        style = style,
        appearance = appearance,
        artworkPalette = artworkPalette,
        modifier = modifier,
        primaryControlModifier = primaryControlModifier,
        expandedControlsAlpha = expandedControlsAlpha,
        controlsEnabled = controlsEnabled,
        showPrimaryControl = showPrimaryControl
    )
}

/** Shared control visuals; callbacks and displayed play/pause state are explicit caller inputs. */
@Composable
internal fun ModernPlayerControlsContent(
    isPlaying: Boolean,
    isShuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onRepeatClick: () -> Unit,
    style: ModernPlayerStyle,
    appearance: ModernControlAppearance = ModernControlAppearance(),
    artworkPalette: ModernArtworkPalette? = null,
    modifier: Modifier = Modifier,
    primaryControlModifier: Modifier = Modifier,
    expandedControlsAlpha: Float = 1f,
    controlsEnabled: Boolean = true,
    showPrimaryControl: Boolean = true
) {
    val accentColor by animateColorAsState(
        targetValue = resolveModernControlAccentColor(
            appearance = appearance,
            artworkPalette = artworkPalette,
            style = style
        ),
        animationSpec = tween(ModernPlayerDefaults.BackgroundTransitionDurationMillis),
        label = "modernControlAccent"
    )
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val layout = resolveModernControlRowLayout(appearance, maxWidth.value)
        val rowSurface = if (appearance.style == ModernControlStyle.CAPSULE) Modifier.drawBehind {
            val alpha = expandedControlsAlpha.coerceIn(0f, 1f)
            if (alpha == 0f) return@drawBehind
            val radius = size.height / 2f
            val stroke = 1.dp.toPx()
            drawRoundRect(style.inactiveControlColor.copy(alpha = .13f * alpha), cornerRadius = CornerRadius(radius))
            if (size.width > stroke && size.height > stroke) {
                drawRoundRect(
                    color = style.inactiveControlColor.copy(alpha = .25f * alpha),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(radius - stroke / 2f),
                    style = Stroke(stroke)
                )
            }
        } else Modifier
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (appearance.distribution == ModernControlDistribution.SPREAD) {
                SpreadControlArrangement
            } else Arrangement.SpaceBetween,
            modifier = Modifier.width(layout.rowWidthDp.dp).then(rowSurface)
        ) {
            ModernPlayerModeIconButton(
                onClick = { if (controlsEnabled) onShuffleClick() },
                modifier = Modifier.graphicsLayer { alpha = expandedControlsAlpha },
                style = style,
                appearance = appearance,
                accentColor = accentColor,
                controlSizeDp = layout.secondarySizeDp
            ) {
                Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = stringResource(if (isShuffleEnabled) R.string.player_shuffle_on else R.string.player_shuffle_off),
                    tint = if (isShuffleEnabled) {
                        accentColor
                    } else {
                        style.inactiveControlColor
                    }
                )
            }

            ModernPlayerNavigationIconButton(
                onClick = { if (controlsEnabled) onPreviousClick() },
                modifier = Modifier.graphicsLayer { alpha = expandedControlsAlpha },
                appearance = appearance,
                accentColor = accentColor,
                style = style,
                controlSizeDp = layout.secondarySizeDp
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipPrevious,
                    contentDescription = stringResource(R.string.player_previous_song),
                    tint = style.contentColor,
                    modifier = Modifier.size(
                        layout.navigationIconSizeDp.dp
                    )
                )
            }

            if (!showPrimaryControl) {
                // Keep measurement geometry for the floating owner without its duplicate hit target.
                Box(primaryControlModifier.size(layout.primarySizeDp.dp))
            } else ModernPlayerPlayPauseButton(
                isPlaying = isPlaying,
                onClick = { if (controlsEnabled) onPlayPauseClick() },
                style = style,
                appearance = appearance,
                accentColor = accentColor,
                layout = layout,
                modifier = primaryControlModifier
            )

            ModernPlayerNavigationIconButton(
                onClick = { if (controlsEnabled) onNextClick() },
                modifier = Modifier.graphicsLayer { alpha = expandedControlsAlpha },
                appearance = appearance,
                accentColor = accentColor,
                style = style,
                controlSizeDp = layout.secondarySizeDp
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = stringResource(R.string.player_next_song),
                    tint = style.contentColor,
                    modifier = Modifier.size(
                        layout.navigationIconSizeDp.dp
                    )
                )
            }

            ModernPlayerModeIconButton(
                onClick = { if (controlsEnabled) onRepeatClick() },
                modifier = Modifier.graphicsLayer { alpha = expandedControlsAlpha },
                style = style,
                appearance = appearance,
                accentColor = accentColor,
                controlSizeDp = layout.secondarySizeDp
            ) {
                Icon(
                    imageVector = if (repeatMode == RepeatMode.ONE) {
                        Icons.Filled.RepeatOne
                    } else {
                        Icons.Filled.Repeat
                    },
                    contentDescription = when (repeatMode) {
                        RepeatMode.OFF -> stringResource(R.string.player_repeat_off)
                        RepeatMode.ALL -> stringResource(R.string.player_repeat_all)
                        RepeatMode.ONE -> stringResource(R.string.player_repeat_one)
                    },
                    tint = if (repeatMode == RepeatMode.OFF) {
                        style.inactiveControlColor
                    } else {
                        accentColor
                    }
                )
            }
        }
    }
}

@Composable
private fun ModernPlayerPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    style: ModernPlayerStyle,
    appearance: ModernControlAppearance,
    accentColor: Color,
    layout: ModernControlRowLayout,
    modifier: Modifier = Modifier,
) {
    val containerModifier = when (appearance.style) {
        ModernControlStyle.MINIMAL -> Modifier.clip(style.primaryControlShape)
        ModernControlStyle.GLASS -> Modifier
            .shadow(
                elevation = 14.dp,
                shape = style.primaryControlShape,
                ambientColor = Color.Black.copy(alpha = 0.24f),
                spotColor = Color.Black.copy(alpha = 0.32f)
            )
            .clip(style.primaryControlShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        style.primaryControlSurfaceTopColor,
                        style.primaryControlSurfaceBottomColor
                    )
                )
            )
            .border(
                width = 1.dp,
                color = style.primaryControlSurfaceBorderColor,
                shape = style.primaryControlShape
            )
        ModernControlStyle.TONAL -> Modifier
            .shadow(8.dp, style.primaryControlShape)
            .clip(style.primaryControlShape)
            .background(accentColor.copy(alpha = 0.88f))
            .border(1.dp, accentColor, style.primaryControlShape)
        ModernControlStyle.OUTLINE -> Modifier
            .clip(style.primaryControlShape)
            .border(1.5.dp, accentColor.copy(alpha = 0.9f), style.primaryControlShape)
        ModernControlStyle.KEYCAPS, ModernControlStyle.CAPSULE ->
            modernAdditionalPrimaryControlSurface(appearance.style, style, accentColor, 1f)
    }
    val iconColor = appearance.style.primaryIconColor(style, accentColor)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(layout.primarySizeDp.dp)
            .then(containerModifier)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = if (isPlaying) {
                    Icons.Filled.Pause
                } else {
                    Icons.Filled.PlayArrow
                },
                contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                tint = iconColor,
                modifier = Modifier.size(
                    layout.primaryIconSizeDp.dp
                )
            )
        }
    }
}

@Composable
private fun ModernPlayerModeIconButton(
    onClick: () -> Unit,
    style: ModernPlayerStyle,
    appearance: ModernControlAppearance,
    accentColor: Color,
    controlSizeDp: Float,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(controlSizeDp.dp)
            .then(modernSecondaryControlContainer(appearance, accentColor, style)),
        contentAlignment = Alignment.Center
    ) {
        IconButton(onClick = onClick) {
            icon()
        }
    }
}

@Composable
private fun ModernPlayerNavigationIconButton(
    onClick: () -> Unit,
    appearance: ModernControlAppearance,
    accentColor: Color,
    style: ModernPlayerStyle,
    controlSizeDp: Float,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(controlSizeDp.dp)
            .then(modernSecondaryControlContainer(appearance, accentColor, style)),
        contentAlignment = Alignment.Center
    ) {
        IconButton(onClick = onClick) { icon() }
    }
}

private fun modernSecondaryControlContainer(
    appearance: ModernControlAppearance,
    accentColor: Color,
    style: ModernPlayerStyle
): Modifier = when (appearance.style) {
    ModernControlStyle.MINIMAL -> Modifier.clip(style.modeControlShape)
    ModernControlStyle.GLASS -> Modifier
        .clip(style.modeControlShape)
        .background(style.primaryControlSurfaceBottomColor.copy(alpha = 0.34f))
    ModernControlStyle.TONAL -> Modifier
        .clip(style.modeControlShape)
        .background(accentColor.copy(alpha = 0.18f))
    ModernControlStyle.OUTLINE -> Modifier
        .clip(style.modeControlShape)
        .border(1.dp, accentColor.copy(alpha = 0.58f), style.modeControlShape)
    ModernControlStyle.KEYCAPS -> Modifier
        .clip(modernKeycapShape)
        .background(style.contentColor.copy(alpha = .12f))
    ModernControlStyle.CAPSULE -> Modifier.clip(style.modeControlShape)
}

private val modernKeycapShape = RoundedCornerShape(percent = 26)

internal fun modernAdditionalPrimaryControlSurface(
    controlStyle: ModernControlStyle,
    style: ModernPlayerStyle,
    accent: Color,
    opacity: Float,
    shape: Shape = if (controlStyle == ModernControlStyle.KEYCAPS) modernKeycapShape else style.primaryControlShape
): Modifier {
    if (opacity <= 0f) return Modifier
    val fill = if (controlStyle == ModernControlStyle.KEYCAPS) .22f else 1f
    return Modifier.clip(shape).background(accent.copy(alpha = fill * opacity))
}

internal fun modernPrimaryControlMorphShape(style: ModernControlStyle, progress: Float): Shape =
    RoundedCornerShape(percent = if (style == ModernControlStyle.KEYCAPS) (50f - 24f * progress).toInt() else 50)

internal fun ModernControlStyle.primaryIconColor(style: ModernPlayerStyle, accent: Color): Color = when (this) {
    ModernControlStyle.TONAL, ModernControlStyle.CAPSULE -> style.contrastingControlIcon(accent)
    ModernControlStyle.KEYCAPS -> style.contentColor
    else -> accent
}

internal fun ModernControlAppearance.primaryIconSizeDp(primarySizeDp: Float): Float =
    if (emphasis == ModernPlayPauseEmphasis.UNIFORM) {
        size.navigationIconSizeDp * primarySizeDp / size.modeContainerSizeDp
    } else primarySizeDp * .61f

internal fun resolveModernControlAccentColor(
    appearance: ModernControlAppearance,
    artworkPalette: ModernArtworkPalette?,
    style: ModernPlayerStyle
): Color = style.readableGradientAccent(when (appearance.accent) {
    ModernControlAccent.WHITE -> style.contentColor
    ModernControlAccent.APP_ACCENT -> style.accentColor
    ModernControlAccent.ALBUM_DERIVED -> resolveModernAlbumAccent(
        palette = artworkPalette,
        fallbackAccent = style.accentColor
    )
})

/** Spread separates the central transport pair even when Standard already fills the pane. */
internal object SpreadControlArrangement : Arrangement.Horizontal {
    // Cumulative shares for the four gaps (3:5:5:3), in logical order.
    private val gapShares = floatArrayOf(0f, 3f / 16f, .5f, 13f / 16f, 1f)

    override fun Density.arrange(totalSize: Int, sizes: IntArray, layoutDirection: LayoutDirection, outPositions: IntArray) {
        val extra = (totalSize - sizes.sum()).coerceAtLeast(0)
        var occupied = 0
        for (index in sizes.indices) {
            val start = occupied + (extra * gapShares[index]).roundToInt()
            outPositions[index] = if (layoutDirection == LayoutDirection.Rtl) totalSize - start - sizes[index] else start
            occupied += sizes[index]
        }
    }
}

internal data class ModernControlRowLayout(
    val scale: Float,
    val primarySizeDp: Float,
    val secondarySizeDp: Float,
    val requiredWidthDp: Float,
    val rowWidthDp: Float,
    val primaryIconSizeDp: Float,
    val navigationIconSizeDp: Float
)

internal val ModernControlAppearance.preferredPrimarySizeDp: Float
    get() = when (emphasis) {
        ModernPlayPauseEmphasis.UNIFORM -> size.modeContainerSizeDp.toFloat()
        ModernPlayPauseEmphasis.STANDARD -> size.primarySizeDp.toFloat()
        ModernPlayPauseEmphasis.PROMINENT -> size.primarySizeDp * 1.20f
    }

internal val ModernControlAppearance.preferredControlWidthDp: Float
    get() = preferredPrimarySizeDp + 4f * size.modeContainerSizeDp

/** The player already caps tablet controls at the five Standard targets plus 96 dp. */
internal fun ModernControlAppearance.horizontalRegionCapDp(): Float =
    preferredControlWidthDp + if (distribution == ModernControlDistribution.SPREAD) 144f else 96f

internal fun resolveModernControlRowLayout(
    size: ModernControlSize,
    availableWidthDp: Float
): ModernControlRowLayout = resolveModernControlRowLayout(ModernControlAppearance(size = size), availableWidthDp)

internal fun resolveModernControlRowLayout(
    appearance: ModernControlAppearance,
    availableWidthDp: Float
): ModernControlRowLayout {
    val preferredPrimary = appearance.preferredPrimarySizeDp
    val preferredSecondary = appearance.size.modeContainerSizeDp.toFloat()
    val baseWidth = appearance.preferredControlWidthDp
    val safeWidth = availableWidthDp.coerceAtLeast(0f)
    // Five 48 dp targets take priority over the selected paint size and gap.
    val minimum = minOf(48f, safeWidth / 5f)
    val excess = baseWidth - 5f * minimum
    val scale = if (excess == 0f) 1f else ((safeWidth - 5f * minimum) / excess).coerceIn(0f, 1f)
    val primary = minimum + (preferredPrimary - minimum) * scale
    val secondary = minimum + (preferredSecondary - minimum) * scale
    val rowWidth = when (appearance.distribution) {
        ModernControlDistribution.COMPACT -> minOf(safeWidth, baseWidth + 8f)
        ModernControlDistribution.STANDARD -> safeWidth
        ModernControlDistribution.SPREAD -> minOf(safeWidth, baseWidth + 144f)
    }
    val navigationIcon = appearance.size.navigationIconSizeDp * (secondary / preferredSecondary)
    return ModernControlRowLayout(
        scale = scale,
        primarySizeDp = primary,
        secondarySizeDp = secondary,
        requiredWidthDp = primary + secondary * 4f,
        rowWidthDp = rowWidth,
        primaryIconSizeDp = appearance.primaryIconSizeDp(primary),
        navigationIconSizeDp = navigationIcon
    )
}
