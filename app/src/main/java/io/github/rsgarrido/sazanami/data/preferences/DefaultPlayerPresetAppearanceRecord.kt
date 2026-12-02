package io.github.rsgarrido.sazanami.data.preferences

import io.github.rsgarrido.sazanami.ui.player.modern.DEFAULT_MODERN_ARTWORK_BORDER_COLOR_ARGB
import io.github.rsgarrido.sazanami.ui.player.modern.DEFAULT_MODERN_GRADIENT_START_ARGB
import io.github.rsgarrido.sazanami.ui.player.modern.DEFAULT_MODERN_GRADIENT_END_ARGB
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkBorderThickness
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkBorderColorMode
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkCornerRounding
import io.github.rsgarrido.sazanami.ui.player.modern.ModernCustomGradientAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernGradientDirection
import io.github.rsgarrido.sazanami.ui.player.modern.normalizeModernOpaqueColor
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkPresentation
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveArtworkCoverage
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveArtworkFade
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveTrackDetailsPlacement
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkFit
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkShadow
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkShape
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBlurStrength
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlAccent
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernDimmingStrength
import io.github.rsgarrido.sazanami.ui.player.modern.ModernLayoutAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernLayoutDensity
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataAlignment
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataSpacing
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlDistribution
import io.github.rsgarrido.sazanami.ui.player.modern.ModernDurationDisplay
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayPauseEmphasis
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTimingPlacement
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTimingSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarColorMode
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSecondaryMetadataEmphasis
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTitleWeight
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformDensity
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformSize
import io.github.rsgarrido.sazanami.ui.player.modern.sanitizeModernSolidColorArgb
import kotlinx.serialization.Serializable

/** Wire values use the existing explicit storage strings and the existing fallback decoders. */
@Serializable
internal data class PresetAppearanceRecord(
    val seekbarStyle: String? = null,
    val waveformSize: String? = null,
    val waveformDensity: String? = null,
    val seekbarColorMode: String? = null,
    val backgroundStyle: String? = null,
    val blurStrength: String? = null,
    val dimmingStrength: String? = null,
    val solidColorArgb: Long? = null,
    val artworkShape: String? = null,
    val artworkSize: String? = null,
    val artworkFit: String? = null,
    val artworkShadow: String? = null,
    val controlStyle: String? = null,
    val controlSize: String? = null,
    val controlAccent: String? = null,
    val layoutDensity: String? = null,
    val metadataAlignment: String? = null,
    val showAudioQualityBadge: Boolean? = null,
    val showStatusBar: Boolean = ModernPlayerAppearance.Default.showStatusBar,
    val metadataSize: String? = null,
    val titleWeight: String? = null,
    val secondaryMetadataEmphasis: String? = null,
    val metadataSpacing: String? = null,
    val artworkCornerRounding: String? = null,
    val artworkBorderThickness: String? = null,
    val artworkBorderColorMode: String? = null,
    val artworkBorderColorArgb: Long? = null,
    val gradientStartColorArgb: Long? = null,
    val gradientEndColorArgb: Long? = null,
    val gradientDirection: String? = null,
    val playPauseEmphasis: String? = null,
    val controlDistribution: String? = null,
    val durationDisplay: String? = null,
    val timingSize: String? = null,
    val timingPlacement: String? = null,
    val artworkPresentation: String? = null,
    val immersiveArtworkCoverage: String? = null,
    val immersiveArtworkFade: String? = null,
    val immersiveTrackDetailsPlacement: String? = null
) {
    fun toAppearance() = ModernPlayerAppearance(
        seekbar = ModernSeekbarAppearance(
            ModernSeekbarStyle.fromStorageValue(seekbarStyle), ModernWaveformSize.fromStorageValue(waveformSize),
            ModernWaveformDensity.fromStorageValue(waveformDensity), ModernSeekbarColorMode.fromStorageValue(seekbarColorMode),
            ModernDurationDisplay.fromStorageValue(durationDisplay), ModernTimingSize.fromStorageValue(timingSize),
            ModernTimingPlacement.fromStorageValue(timingPlacement)
        ),
        background = ModernBackgroundAppearance(
            ModernBackgroundStyle.fromStorageValue(backgroundStyle), ModernBlurStrength.fromStorageValue(blurStrength),
            ModernDimmingStrength.fromStorageValue(dimmingStrength), sanitizeModernSolidColorArgb(solidColorArgb),
            ModernCustomGradientAppearance(
                normalizeModernOpaqueColor(gradientStartColorArgb, DEFAULT_MODERN_GRADIENT_START_ARGB),
                normalizeModernOpaqueColor(gradientEndColorArgb, DEFAULT_MODERN_GRADIENT_END_ARGB),
                ModernGradientDirection.fromStorageValue(gradientDirection)
            )
        ),
        artwork = ModernArtworkAppearance(
            ModernArtworkShape.fromStorageValue(artworkShape), ModernArtworkSize.fromStorageValue(artworkSize),
            ModernArtworkFit.fromStorageValue(artworkFit), ModernArtworkShadow.fromStorageValue(artworkShadow),
            ModernArtworkCornerRounding.fromStorageValue(artworkCornerRounding),
            ModernArtworkBorderThickness.fromStorageValue(artworkBorderThickness),
            ModernArtworkBorderColorMode.fromStorageValue(artworkBorderColorMode),
            normalizeModernOpaqueColor(artworkBorderColorArgb, DEFAULT_MODERN_ARTWORK_BORDER_COLOR_ARGB),
            ModernArtworkPresentation.fromStorageValue(artworkPresentation),
            ModernImmersiveArtworkCoverage.fromStorageValue(immersiveArtworkCoverage),
            ModernImmersiveArtworkFade.fromStorageValue(immersiveArtworkFade),
            ModernImmersiveTrackDetailsPlacement.fromStorageValue(immersiveTrackDetailsPlacement)
        ),
        controls = ModernControlAppearance(
            ModernControlStyle.fromStorageValue(controlStyle), ModernControlSize.fromStorageValue(controlSize),
            ModernControlAccent.fromStorageValue(controlAccent),
            ModernPlayPauseEmphasis.fromStorageValue(playPauseEmphasis),
            ModernControlDistribution.fromStorageValue(controlDistribution)
        ),
        layout = ModernLayoutAppearance(
            ModernLayoutDensity.fromStorageValue(layoutDensity),
            ModernMetadataAlignment.fromStorageValue(metadataAlignment),
            showAudioQualityBadge ?: ModernPlayerAppearance.Default.layout.showAudioQualityBadge
        ),
        showStatusBar = showStatusBar,
        metadata = ModernMetadataAppearance(
            size = ModernMetadataSize.fromStorageValue(metadataSize),
            titleWeight = ModernTitleWeight.fromStorageValue(titleWeight),
            secondaryEmphasis = ModernSecondaryMetadataEmphasis.fromStorageValue(secondaryMetadataEmphasis),
            spacing = ModernMetadataSpacing.fromStorageValue(metadataSpacing)
        )
    )

    companion object {
        fun from(appearance: ModernPlayerAppearance) = PresetAppearanceRecord(
            seekbarStyle = appearance.seekbar.style.storageValue,
            waveformSize = appearance.seekbar.waveformSize.storageValue,
            waveformDensity = appearance.seekbar.waveformDensity.storageValue,
            seekbarColorMode = appearance.seekbar.colorMode.storageValue,
            backgroundStyle = appearance.background.style.storageValue,
            blurStrength = appearance.background.blurStrength.storageValue,
            dimmingStrength = appearance.background.dimmingStrength.storageValue,
            solidColorArgb = appearance.background.solidColorArgb,
            artworkShape = appearance.artwork.shape.storageValue,
            artworkSize = appearance.artwork.size.storageValue,
            artworkFit = appearance.artwork.fit.storageValue,
            artworkShadow = appearance.artwork.shadow.storageValue,
            controlStyle = appearance.controls.style.storageValue,
            controlSize = appearance.controls.size.storageValue,
            controlAccent = appearance.controls.accent.storageValue,
            layoutDensity = appearance.layout.density.storageValue,
            metadataAlignment = appearance.layout.metadataAlignment.storageValue,
            showAudioQualityBadge = appearance.layout.showAudioQualityBadge,
            showStatusBar = appearance.showStatusBar,
            metadataSize = appearance.metadata.size.storageValue,
            titleWeight = appearance.metadata.titleWeight.storageValue,
            secondaryMetadataEmphasis = appearance.metadata.secondaryEmphasis.storageValue,
            metadataSpacing = appearance.metadata.spacing.storageValue,
            artworkCornerRounding = appearance.artwork.cornerRounding.storageValue,
            artworkBorderThickness = appearance.artwork.borderThickness.storageValue,
            artworkBorderColorMode = appearance.artwork.borderColorMode.storageValue,
            artworkBorderColorArgb = appearance.artwork.borderColorArgb,
            gradientStartColorArgb = appearance.background.gradient.startColorArgb,
            gradientEndColorArgb = appearance.background.gradient.endColorArgb,
            gradientDirection = appearance.background.gradient.direction.storageValue,
            playPauseEmphasis = appearance.controls.emphasis.storageValue,
            controlDistribution = appearance.controls.distribution.storageValue,
            durationDisplay = appearance.seekbar.durationDisplay.storageValue,
            timingSize = appearance.seekbar.timingSize.storageValue,
            timingPlacement = appearance.seekbar.timingPlacement.storageValue,
            artworkPresentation = appearance.artwork.presentation.storageValue,
            immersiveArtworkCoverage = appearance.artwork.immersiveCoverage.storageValue,
            immersiveArtworkFade = appearance.artwork.immersiveFade.storageValue,
            immersiveTrackDetailsPlacement = appearance.artwork.immersiveTrackDetailsPlacement.storageValue
        )
    }
}
