package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.annotation.StringRes
import io.github.rsgarrido.sazanami.R

enum class ModernPlayPauseEmphasis(val storageValue: String, @get:StringRes val labelRes: Int) {
    UNIFORM("uniform", R.string.modern_option_emphasis_uniform),
    STANDARD("standard", R.string.modern_option_transport_standard),
    PROMINENT("prominent", R.string.modern_option_emphasis_prominent);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: STANDARD
    }
}

enum class ModernControlDistribution(val storageValue: String, @get:StringRes val labelRes: Int) {
    COMPACT("compact", R.string.modern_option_transport_compact),
    STANDARD("standard", R.string.modern_option_transport_standard),
    SPREAD("spread", R.string.modern_option_distribution_spread);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: STANDARD
    }
}

enum class ModernDurationDisplay(val storageValue: String, @get:StringRes val labelRes: Int) {
    TOTAL("total", R.string.modern_option_duration_total),
    REMAINING("remaining", R.string.modern_option_duration_remaining);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: TOTAL
    }
}

enum class ModernTimingSize(
    val storageValue: String, @get:StringRes val labelRes: Int, internal val scale: Float
) {
    COMPACT("compact", R.string.modern_option_timing_compact, .85f),
    STANDARD("standard", R.string.modern_option_transport_standard, 1f),
    LARGE("large", R.string.modern_option_transport_large, 1.20f);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: STANDARD
    }
}

enum class ModernTimingPlacement(val storageValue: String, @get:StringRes val labelRes: Int) {
    ABOVE("above", R.string.modern_option_timing_above),
    BELOW("below", R.string.modern_option_timing_below);

    companion object {
        fun fromStorageValue(value: String?) = entries.firstOrNull { it.storageValue == value } ?: BELOW
    }
}
