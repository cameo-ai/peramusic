package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale

/**
 * Coil gives this painter the artwork's layout bounds. Fit the decoded image inside those bounds
 * and mask only its visible pixels. A short, fitted image fades before its own lower edge.
 */
internal class ImmersiveArtworkPainter(
    private val source: Painter,
    private val fit: () -> ModernArtworkFit,
    private val fade: () -> ModernImmersiveArtworkFade,
    private val strength: () -> Float
) : Painter() {
    private val layerPaint = Paint()
    override val intrinsicSize: Size get() = Size.Unspecified

    override fun DrawScope.onDraw() {
        if (size.width <= 0f || size.height <= 0f) return
        val alpha = strength().coerceIn(0f, 1f)
        val bounds = immersiveArtworkImageBounds(source.intrinsicSize, size, fit(), alpha)
        clipRect {
            val bottom = minOf(size.height, bounds.bottom)
            val top = maxOf(0f, bounds.top)
            val canvas = drawContext.canvas
            val applyMask = alpha > 0f && bottom > top
            if (applyMask) canvas.saveLayer(Rect(Offset.Zero, size), layerPaint)
            try {
                translate(bounds.left, bounds.top) {
                    with(source) { draw(bounds.size) }
                }
                if (applyMask) drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.White, Color.White.copy(alpha = 1f - alpha)),
                        startY = bottom - (bottom - top) * fade().fraction,
                        endY = bottom
                    ),
                    blendMode = BlendMode.DstIn
                )
            } finally {
                if (applyMask) canvas.restore()
            }
        }
    }
}

internal fun immersiveArtworkImageBounds(
    intrinsic: Size,
    viewport: Size,
    fit: ModernArtworkFit,
    progress: Float = 1f
): Rect {
    if (!intrinsic.isSpecified || intrinsic.width <= 0f || intrinsic.height <= 0f ||
        !intrinsic.width.isFinite() || !intrinsic.height.isFinite()) return Rect(Offset.Zero, viewport)
    val crop = ContentScale.Crop.computeScaleFactor(intrinsic, viewport).scaleX
    // The mini-player crops even when the expanded configuration uses Show full.
    val scale = if (fit == ModernArtworkFit.SHOW_FULL) {
        val contain = ContentScale.Fit.computeScaleFactor(intrinsic, viewport).scaleX
        crop + (contain - crop) * progress.coerceIn(0f, 1f)
    } else crop
    val scaled = Size(intrinsic.width * scale, intrinsic.height * scale)
    return Rect(Offset((viewport.width - scaled.width) / 2f, (viewport.height - scaled.height) / 2f), scaled)
}
