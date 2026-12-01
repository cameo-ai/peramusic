package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

internal data class ResolvedModernCustomGradient(
    val start: Color,
    val end: Color,
    val foreground: Color,
    val contrastBackground: Color,
    val shadeAlpha: Float
)

internal fun ModernGradientDirection.offsets(width: Float, height: Float): Pair<Offset, Offset> = when (this) {
    ModernGradientDirection.VERTICAL -> Offset.Zero to Offset(0f, height)
    ModernGradientDirection.HORIZONTAL -> Offset.Zero to Offset(width, 0f)
    ModernGradientDirection.DOWN_RIGHT -> Offset.Zero to Offset(width, height)
    ModernGradientDirection.DOWN_LEFT -> Offset(width, 0f) to Offset(0f, height)
}

internal fun resolveModernCustomGradient(gradient: ModernCustomGradientAppearance): ResolvedModernCustomGradient {
    val start = Color(normalizeModernOpaqueColor(gradient.startColorArgb, DEFAULT_MODERN_GRADIENT_START_ARGB).toInt())
    val end = Color(normalizeModernOpaqueColor(gradient.endColorArgb, DEFAULT_MODERN_GRADIENT_END_ARGB).toInt())
    // Bound each sRGB channel before evaluating luminance. This also covers both sides of
    // the top inset in horizontal and diagonal gradients, without assuming linear luminance.
    val darkest = Color(minOf(start.red, end.red), minOf(start.green, end.green), minOf(start.blue, end.blue))
    if (darkest.luminance() >= 0.50f) {
        return ResolvedModernCustomGradient(start, end, Color.Black, darkest, 0f)
    }
    val brightest = Color(maxOf(start.red, end.red), maxOf(start.green, end.green), maxOf(start.blue, end.blue))
    fun shaded(color: Color, alpha: Float) = Color.Black.copy(alpha = alpha).compositeOver(color)
    // Leave dark gradients intact. For mixed gradients find the smallest uniform black treatment
    // that keeps light foregrounds off bright patches, including during scrolling.
    val shade = if (brightest.luminance() <= 0.12f) 0f else {
        var low = 0f
        var high = 1f
        repeat(10) {
            val mid = (low + high) / 2f
            if (shaded(brightest, mid).luminance() <= 0.12f) high = mid else low = mid
        }
        high
    }
    return ResolvedModernCustomGradient(
        shaded(start, shade), shaded(end, shade), Color.White, shaded(brightest, shade), shade
    )
}

internal fun ModernPlayerStyle.withBackground(background: ModernBackgroundAppearance): ModernPlayerStyle {
    if (background.style != ModernBackgroundStyle.CUSTOM_GRADIENT) return this
    val gradient = resolveModernCustomGradient(background.gradient)
    if (gradient.foreground == Color.White) return copy(gradientContrastBackground = gradient.contrastBackground)
    fun Color.dark() = Color.Black.copy(alpha = alpha)
    return copy(
        contentColor = Color.Black,
        secondaryContentColor = secondaryContentColor.dark(),
        tertiaryContentColor = tertiaryContentColor.dark(),
        timeColor = timeColor.dark(),
        inactiveTrackColor = inactiveTrackColor.dark(),
        inactiveControlColor = inactiveControlColor.dark(),
        inactiveControlBackgroundColor = inactiveControlBackgroundColor.dark(),
        secondaryActionBackgroundColor = secondaryActionBackgroundColor.dark(),
        primaryControlSurfaceBorderColor = primaryControlSurfaceBorderColor.dark(),
        gradientContrastBackground = gradient.contrastBackground
    )
}

/** Keep accents when readable and move low-contrast accents toward the resolved foreground. */
internal fun ModernPlayerStyle.readableGradientAccent(accent: Color): Color {
    val background = gradientContrastBackground?.luminance()?.plus(0.05f) ?: return accent
    val lightForeground = contentColor == Color.White
    fun hasContrast(color: Color): Boolean {
        val luminance = color.luminance() + 0.05f
        return (if (lightForeground) luminance / background else background / luminance) >= 3f
    }
    if (hasContrast(accent)) return accent
    var low = 0f
    var high = 1f
    repeat(8) {
        val mid = (low + high) / 2f
        if (hasContrast(lerp(accent, contentColor, mid))) high = mid else low = mid
    }
    return lerp(accent, contentColor, high)
}

internal fun ModernPlayerStyle.contrastingControlIcon(accent: Color): Color =
    if (gradientContrastBackground == null) modernContrastingForeground(accent)
    else if (accent.luminance() >= 0.179f) Color.Black else Color.White
