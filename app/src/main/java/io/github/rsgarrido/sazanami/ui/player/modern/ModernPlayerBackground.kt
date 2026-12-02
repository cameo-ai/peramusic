package io.github.rsgarrido.sazanami.ui.player.modern

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.data.Song

@Composable
internal fun BoxScope.ModernPlayerBackground(
    currentSong: Song,
    style: ModernPlayerStyle,
    playerAppearance: ModernPlayerAppearance,
    artworkPalette: ModernArtworkPalette,
    statusBarInset: Dp = 0.dp
) {
    val appearance = playerAppearance.background
    val policy = modernBackgroundPolicy(
        sdkInt = Build.VERSION.SDK_INT,
        backgroundStyle = appearance.style,
        blurStrength = appearance.blurStrength
    )

    when (appearance.style) {
        ModernBackgroundStyle.BLURRED_ARTWORK,
        ModernBackgroundStyle.DETAILED_ARTWORK -> {
            ModernPlayerAlbumImage(
                currentSong = currentSong,
                contentDescription = null,
                modifier = Modifier
                    .matchParentSize()
                    .then(
                        if (policy.usePlatformBlur && policy.blurRadiusDp > 0) {
                            Modifier.blur(policy.blurRadiusDp.dp)
                        } else {
                            Modifier
                        }
                    ),
                contentScale = ContentScale.Crop,
                transitionDurationMillis = ModernPlayerDefaults.BackgroundTransitionDurationMillis
            )
        }

        ModernBackgroundStyle.ALBUM_GRADIENT -> {
            ModernAnimatedAlbumGradientBackground(
                artworkPalette = artworkPalette,
                fallbackAccent = style.accentColor,
                modifier = Modifier.matchParentSize()
            )
        }

        ModernBackgroundStyle.CUSTOM_GRADIENT -> {
            val gradient = remember(appearance.gradient) { resolveModernCustomGradient(appearance.gradient) }
            Box(modifier = Modifier.matchParentSize().drawWithCache {
                val (start, end) = appearance.gradient.direction.offsets(size.width, size.height)
                val brush = Brush.linearGradient(listOf(gradient.start, gradient.end), start = start, end = end)
                onDrawBehind { drawRect(brush) }
            })
        }

        ModernBackgroundStyle.SOLID_COLOR -> Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color(sanitizeModernSolidColorArgb(appearance.solidColorArgb).toInt()))
        )

        ModernBackgroundStyle.PURE_BLACK -> Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black)
        )
    }

    if (appearance.style.supportsDimming) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = appearance.dimmingStrength.overlayAlpha))
        )
    }

    if (appearance.style == ModernBackgroundStyle.SOLID_COLOR) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Color.Black.copy(
                        alpha = modernSolidColorReadabilityScrimAlpha(
                            appearance.solidColorArgb
                        )
                    )
                )
        )
    }

    if (policy.legacyScrimAlpha > 0f) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = policy.legacyScrimAlpha))
        )
    }

    if (appearance.style == ModernBackgroundStyle.BLURRED_ARTWORK ||
        appearance.style == ModernBackgroundStyle.DETAILED_ARTWORK
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            style.gradientTopColor,
                            Color.Transparent,
                            style.gradientBottomColor
                        )
                    )
                )
        )
    }

    if (shouldDrawDefaultPlayerStatusBarScrim(playerAppearance, statusBarInset)) {
        Box(Modifier.matchParentSize().drawWithCache {
            val bandEnd = statusBarInset.toPx().coerceAtMost(size.height)
            val artworkShade = if (appearance.style == ModernBackgroundStyle.ALBUM_GRADIENT || size.height == 0f) {
                0f
            } else {
                // The artwork's black gradient fades to transparent at the center of the player.
                style.gradientTopColor.alpha * (1f - 2f * bandEnd / size.height).coerceIn(0f, 1f)
            }
            val extraAlpha = defaultPlayerStatusBarScrimAlpha(appearance, artworkShade)
            if (extraAlpha == 0f || bandEnd == 0f) {
                onDrawBehind {}
            } else {
                val shade = Color.Black.copy(alpha = extraAlpha)
                val fadeEnd = bandEnd + 8.dp.toPx()
                val brush = Brush.verticalGradient(
                    0f to shade, bandEnd / fadeEnd to shade, 1f to Color.Transparent,
                    endY = fadeEnd
                )
                onDrawBehind { drawRect(brush, size = Size(size.width, fadeEnd.coerceAtMost(size.height))) }
            }
        })
    }
}

internal fun shouldDrawDefaultPlayerStatusBarScrim(appearance: ModernPlayerAppearance, statusBarInset: Dp): Boolean =
    appearance.showStatusBar && statusBarInset > 0.dp && appearance.background.style.supportsDimming

/** Stationary protection also works when scroll moves the image away from the indicator band. */
@Composable
internal fun DefaultPlayerImmersiveStatusScrim(
    appearance: ModernPlayerAppearance,
    inset: Dp,
    strength: Float = 1f,
    modifier: Modifier = Modifier
) {
    val alpha = defaultPlayerImmersiveStatusScrimAlpha(appearance.showStatusBar, inset, strength)
    if (alpha == 0f) return
    Box(modifier.fillMaxWidth().height(inset + 20.dp).drawWithCache {
        val shade = Color.Black.copy(alpha = alpha)
        val brush = Brush.verticalGradient(
            0f to shade, (inset.toPx() / size.height).coerceIn(0f, 1f) to shade, 1f to Color.Transparent,
            endY = size.height
        )
        onDrawBehind { drawRect(brush) }
    })
}

internal fun defaultPlayerImmersiveStatusScrimAlpha(showStatusBar: Boolean, inset: Dp, strength: Float): Float =
    if (showStatusBar && inset > 0.dp) .62f * strength.coerceIn(0f, 1f) else 0f

/** Use the effective solid or custom-gradient colors. Artwork backgrounds protect light icons. */
internal fun defaultPlayerUsesDarkStatusBarIcons(background: ModernBackgroundAppearance): Boolean {
    // The whole effective gradient is protected, including the complete top band in every direction.
    if (background.style == ModernBackgroundStyle.CUSTOM_GRADIENT) {
        return resolveModernCustomGradient(background.gradient).foreground == Color.Black
    }
    if (background.style != ModernBackgroundStyle.SOLID_COLOR) return false
    val base = Color(sanitizeModernSolidColorArgb(background.solidColorArgb).toInt())
    val effective = Color.Black.copy(alpha = modernSolidColorReadabilityScrimAlpha(background.solidColorArgb))
        .compositeOver(base)
    // WCAG luminance where black and white have equal contrast.
    return effective.luminance() > 0.179f
}

/** Protect white icons over complex backgrounds, even if the entire upper band is white. */
internal fun defaultPlayerStatusBarScrimAlpha(
    background: ModernBackgroundAppearance,
    artworkGradientMinimumAlpha: Float
): Float {
    if (!background.style.supportsDimming) return 0f
    val remainingLight = (1f - background.dimmingStrength.overlayAlpha) * (1f - artworkGradientMinimumAlpha)
    // At most 45% of white in sRGB yields better than 4.5:1 contrast with white icons.
    return if (remainingLight <= 0.45f) 0f else 1f - 0.45f / remainingLight
}

@Composable
private fun ModernAnimatedAlbumGradientBackground(
    artworkPalette: ModernArtworkPalette,
    fallbackAccent: Color,
    modifier: Modifier = Modifier
) {
    val target = remember(artworkPalette, fallbackAccent) {
        resolveModernAlbumGradient(artworkPalette, fallbackAccent)
    }
    val animationSpec = remember {
        tween<Color>(ModernPlayerDefaults.BackgroundTransitionDurationMillis)
    }
    val top = animateColorAsState(
        targetValue = target.top,
        animationSpec = animationSpec,
        label = "modernAlbumGradientTop"
    )
    val center = animateColorAsState(
        targetValue = target.center,
        animationSpec = animationSpec,
        label = "modernAlbumGradientCenter"
    )
    val bottom = animateColorAsState(
        targetValue = target.bottom,
        animationSpec = animationSpec,
        label = "modernAlbumGradientBottom"
    )
    Box(
        modifier = modifier.drawWithCache {
            val brush = Brush.verticalGradient(
                listOf(top.value, center.value, bottom.value)
            )
            onDrawBehind { drawRect(brush) }
        }
    )
}

internal data class ModernBackgroundPolicy(
    val usePlatformBlur: Boolean,
    val legacyScrimAlpha: Float,
    val blurRadiusDp: Int
)

internal fun modernBackgroundPolicy(
    sdkInt: Int,
    backgroundStyle: ModernBackgroundStyle = ModernBackgroundStyle.BLURRED_ARTWORK,
    blurStrength: ModernBlurStrength = ModernBlurStrength.MEDIUM
): ModernBackgroundPolicy {
    val requestsBlur = backgroundStyle.supportsBlur
    val blurRadius = when (backgroundStyle) {
        ModernBackgroundStyle.BLURRED_ARTWORK -> blurStrength.blurredArtworkRadiusDp
        ModernBackgroundStyle.DETAILED_ARTWORK -> blurStrength.detailedArtworkRadiusDp
        else -> 0
    }
    return ModernBackgroundPolicy(
        usePlatformBlur = requestsBlur && sdkInt >= Build.VERSION_CODES.S,
        legacyScrimAlpha = if (requestsBlur && sdkInt < Build.VERSION_CODES.S) 0.30f else 0f,
        blurRadiusDp = blurRadius
    )
}
