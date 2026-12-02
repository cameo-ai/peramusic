package io.github.rsgarrido.sazanami.ui.player.modern

import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutConfiguration
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutProfile
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSectionPlacement

/**
 * Value-only bridge to existing appearance types, deliberately outside the pure layout package.
 * Not installed in preferences, ViewModel, editor, or player rendering. Snapshot identity/selection
 * lives separately; constructing or copying a snapshot cannot select a preset or overwrite My Player.
 * Landscape choice and artwork-transition style remain independent existing preferences.
 */
data class DefaultPlayerConfigurationSnapshot(
    val appearance: ModernPlayerAppearance,
    val layout: DefaultPlayerLayoutConfiguration = DefaultPlayerLayoutConfiguration.legacyEquivalent()
) {
    fun isVisible(element: DefaultPlayerElement): Boolean =
        layout.isVisible(element, appearance.layout.showAudioQualityBadge)

    fun sectionsFor(profile: DefaultPlayerLayoutProfile): List<DefaultPlayerSectionPlacement> =
        layout.sectionsFor(profile, appearance.layout.showAudioQualityBadge)

    companion object {
        /** Retains every appearance value, including the existing badge visibility source. */
        fun fromLegacy(appearance: ModernPlayerAppearance): DefaultPlayerConfigurationSnapshot =
            DefaultPlayerConfigurationSnapshot(appearance)
    }
}

/** Read-only mapping, not a replacement for production selection or its edit/reset semantics. */
fun ModernAppearanceChoice.configurationIdentity(): DefaultPlayerPresetIdentity = when (this) {
    ModernAppearanceChoice.MY_PLAYER -> DefaultPlayerPresetIdentity.MyPlayer
    ModernAppearanceChoice.DEFAULT -> DefaultPlayerPresetIdentity.BuiltIn(DefaultPlayerBuiltInPreset.DEFAULT)
    ModernAppearanceChoice.ARTWORK_FOCUS -> DefaultPlayerPresetIdentity.BuiltIn(DefaultPlayerBuiltInPreset.ARTWORK_FOCUS)
    ModernAppearanceChoice.MINIMAL -> DefaultPlayerPresetIdentity.BuiltIn(DefaultPlayerBuiltInPreset.MINIMAL)
    ModernAppearanceChoice.COLORFUL -> DefaultPlayerPresetIdentity.BuiltIn(DefaultPlayerBuiltInPreset.COLORFUL)
}

/** A built-in recipe remains owned by the established appearance implementation. */
fun DefaultPlayerBuiltInPreset.configurationSnapshot(): DefaultPlayerConfigurationSnapshot =
    DefaultPlayerConfigurationSnapshot.fromLegacy(when (this) {
        DefaultPlayerBuiltInPreset.DEFAULT -> ModernAppearancePreset.DEFAULT.appearance()
        DefaultPlayerBuiltInPreset.ARTWORK_FOCUS -> ModernAppearancePreset.ARTWORK_FOCUS.appearance()
        DefaultPlayerBuiltInPreset.MINIMAL -> ModernAppearancePreset.MINIMAL.appearance()
        DefaultPlayerBuiltInPreset.COLORFUL -> ModernAppearancePreset.COLORFUL.appearance()
        DefaultPlayerBuiltInPreset.IMMERSIVE -> ModernPlayerAppearance(
            artwork = ModernArtworkAppearance(
                presentation = ModernArtworkPresentation.IMMERSIVE,
                immersiveTrackDetailsPlacement = ModernImmersiveTrackDetailsPlacement.BELOW_ARTWORK
            ),
            seekbar = ModernSeekbarAppearance(
                style = ModernSeekbarStyle.WAVEFORM_GLOW,
                waveformSize = ModernWaveformSize.TALL,
                waveformDensity = ModernWaveformDensity.DETAILED
            ),
            controls = ModernControlAppearance(style = ModernControlStyle.CAPSULE),
            layout = ModernLayoutAppearance(metadataAlignment = ModernMetadataAlignment.CENTER),
            metadata = ModernMetadataAppearance(spacing = ModernMetadataSpacing.COMPACT),
            showStatusBar = false
        )
    })

/** Map the resolved arrangement, not the saved Balanced/Wide preference (which may have fallen back). */
fun DefaultPlayerArrangement.configurationProfile(): DefaultPlayerLayoutProfile = when (this) {
    DefaultPlayerArrangement.Vertical -> DefaultPlayerLayoutProfile.VERTICAL
    DefaultPlayerArrangement.Balanced -> DefaultPlayerLayoutProfile.BALANCED
    DefaultPlayerArrangement.WideWaveform -> DefaultPlayerLayoutProfile.WIDE_WAVEFORM
}
