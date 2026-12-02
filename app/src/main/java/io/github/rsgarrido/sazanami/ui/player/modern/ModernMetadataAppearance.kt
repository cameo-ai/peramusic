package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.annotation.StringRes
import io.github.rsgarrido.sazanami.R

data class ModernMetadataAppearance(
    val size: ModernMetadataSize = ModernMetadataSize.STANDARD,
    val titleWeight: ModernTitleWeight = ModernTitleWeight.BOLD,
    val secondaryEmphasis: ModernSecondaryMetadataEmphasis = ModernSecondaryMetadataEmphasis.STANDARD,
    val spacing: ModernMetadataSpacing = ModernMetadataSpacing.STANDARD
)

enum class ModernMetadataSize(val storageValue: String, @get:StringRes val labelRes: Int, internal val scale: Float) {
    COMPACT("compact", R.string.modern_option_metadata_compact, 0.85f),
    STANDARD("standard", R.string.modern_option_metadata_standard, 1f),
    LARGE("large", R.string.modern_option_metadata_large, 1.20f);

    companion object {
        fun fromStorageValue(value: String?): ModernMetadataSize =
            entries.firstOrNull { it.storageValue == value } ?: STANDARD
    }
}

enum class ModernTitleWeight(val storageValue: String, @get:StringRes val labelRes: Int) {
    REGULAR("regular", R.string.modern_option_title_weight_regular),
    MEDIUM("medium", R.string.modern_option_title_weight_medium),
    BOLD("bold", R.string.modern_option_title_weight_bold);

    companion object {
        fun fromStorageValue(value: String?): ModernTitleWeight =
            entries.firstOrNull { it.storageValue == value } ?: BOLD
    }
}

enum class ModernSecondaryMetadataEmphasis(val storageValue: String, @get:StringRes val labelRes: Int) {
    SUBTLE("subtle", R.string.modern_option_metadata_subtle),
    STANDARD("standard", R.string.modern_option_metadata_standard),
    PROMINENT("prominent", R.string.modern_option_metadata_prominent);

    companion object {
        fun fromStorageValue(value: String?): ModernSecondaryMetadataEmphasis =
            entries.firstOrNull { it.storageValue == value } ?: STANDARD
    }
}

enum class ModernMetadataSpacing(
    val storageValue: String,
    @get:StringRes val labelRes: Int,
    internal val titleArtistGapDp: Int,
    internal val albumGapDp: Int
) {
    COMPACT("compact", R.string.modern_option_metadata_compact, 3, 1),
    STANDARD("standard", R.string.modern_option_metadata_standard, 6, 3),
    SPACIOUS("spacious", R.string.modern_option_metadata_spacious, 10, 6);

    companion object {
        fun fromStorageValue(value: String?): ModernMetadataSpacing =
            entries.firstOrNull { it.storageValue == value } ?: STANDARD
    }
}
