package io.github.rsgarrido.sazanami.ui.settings

import androidx.annotation.StringRes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkFit
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkPresentation
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveArtworkCoverage
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveArtworkFade
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveTrackDetailsPlacement
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkBorderThickness
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkBorderColorMode
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkCornerRounding
import io.github.rsgarrido.sazanami.ui.player.modern.ModernGradientDirection
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkShape
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkShadow
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBlurStrength
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlAccent
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlDistribution
import io.github.rsgarrido.sazanami.ui.player.modern.ModernDurationDisplay
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayPauseEmphasis
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTimingPlacement
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTimingSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernDimmingStrength
import io.github.rsgarrido.sazanami.ui.player.modern.ModernLayoutDensity
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataAlignment
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataSpacing
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarColorMode
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSolidColorSwatches
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformDensity
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformSize
import io.github.rsgarrido.sazanami.ui.player.modern.localizedLabel
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSecondaryMetadataEmphasis
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTitleWeight
import io.github.rsgarrido.sazanami.ui.player.modern.modernArgbToHsv
import io.github.rsgarrido.sazanami.ui.player.modern.modernHsvToArgb
import io.github.rsgarrido.sazanami.ui.player.modern.sanitizeModernSolidColorArgb

/** Shared by the saved-preset settings screen and the isolated editor draft. */
@Composable
internal fun DefaultPlayerSeekbarControls(
    appearance: ModernPlayerAppearance,
    onAppearanceEdited: ((ModernPlayerAppearance) -> ModernPlayerAppearance) -> Unit
) {
    ChoiceGroup(
        "seekbar_style",
        title = stringResource(R.string.modern_style),
        options = ModernSeekbarStyle.entries,
        selected = appearance.seekbar.style,
        label = { it.localizedLabel() },
        onSelected = { style ->
            onAppearanceEdited { current ->
                current.copy(seekbar = current.seekbar.copy(style = style))
            }
        }
    )

    if (appearance.seekbar.style.usesWaveformData) {
        ChoiceGroup(
            "waveform_size",
            title = stringResource(R.string.modern_waveform_size),
            options = ModernWaveformSize.entries,
            selected = appearance.seekbar.waveformSize,
            label = { it.localizedLabel() },
            onSelected = { size ->
                onAppearanceEdited { current ->
                    current.copy(seekbar = current.seekbar.copy(waveformSize = size))
                }
            }
        )
        ChoiceGroup(
            "waveform_density",
            title = stringResource(R.string.modern_waveform_density),
            options = ModernWaveformDensity.entries,
            selected = appearance.seekbar.waveformDensity,
            label = { it.localizedLabel() },
            onSelected = { density ->
                onAppearanceEdited { current ->
                    current.copy(seekbar = current.seekbar.copy(waveformDensity = density))
                }
            }
        )
    }

    ChoiceGroup(
        "progress_color",
        title = stringResource(R.string.modern_progress_color),
        options = ModernSeekbarColorMode.entries,
        selected = appearance.seekbar.colorMode,
        label = { it.localizedLabel() },
        onSelected = { mode ->
            onAppearanceEdited { current ->
                current.copy(seekbar = current.seekbar.copy(colorMode = mode))
            }
        }
    )
    ChoiceGroup(
        "duration_display", stringResource(R.string.modern_duration_display), ModernDurationDisplay.entries,
        appearance.seekbar.durationDisplay, { stringResource(it.labelRes) }
    ) { mode -> onAppearanceEdited { it.copy(seekbar = it.seekbar.copy(durationDisplay = mode)) } }
    ChoiceGroup(
        "timing_size", stringResource(R.string.modern_timing_size), ModernTimingSize.entries,
        appearance.seekbar.timingSize, { stringResource(it.labelRes) }
    ) { size -> onAppearanceEdited { it.copy(seekbar = it.seekbar.copy(timingSize = size)) } }
    ChoiceGroup(
        "timing_placement", stringResource(R.string.modern_timing_placement), ModernTimingPlacement.entries,
        appearance.seekbar.timingPlacement, { stringResource(it.labelRes) }
    ) { placement -> onAppearanceEdited { it.copy(seekbar = it.seekbar.copy(timingPlacement = placement)) } }
}

@Composable
internal fun DefaultPlayerBackgroundControls(
    appearance: ModernPlayerAppearance,
    onAppearanceEdited: ((ModernPlayerAppearance) -> ModernPlayerAppearance) -> Unit
) {
    ChoiceGroup(
        "background_style",
        title = stringResource(R.string.modern_style),
        options = ModernBackgroundStyle.entries,
        selected = appearance.background.style,
        label = { it.localizedLabel() },
        onSelected = { style ->
            onAppearanceEdited { current ->
                current.copy(background = current.background.copy(style = style))
            }
        }
    )

    if (appearance.background.style.supportsBlur) {
        ChoiceGroup(
            "blur_strength",
            title = stringResource(R.string.modern_blur_strength),
            options = ModernBlurStrength.entries,
            selected = appearance.background.blurStrength,
            label = { it.localizedLabel() },
            onSelected = { strength ->
                onAppearanceEdited { current ->
                    current.copy(background = current.background.copy(blurStrength = strength))
                }
            }
        )
    }

    if (appearance.background.style.supportsDimming) {
        ChoiceGroup(
            "dimming",
            title = stringResource(R.string.modern_dimming),
            options = ModernDimmingStrength.entries,
            selected = appearance.background.dimmingStrength,
            label = { it.localizedLabel() },
            onSelected = { strength ->
                onAppearanceEdited { current ->
                    current.copy(background = current.background.copy(dimmingStrength = strength))
                }
            }
        )
    }

    if (appearance.background.style == ModernBackgroundStyle.SOLID_COLOR) {
        AppearanceColorPicker(
            field = "background",
            label = stringResource(R.string.modern_solid_color),
            argb = appearance.background.solidColorArgb,
            onColorChanged = { transform ->
                onAppearanceEdited { current ->
                    current.copy(
                        background = current.background.copy(
                            solidColorArgb = transform(current.background.solidColorArgb)
                        )
                    )
                }
            }
        )
    }
    if (appearance.background.style == ModernBackgroundStyle.CUSTOM_GRADIENT) {
        val gradient = appearance.background.gradient
        AppearanceColorPicker("gradient_start", stringResource(R.string.modern_gradient_start_color), gradient.startColorArgb) { edit ->
            onAppearanceEdited { current ->
                val value = current.background.gradient
                current.copy(background = current.background.copy(gradient = value.copy(startColorArgb = edit(value.startColorArgb))))
            }
        }
        AppearanceColorPicker("gradient_end", stringResource(R.string.modern_gradient_end_color), gradient.endColorArgb) { edit ->
            onAppearanceEdited { current ->
                val value = current.background.gradient
                current.copy(background = current.background.copy(gradient = value.copy(endColorArgb = edit(value.endColorArgb))))
            }
        }
        TextButton(
            onClick = { onAppearanceEdited { it.copy(background = it.background.copy(gradient = it.background.gradient.swapColors())) } },
            modifier = Modifier.testTag("default_player_appearance_gradient_swap")
        ) {
            Text(stringResource(R.string.modern_gradient_swap_colors))
        }
        ChoiceGroup(
            "gradient_direction", stringResource(R.string.modern_gradient_direction), ModernGradientDirection.entries,
            gradient.direction, { stringResource(it.labelRes) }
        ) { direction ->
            onAppearanceEdited { it.copy(background = it.background.copy(gradient = it.background.gradient.copy(direction = direction))) }
        }
    }
}

@Composable
internal fun DefaultPlayerArtworkControls(
    appearance: ModernPlayerAppearance,
    onAppearanceEdited: ((ModernPlayerAppearance) -> ModernPlayerAppearance) -> Unit,
    @StringRes placementHint: Int?
) {
    ChoiceGroup(
        "artwork_presentation", stringResource(R.string.modern_artwork_presentation), ModernArtworkPresentation.entries,
        appearance.artwork.presentation, { stringResource(it.labelRes) }
    ) { value -> onAppearanceEdited { it.copy(artwork = it.artwork.copy(presentation = value)) } }
    if (appearance.artwork.presentation == ModernArtworkPresentation.IMMERSIVE) {
        Text(stringResource(R.string.default_player_editor_immersive_fallback), style = MaterialTheme.typography.bodySmall)
        ChoiceGroup(
            "immersive_artwork_coverage", stringResource(R.string.modern_artwork_coverage), ModernImmersiveArtworkCoverage.entries,
            appearance.artwork.immersiveCoverage, { stringResource(it.labelRes) }
        ) { value -> onAppearanceEdited { it.copy(artwork = it.artwork.copy(immersiveCoverage = value)) } }
        ChoiceGroup(
            "immersive_artwork_fade", stringResource(R.string.modern_artwork_fade), ModernImmersiveArtworkFade.entries,
            appearance.artwork.immersiveFade, { stringResource(it.labelRes) }
        ) { value -> onAppearanceEdited { it.copy(artwork = it.artwork.copy(immersiveFade = value)) } }
        ChoiceGroup(
            "immersive_track_details_placement", stringResource(R.string.modern_track_details_placement),
            ModernImmersiveTrackDetailsPlacement.entries,
            appearance.artwork.immersiveTrackDetailsPlacement, { stringResource(it.labelRes) }
        ) { value -> onAppearanceEdited { it.copy(artwork = it.artwork.copy(immersiveTrackDetailsPlacement = value)) } }
        if (placementHint != null) {
            Text(stringResource(placementHint), style = MaterialTheme.typography.bodySmall)
        }
        DefaultPlayerArtworkFitControl(appearance, onAppearanceEdited)
        return
    }
    ChoiceGroup(
        "artwork_shape", stringResource(R.string.modern_shape), ModernArtworkShape.entries,
        appearance.artwork.shape, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(artwork = current.artwork.copy(shape = value))
        }
    }
    if (appearance.artwork.shape.supportsCornerRounding) {
        ChoiceGroup(
            "corner_rounding", stringResource(R.string.modern_corner_rounding), ModernArtworkCornerRounding.entries,
            appearance.artwork.cornerRounding, { stringResource(it.labelRes) }
        ) { value -> onAppearanceEdited { it.copy(artwork = it.artwork.copy(cornerRounding = value)) } }
    }
    ChoiceGroup(
        "artwork_size", stringResource(R.string.modern_size), ModernArtworkSize.entries,
        appearance.artwork.size, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(artwork = current.artwork.copy(size = value))
        }
    }
    DefaultPlayerArtworkFitControl(appearance, onAppearanceEdited)
    ChoiceGroup(
        "artwork_shadow", stringResource(R.string.modern_shadow), ModernArtworkShadow.entries,
        appearance.artwork.shadow, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(artwork = current.artwork.copy(shadow = value))
        }
    }
    ChoiceGroup(
        "border_thickness", stringResource(R.string.modern_artwork_border_thickness), ModernArtworkBorderThickness.entries,
        appearance.artwork.borderThickness, { stringResource(it.labelRes) }
    ) { value -> onAppearanceEdited { it.copy(artwork = it.artwork.copy(borderThickness = value)) } }
    if (appearance.artwork.borderThickness != ModernArtworkBorderThickness.OFF) {
        ChoiceGroup(
            "border_color_mode", stringResource(R.string.modern_artwork_border_color), ModernArtworkBorderColorMode.entries,
            appearance.artwork.borderColorMode, { stringResource(it.labelRes) }
        ) { value -> onAppearanceEdited { it.copy(artwork = it.artwork.copy(borderColorMode = value)) } }
        if (appearance.artwork.borderColorMode == ModernArtworkBorderColorMode.CUSTOM) {
            AppearanceColorPicker("artwork_border", stringResource(R.string.modern_artwork_custom_border_color),
                appearance.artwork.borderColorArgb) { edit ->
                onAppearanceEdited { current ->
                    current.copy(artwork = current.artwork.copy(borderColorArgb = edit(current.artwork.borderColorArgb)))
                }
            }
        }
    }
}

@Composable
private fun DefaultPlayerArtworkFitControl(
    appearance: ModernPlayerAppearance,
    onAppearanceEdited: ((ModernPlayerAppearance) -> ModernPlayerAppearance) -> Unit
) {
    ChoiceGroup(
        "artwork_fit", stringResource(R.string.modern_image_fit), ModernArtworkFit.entries,
        appearance.artwork.fit, { it.localizedLabel() }
    ) { value -> onAppearanceEdited { it.copy(artwork = it.artwork.copy(fit = value)) } }
}

@Composable
internal fun DefaultPlayerPlaybackControls(
    appearance: ModernPlayerAppearance,
    onAppearanceEdited: ((ModernPlayerAppearance) -> ModernPlayerAppearance) -> Unit
) {
    ChoiceGroup(
        "controls_style", stringResource(R.string.modern_style), ModernControlStyle.entries,
        appearance.controls.style, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(controls = current.controls.copy(style = value))
        }
    }
    ChoiceGroup(
        "controls_size", stringResource(R.string.modern_size), ModernControlSize.entries,
        appearance.controls.size, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(controls = current.controls.copy(size = value))
        }
    }
    ChoiceGroup(
        "controls_accent", stringResource(R.string.modern_accent), ModernControlAccent.entries,
        appearance.controls.accent, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(controls = current.controls.copy(accent = value))
        }
    }
    ChoiceGroup(
        "play_pause_emphasis", stringResource(R.string.modern_play_pause_emphasis), ModernPlayPauseEmphasis.entries,
        appearance.controls.emphasis, { stringResource(it.labelRes) }
    ) { emphasis -> onAppearanceEdited { it.copy(controls = it.controls.copy(emphasis = emphasis)) } }
    ChoiceGroup(
        "control_distribution", stringResource(R.string.modern_control_distribution), ModernControlDistribution.entries,
        appearance.controls.distribution, { stringResource(it.labelRes) }
    ) { distribution -> onAppearanceEdited { it.copy(controls = it.controls.copy(distribution = distribution)) } }
}

@Composable
internal fun DefaultPlayerSpacingControls(
    appearance: ModernPlayerAppearance,
    onAppearanceEdited: ((ModernPlayerAppearance) -> ModernPlayerAppearance) -> Unit
) {
    ChoiceGroup(
        "layout_density", stringResource(R.string.modern_density), ModernLayoutDensity.entries,
        appearance.layout.density, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(layout = current.layout.copy(density = value))
        }
    }
}

@Composable
internal fun DefaultPlayerTrackDetailsControls(
    appearance: ModernPlayerAppearance,
    onAppearanceEdited: ((ModernPlayerAppearance) -> ModernPlayerAppearance) -> Unit
) {
    ChoiceGroup(
        "metadata_alignment", stringResource(R.string.modern_metadata_alignment), ModernMetadataAlignment.entries,
        appearance.layout.metadataAlignment, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(layout = current.layout.copy(metadataAlignment = value))
        }
    }
    ChoiceGroup(
        "metadata_size", stringResource(R.string.modern_metadata_size), ModernMetadataSize.entries,
        appearance.metadata.size, { stringResource(it.labelRes) }
    ) { value -> onAppearanceEdited { it.copy(metadata = it.metadata.copy(size = value)) } }
    ChoiceGroup(
        "title_weight", stringResource(R.string.modern_title_weight), ModernTitleWeight.entries,
        appearance.metadata.titleWeight, { stringResource(it.labelRes) }
    ) { value -> onAppearanceEdited { it.copy(metadata = it.metadata.copy(titleWeight = value)) } }
    ChoiceGroup(
        "secondary_metadata_emphasis", stringResource(R.string.modern_secondary_metadata_emphasis),
        ModernSecondaryMetadataEmphasis.entries, appearance.metadata.secondaryEmphasis, { stringResource(it.labelRes) }
    ) { value -> onAppearanceEdited { it.copy(metadata = it.metadata.copy(secondaryEmphasis = value)) } }
    ChoiceGroup(
        "metadata_spacing", stringResource(R.string.modern_metadata_spacing), ModernMetadataSpacing.entries,
        appearance.metadata.spacing, { stringResource(it.labelRes) }
    ) { value -> onAppearanceEdited { it.copy(metadata = it.metadata.copy(spacing = value)) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceColorPicker(
    field: String,
    label: String,
    argb: Long,
    onColorChanged: ((Long) -> Long) -> Unit
) {
    val tag = "default_player_appearance_$field"
    val sanitized = sanitizeModernSolidColorArgb(argb)
    val hsv = remember(sanitized) { modernArgbToHsv(sanitized) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tag}_color")
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(Color(sanitized.toInt()), RoundedCornerShape(12.dp))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        RoundedCornerShape(12.dp)
                    )
            )
            Text(
                text = "#" + colorHex(sanitized),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(top = 10.dp, bottom = 8.dp).selectableGroup()
        ) {
            ModernSolidColorSwatches.forEach { swatch ->
                val hex = colorHex(swatch)
                val selected = sanitizeModernSolidColorArgb(swatch) == sanitized
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .selectable(selected = selected, role = Role.RadioButton) { onColorChanged { swatch } }
                        .testTag("${tag}_swatch_$hex")
                        .semantics { contentDescription = if (field == "background") "#$hex" else "$label, #$hex" },
                    contentAlignment = Alignment.Center
                ) {
                    val shape = RoundedCornerShape(10.dp)
                    Box(
                        Modifier.size(36.dp)
                            .background(Color(swatch.toInt()), shape)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                },
                                shape = shape
                            )
                    )
                }
            }
        }
        val channelContext = label.takeUnless { field == "background" }
        ColorSlider(tag, channelContext, "hue", stringResource(R.string.modern_hue), hsv.hue, 0f..359f) { value ->
            onColorChanged { current ->
                modernHsvToArgb(modernArgbToHsv(current).copy(hue = value))
            }
        }
        ColorSlider(tag, channelContext, "saturation", stringResource(R.string.modern_saturation), hsv.saturation, 0f..1f) { value ->
            onColorChanged { current ->
                modernHsvToArgb(modernArgbToHsv(current).copy(saturation = value))
            }
        }
        val minimumBrightness = if (field == "background") 0.08f else 0f
        ColorSlider(tag, channelContext, "brightness", stringResource(R.string.modern_brightness), hsv.value, minimumBrightness..1f) { value ->
            onColorChanged { current ->
                modernHsvToArgb(modernArgbToHsv(current).copy(value = value))
            }
        }
    }
}

@Composable
private fun ColorSlider(
    tag: String,
    pickerLabel: String?,
    channel: String,
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth()
                .testTag("${tag}_color_$channel")
                .semantics { contentDescription = if (pickerLabel == null) label else "$pickerLabel, $label" }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T : Enum<T>> ChoiceGroup(
    field: String,
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelected: (T) -> Unit
) {
    val tag = "default_player_appearance_$field"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(top = 6.dp)
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelected(option) },
                    modifier = Modifier.testTag("${tag}_${option.name}"),
                    label = {
                        Text(
                            text = label(option),
                            textAlign = TextAlign.Center
                        )
                    }
                )
            }
        }
    }
}

private fun colorHex(argb: Long): String = argb.toString(16).uppercase().padStart(8, '0')
