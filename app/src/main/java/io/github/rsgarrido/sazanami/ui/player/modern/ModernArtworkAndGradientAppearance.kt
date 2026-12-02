package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.annotation.StringRes
import io.github.rsgarrido.sazanami.R

internal const val DEFAULT_MODERN_ARTWORK_BORDER_COLOR_ARGB = 0xFFE0E0E0L
internal const val DEFAULT_MODERN_GRADIENT_START_ARGB = 0xFF38234FL
internal const val DEFAULT_MODERN_GRADIENT_END_ARGB = 0xFF101E2DL

enum class ModernArtworkCornerRounding(val storageValue: String, @get:StringRes val labelRes: Int) {
    SLIGHT("slight", R.string.modern_option_corner_slight),
    STANDARD("standard", R.string.modern_option_metadata_standard),
    GENEROUS("generous", R.string.modern_option_corner_generous);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: STANDARD
    }
}

enum class ModernArtworkBorderThickness(
    val storageValue: String, @get:StringRes val labelRes: Int, internal val widthDp: Int
) {
    OFF("off", R.string.modern_option_border_off, 0),
    THIN("thin", R.string.modern_option_border_thin, 1),
    MEDIUM("medium", R.string.modern_option_border_medium, 2),
    THICK("thick", R.string.modern_option_border_thick, 4);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: OFF
    }
}

enum class ModernArtworkBorderColorMode(val storageValue: String, @get:StringRes val labelRes: Int) {
    ADAPTIVE("adaptive", R.string.modern_option_border_adaptive),
    ACCENT("accent", R.string.modern_option_border_accent),
    CUSTOM("custom", R.string.modern_option_border_custom);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: ADAPTIVE
    }
}

enum class ModernGradientDirection(val storageValue: String, @get:StringRes val labelRes: Int) {
    VERTICAL("vertical", R.string.modern_option_gradient_vertical),
    HORIZONTAL("horizontal", R.string.modern_option_gradient_horizontal),
    DOWN_RIGHT("down_right", R.string.modern_option_gradient_down_right),
    DOWN_LEFT("down_left", R.string.modern_option_gradient_down_left);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: VERTICAL
    }
}

data class ModernCustomGradientAppearance(
    val startColorArgb: Long = DEFAULT_MODERN_GRADIENT_START_ARGB,
    val endColorArgb: Long = DEFAULT_MODERN_GRADIENT_END_ARGB,
    val direction: ModernGradientDirection = ModernGradientDirection.VERTICAL
) {
    internal fun swapColors() = copy(startColorArgb = endColorArgb, endColorArgb = startColorArgb)
}

internal fun normalizeModernOpaqueColor(argb: Long?, fallback: Long): Long =
    argb?.takeIf { it in 0L..0xFFFFFFFFL }?.or(0xFF000000L) ?: fallback

/** Normalize active and inactive colors at both the draft and catalog boundaries. */
internal fun ModernPlayerAppearance.normalizedColors(): ModernPlayerAppearance = copy(
    background = background.copy(
        solidColorArgb = sanitizeModernSolidColorArgb(background.solidColorArgb),
        gradient = background.gradient.copy(
            startColorArgb = normalizeModernOpaqueColor(background.gradient.startColorArgb, DEFAULT_MODERN_GRADIENT_START_ARGB),
            endColorArgb = normalizeModernOpaqueColor(background.gradient.endColorArgb, DEFAULT_MODERN_GRADIENT_END_ARGB)
        )
    ),
    artwork = artwork.copy(
        borderColorArgb = normalizeModernOpaqueColor(artwork.borderColorArgb, DEFAULT_MODERN_ARTWORK_BORDER_COLOR_ARGB)
    )
)
