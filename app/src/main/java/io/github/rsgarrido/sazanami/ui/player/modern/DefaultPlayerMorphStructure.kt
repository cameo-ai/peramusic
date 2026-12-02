package io.github.rsgarrido.sazanami.ui.player.modern

import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutConfiguration

/** Combined endpoint; children keep their established order and never have independent positions. */
data class DefaultMorphMetadataVisibility(val title: Boolean = true, val artist: Boolean = true) {
    val hasDestination: Boolean get() = title || artist
}

/**
 * Value identity for user-requested structure. Host size, arrangement, insets and font scale stay
 * in PlayerMorphLayoutFrame, whose existing generation protocol handles responsive remeasurement.
 * No song, palette, preset name, playback state or animation progress belongs in this identity.
 * Production keeps Legacy until Session 5 connects normalized layout intent to composition.
 */
data class DefaultPlayerMorphStructure(
    val layout: DefaultPlayerLayoutConfiguration = DefaultPlayerLayoutConfiguration.legacyEquivalent(),
    val sizing: Sizing = Sizing.from(ModernPlayerAppearance.Default)
) {
    val artworkVisible: Boolean get() = layout.isVisible(DefaultPlayerElement.ARTWORK, false)
    val metadata: DefaultMorphMetadataVisibility get() = DefaultMorphMetadataVisibility(
        layout.isVisible(DefaultPlayerElement.TITLE, false),
        layout.isVisible(DefaultPlayerElement.ARTIST, false)
    )

    /** Only appearance values that can change section/endpoint dimensions or alignment. */
    data class Sizing(
        val artwork: ModernArtworkSize,
        val controls: ModernControlSize,
        val seekbar: ModernSeekbarStyle,
        val waveform: ModernWaveformSize,
        val layout: ModernLayoutAppearance,
        val metadataSize: ModernMetadataSize = ModernMetadataSize.STANDARD,
        val titleWeight: ModernTitleWeight = ModernTitleWeight.BOLD,
        val metadataSpacing: ModernMetadataSpacing = ModernMetadataSpacing.STANDARD,
        val controlEmphasis: ModernPlayPauseEmphasis = ModernPlayPauseEmphasis.STANDARD,
        val controlDistribution: ModernControlDistribution = ModernControlDistribution.STANDARD,
        val timingSize: ModernTimingSize = ModernTimingSize.STANDARD,
        val timingPlacement: ModernTimingPlacement = ModernTimingPlacement.BELOW
    ) {
        companion object {
            fun from(appearance: ModernPlayerAppearance, hasTimingLabels: Boolean = true): Sizing = Sizing(
                appearance.artwork.size, appearance.controls.size, appearance.seekbar.style.legacyProjection,
                appearance.seekbar.waveformSize, appearance.layout,
                appearance.metadata.size, appearance.metadata.titleWeight, appearance.metadata.spacing,
                appearance.controls.emphasis, appearance.controls.distribution,
                if (hasTimingLabels) appearance.seekbar.timingSize else ModernTimingSize.STANDARD,
                if (hasTimingLabels) appearance.seekbar.timingPlacement else ModernTimingPlacement.BELOW
            )
        }
    }

    companion object {
        val Legacy = DefaultPlayerMorphStructure()

        fun from(snapshot: DefaultPlayerConfigurationSnapshot): DefaultPlayerMorphStructure =
            DefaultPlayerMorphStructure(snapshot.layout, Sizing.from(snapshot.appearance,
                snapshot.isVisible(DefaultPlayerElement.ELAPSED_TIME) || snapshot.isVisible(DefaultPlayerElement.TOTAL_TIME)))
    }
}

/** Invalid or not-yet-current measurements are Pending, never deliberate absence. */
sealed interface DefaultMorphDestination {
    data object Pending : DefaultMorphDestination
    data object Absent : DefaultMorphDestination
    data class Measured(val bounds: androidx.compose.ui.geometry.Rect) : DefaultMorphDestination
}

/** Source-only visuals stay at their measured mini rectangle and fade reversibly with progress. */
internal fun defaultMorphSourceAlpha(hasDestination: Boolean, progress: Float): Float =
    if (hasDestination) 1f else 1f - progress.coerceIn(0f, 1f)

