package io.github.rsgarrido.sazanami.ui.settings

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
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkShape
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkShadow
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBlurStrength
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlAccent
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
        SolidColorPicker(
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
}

@Composable
internal fun DefaultPlayerArtworkControls(
    appearance: ModernPlayerAppearance,
    onAppearanceEdited: ((ModernPlayerAppearance) -> ModernPlayerAppearance) -> Unit
) {
    ChoiceGroup(
        "artwork_shape", stringResource(R.string.modern_shape), ModernArtworkShape.entries,
        appearance.artwork.shape, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(artwork = current.artwork.copy(shape = value))
        }
    }
    ChoiceGroup(
        "artwork_size", stringResource(R.string.modern_size), ModernArtworkSize.entries,
        appearance.artwork.size, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(artwork = current.artwork.copy(size = value))
        }
    }
    ChoiceGroup(
        "artwork_fit", stringResource(R.string.modern_image_fit), ModernArtworkFit.entries,
        appearance.artwork.fit, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(artwork = current.artwork.copy(fit = value))
        }
    }
    ChoiceGroup(
        "artwork_shadow", stringResource(R.string.modern_shadow), ModernArtworkShadow.entries,
        appearance.artwork.shadow, { it.localizedLabel() }
    ) { value ->
        onAppearanceEdited { current ->
            current.copy(artwork = current.artwork.copy(shadow = value))
        }
    }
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
private fun SolidColorPicker(
    argb: Long,
    onColorChanged: ((Long) -> Long) -> Unit
) {
    val sanitized = sanitizeModernSolidColorArgb(argb)
    val hsv = remember(sanitized) { modernArgbToHsv(sanitized) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("default_player_appearance_background_color")
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(stringResource(R.string.modern_solid_color), style = MaterialTheme.typography.labelLarge)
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
                        .testTag("default_player_appearance_background_swatch_$hex")
                        .semantics { contentDescription = "#$hex" },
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
        ColorSlider("hue", stringResource(R.string.modern_hue), hsv.hue, 0f..359f) { value ->
            onColorChanged { current ->
                modernHsvToArgb(modernArgbToHsv(current).copy(hue = value))
            }
        }
        ColorSlider("saturation", stringResource(R.string.modern_saturation), hsv.saturation, 0f..1f) { value ->
            onColorChanged { current ->
                modernHsvToArgb(modernArgbToHsv(current).copy(saturation = value))
            }
        }
        ColorSlider("brightness", stringResource(R.string.modern_brightness), hsv.value, 0.08f..1f) { value ->
            onColorChanged { current ->
                modernHsvToArgb(modernArgbToHsv(current).copy(value = value))
            }
        }
    }
}

@Composable
private fun ColorSlider(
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
                .testTag("default_player_appearance_background_color_$channel")
                .semantics { contentDescription = label }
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
