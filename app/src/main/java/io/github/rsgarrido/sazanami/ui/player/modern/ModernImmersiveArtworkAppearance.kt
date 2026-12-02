package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.annotation.StringRes
import io.github.rsgarrido.sazanami.R

enum class ModernArtworkPresentation(val storageValue: String, @get:StringRes val labelRes: Int) {
    TRADITIONAL("traditional", R.string.modern_option_artwork_traditional),
    IMMERSIVE("immersive", R.string.modern_option_artwork_immersive);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: TRADITIONAL
    }
}

enum class ModernImmersiveArtworkCoverage(
    val storageValue: String,
    @get:StringRes val labelRes: Int,
    internal val viewportFraction: Float
) {
    COMPACT("compact", R.string.modern_option_artwork_coverage_compact, .40f),
    BALANCED("balanced", R.string.modern_option_artwork_coverage_balanced, .48f),
    EXTENDED("extended", R.string.modern_option_artwork_coverage_extended, .56f);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: BALANCED
    }
}

enum class ModernImmersiveArtworkFade(
    val storageValue: String,
    @get:StringRes val labelRes: Int,
    internal val fraction: Float
) {
    SHORT("short", R.string.modern_option_artwork_fade_short, .20f),
    MEDIUM("medium", R.string.modern_option_artwork_fade_medium, .38f),
    LONG("long", R.string.modern_option_artwork_fade_long, .58f);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: MEDIUM
    }
}

internal fun ModernArtworkPresentation.effectiveFor(arrangement: DefaultPlayerArrangement): ModernArtworkPresentation =
    if (arrangement == DefaultPlayerArrangement.Vertical) this else ModernArtworkPresentation.TRADITIONAL

enum class ModernImmersiveTrackDetailsPlacement(val storageValue: String, @get:StringRes val labelRes: Int) {
    BELOW_ARTWORK("below_artwork", R.string.modern_track_details_below_artwork),
    OVER_FADE("over_fade", R.string.modern_track_details_over_fade);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: BELOW_ARTWORK
    }
}
