package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal const val IMMERSIVE_ARTWORK_OVERLAP_FADE_FRACTION = .55f

internal data class ImmersiveArtworkComposition(
    val artworkHeight: Dp,
    val trackDetailsInset: Dp,
    val scrolls: Boolean
)

/** Fit artwork around the same bounded section budget used by Vertical. Song text is budgeted
 * at its supported line limits, so horizontal swipes and timing ticks do not resize the artwork. */
internal fun resolveImmersiveArtworkComposition(
    width: Dp,
    viewportHeight: Dp,
    topInset: Dp,
    detailsBudget: Dp,
    metadataBudget: Dp,
    belowArtworkGap: Dp,
    appearance: ModernArtworkAppearance,
    overlapEligible: Boolean,
    fittedArtworkAspect: Float?
): ImmersiveArtworkComposition {
    val viewport = viewportHeight.coerceAtLeast(0.dp)
    val preferred = (minOf(1_000.dp, (viewport - topInset).coerceAtLeast(0.dp)) *
        appearance.immersiveCoverage.viewportFraction).coerceAtLeast(topInset).coerceAtMost(viewport)
    val minimum = minOf(preferred, maxOf(112.dp, topInset + 48.dp))
    val available = (viewport - ModernPlayerDefaults.ContentVerticalPadding).coerceAtLeast(0.dp)

    fun option(height: Dp): ImmersiveArtworkComposition {
        val inset = if (overlapEligible) immersiveTrackDetailsInset(
            width, height, topInset, metadataBudget, appearance, fittedArtworkAspect
        ) else 0.dp
        val reclaimed = if (inset > 0.dp) minOf(inset, metadataBudget) + belowArtworkGap else 0.dp
        return ImmersiveArtworkComposition(height, inset, height + detailsBudget - reclaimed > available)
    }

    val target = option(preferred)
    if (!target.scrolls) return target
    var fitting = option(minimum)
    if (fitting.scrolls) return fitting
    // Combined height increases with artwork height. Once letterboxing is too large for
    // overlap, reverting to Below artwork only increases the required height.
    var high = preferred
    repeat(12) {
        val mid = option((fitting.artworkHeight + high) / 2)
        if (mid.scrolls) high = mid.artworkHeight else fitting = mid
    }
    return fitting
}

internal fun immersiveTrackDetailsInset(
    width: Dp,
    artworkHeight: Dp,
    topInset: Dp,
    metadataHeight: Dp,
    appearance: ModernArtworkAppearance,
    fittedArtworkAspect: Float?
): Dp {
    if (width <= 0.dp || artworkHeight <= topInset || metadataHeight <= 0.dp) return 0.dp
    val paintedHeight = if (appearance.fit == ModernArtworkFit.CROP) artworkHeight else {
        val aspect = fittedArtworkAspect?.takeIf { it.isFinite() && it > 0f } ?: return 0.dp
        minOf(artworkHeight, width / aspect)
    }
    val letterbox = (artworkHeight - paintedHeight) / 2
    val fadeFraction = appearance.immersiveFade.fraction * IMMERSIVE_ARTWORK_OVERLAP_FADE_FRACTION
    val depth = minOf(56.dp, metadataHeight * .65f, paintedHeight * fadeFraction,
        // The same position must stay inside the fade of neighbors that fill the rectangle.
        artworkHeight * fadeFraction - letterbox, artworkHeight - topInset - letterbox)
    // If the visible image ends far above its allocation, leave details in the normal flow.
    return if (depth >= 12.dp && letterbox <= depth) letterbox + depth else 0.dp
}
