package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.ui.formatDuration
import kotlin.math.roundToInt

internal fun ModernSeekbarValues.durationLabel(mode: ModernDurationDisplay): String {
    if (mode == ModernDurationDisplay.TOTAL) return formatDuration(displayDuration)
    val remaining = (displayDuration - displayPosition).coerceAtLeast(0)
    return if (remaining >= 1_000) "−" + formatDuration(remaining) else formatDuration(0)
}

// Five ems per time value reserves room for four minute digits, seconds and the minus.
internal fun timingLabelsStack(
    width: Dp, fontScale: Float, size: ModernTimingSize, showElapsed: Boolean, showDuration: Boolean
): Boolean = showElapsed && showDuration && width < (120f * fontScale * size.scale + 8f).dp

internal fun timingLabelsHeight(
    width: Dp, fontScale: Float, size: ModernTimingSize, showElapsed: Boolean, showDuration: Boolean
): Dp {
    if (!showElapsed && !showDuration) return 0.dp
    val lines = if (timingLabelsStack(width, fontScale, size, showElapsed, showDuration)) 2 else 1
    return (20f * fontScale * size.scale * lines).dp
}

@Composable
internal fun ModernTimingLabels(
    values: ModernSeekbarValues,
    appearance: ModernSeekbarAppearance,
    color: Color,
    showElapsed: Boolean,
    showDuration: Boolean
) {
    if (!showElapsed && !showDuration) return
    val base = MaterialTheme.typography.bodySmall
    val scale = appearance.timingSize.scale
    val textStyle = if (scale == 1f) base else base.copy(
        fontSize = if (base.fontSize.isSp) base.fontSize * scale else base.fontSize,
        lineHeight = if (base.lineHeight.isSp) base.lineHeight * scale else base.lineHeight
    )
    val elapsed: @Composable () -> Unit = {
        Text(formatDuration(values.displayPosition), style = textStyle, color = color, maxLines = 1)
    }
    val duration: @Composable () -> Unit = {
        val label = values.durationLabel(appearance.durationDisplay)
        val modifier = if (appearance.durationDisplay == ModernDurationDisplay.REMAINING) {
            val description = stringResource(R.string.modern_remaining_time_description, label)
            Modifier.semantics { contentDescription = description }
        } else Modifier
        Text(label, modifier = modifier, style = textStyle, color = color, maxLines = 1)
    }
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (timingLabelsStack(maxWidth, fontScale, appearance.timingSize, showElapsed, showDuration)) {
            Column(Modifier.fillMaxWidth()) {
                elapsed()
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { duration() }
            }
        } else Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = when {
                showElapsed && showDuration -> Arrangement.SpaceBetween
                showElapsed -> Arrangement.Start
                else -> Arrangement.End
            }
        ) {
            if (showElapsed) elapsed()
            if (showDuration) duration()
        }
    }
}

internal fun progressMarkCount(width: Float, pitch: Float, limit: Int): Int =
    (width / pitch).roundToInt().coerceIn(1, limit)

/** Progress always uses the same fraction and axis as the Material slider's transparent thumb. */
internal fun modernProgressClip(width: Float, fraction: Float, rtl: Boolean): Pair<Float, Float> {
    val playedWidth = width * fraction.coerceIn(0f, 1f)
    return if (rtl) width - playedWidth to width else 0f to playedWidth
}

@Composable
internal fun ModernAdditionalProgressTrack(
    style: ModernSeekbarStyle,
    progress: Float,
    activeColor: Color,
    inactiveColor: Color,
    waveformSize: ModernWaveformSize,
    samples: List<Float> = emptyList()
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fraction by rememberUpdatedState(progress)
    val active by rememberAnimatedModernSeekbarColor(activeColor, "modernAdditionalProgressColor")
    val height = when (style) {
        ModernSeekbarStyle.WAVEFORM_HORIZON -> waveformSize.trackHeightDp.dp
        ModernSeekbarStyle.STEPPED_RAIL -> 12.dp
        else -> 6.dp
    }
    Box(Modifier.fillMaxWidth().height(height).drawWithCache {
        val path = when (style) {
            ModernSeekbarStyle.WAVEFORM_HORIZON -> waveformHorizonPath(samples, size.width, size.height)
            ModernSeekbarStyle.STEPPED_RAIL -> Path().apply {
                val base = size.height - 2.dp.toPx()
                addRect(Rect(0f, base, size.width, size.height))
                val count = progressMarkCount(size.width, 18.dp.toPx(), 56)
                val step = size.width / count
                val markWidth = step * .64f
                repeat(count) { index ->
                    val left = index * step
                    val top = if (index % 2 == 0) 0f else size.height * .46f
                    addRoundRect(RoundRect(Rect(left, top, left + markWidth, base), CornerRadius(1.dp.toPx())))
                }
            }
            else -> Path().apply {
                val count = progressMarkCount(size.width, 10.dp.toPx(), 64)
                val step = size.width / count
                val radius = minOf(2.dp.toPx(), step / 2f)
                repeat(count) { index ->
                    val x = step * (index + .5f)
                    val y = size.height / 2f
                    addOval(Rect(x - radius, y - radius, x + radius, y + radius))
                }
            }
        }
        onDrawBehind {
            val (left, right) = modernProgressClip(size.width, fraction, rtl)
            // Mirror the waveform and the stepped rail together with the slider axis.
            scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f) { drawPath(path, inactiveColor) }
            if (right > left) clipRect(left = left, right = right) {
                scale(scaleX = if (rtl) -1f else 1f, scaleY = 1f) { drawPath(path, active) }
            }
        }
    })
}

private fun waveformHorizonPath(samples: List<Float>, width: Float, height: Float): Path = Path().apply {
    if (samples.isEmpty()) return@apply
    val step = width / samples.lastIndex.coerceAtLeast(1)
    fun y(sample: Float) = height * (.95f - sample.coerceIn(0f, 1f) * .87f)
    moveTo(0f, y(samples.first()))
    for (i in 1..samples.lastIndex) {
        quadraticBezierTo(step * (i - 1), y(samples[i - 1]), step * (i - .5f),
            (y(samples[i - 1]) + y(samples[i])) / 2f)
    }
    lineTo(width, y(samples.last()))
    lineTo(width, height)
    lineTo(0f, height)
    close()
}
