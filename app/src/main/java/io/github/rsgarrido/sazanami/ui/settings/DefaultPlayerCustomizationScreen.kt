package io.github.rsgarrido.sazanami.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.R
import io.github.rsgarrido.sazanami.data.Song
import io.github.rsgarrido.sazanami.player.RepeatMode
import io.github.rsgarrido.sazanami.ui.AppShellIcons
import io.github.rsgarrido.sazanami.ui.AppShellTypography
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernLayoutDensity
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataAlignment
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerControlsContent
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPreviewEnvironment
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerFramedAlbumImage
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerBackground
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerDefaults
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerSeekBarContent
import io.github.rsgarrido.sazanami.ui.player.modern.ModernQueueHubButton
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerStyle
import io.github.rsgarrido.sazanami.ui.player.modern.rememberModernArtworkPalette
import io.github.rsgarrido.sazanami.ui.player.modern.resolveModernControlRowLayout
import io.github.rsgarrido.sazanami.ui.player.modern.sanitizeModernSolidColorArgb
import io.github.rsgarrido.sazanami.ui.player.modern.modernSolidColorReadabilityScrimAlpha
import io.github.rsgarrido.sazanami.ui.player.modern.resolveModernAlbumGradient

@Composable
internal fun DefaultPlayerCustomizationScreen(
    presetName: String,
    appearance: ModernPlayerAppearance,
    previewSong: Song?,
    onAppearanceEdited: ((ModernPlayerAppearance) -> ModernPlayerAppearance) -> Unit,
    onReset: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)
    var resetConfirmationVisible by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, top = 10.dp, end = 20.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.modern_back)
                )
            }
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    text = stringResource(R.string.default_player_presets_customize_title, presetName),
                    style = AppShellTypography.ScreenTitle,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.modern_changes_preview),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SettingsSection(
            title = stringResource(R.string.modern_preview),
            description = stringResource(R.string.modern_preview_description),
            icon = AppShellIcons.Deck
        ) {
            ModernPlayerAppearancePreview(
                appearance = appearance,
                previewSong = previewSong,
                modifier = Modifier.padding(12.dp)
            )
        }

        SettingsSectionSpacer()

        SettingsSection(
            title = stringResource(R.string.modern_seekbar),
            description = stringResource(R.string.modern_seekbar_description),
            icon = AppShellIcons.Seekbar
        ) {
            DefaultPlayerSeekbarControls(appearance, onAppearanceEdited)
        }

        SettingsSectionSpacer()

        SettingsSection(
            title = stringResource(R.string.modern_background),
            description = stringResource(R.string.modern_background_description),
            icon = AppShellIcons.Palette
        ) {
            DefaultPlayerBackgroundControls(appearance, onAppearanceEdited)
        }

        SettingsSectionSpacer()

        SettingsSection(
            title = stringResource(R.string.modern_artwork),
            description = stringResource(R.string.modern_artwork_description),
            icon = AppShellIcons.Deck
        ) {
            DefaultPlayerArtworkControls(appearance, onAppearanceEdited)
        }

        SettingsSectionSpacer()

        SettingsSection(
            title = stringResource(R.string.modern_playback_controls),
            description = stringResource(R.string.modern_playback_controls_description),
            icon = AppShellIcons.MusicNote
        ) {
            DefaultPlayerPlaybackControls(appearance, onAppearanceEdited)
        }

        SettingsSectionSpacer()

        SettingsSection(
            title = stringResource(R.string.modern_layout),
            description = stringResource(R.string.modern_layout_description),
            icon = AppShellIcons.ListView
        ) {
            DefaultPlayerSpacingControls(appearance, onAppearanceEdited)
            DefaultPlayerTrackDetailsControls(appearance, onAppearanceEdited)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.modern_audio_quality_badge), style = MaterialTheme.typography.labelLarge)
                    Text(
                        stringResource(R.string.modern_audio_quality_badge_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = appearance.layout.showAudioQualityBadge,
                    onCheckedChange = { checked ->
                        onAppearanceEdited { current ->
                            current.copy(
                                layout = current.layout.copy(showAudioQualityBadge = checked)
                            )
                        }
                    }
                )
            }
        }

        SettingsSectionSpacer()

        SettingsSection(
            title = stringResource(R.string.modern_reset),
            description = stringResource(R.string.modern_reset_description),
            icon = Icons.Filled.Refresh
        ) {
            ElevatedButton(
                onClick = { resetConfirmationVisible = true },
                colors = ButtonDefaults.elevatedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Text(
                    text = stringResource(R.string.modern_reset_default_appearance),
                    modifier = Modifier.padding(start = 10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }

    if (resetConfirmationVisible) {
        AlertDialog(
            onDismissRequest = { resetConfirmationVisible = false },
            title = { Text(stringResource(R.string.modern_reset_confirm_title)) },
            text = {
                Text(
                    stringResource(R.string.modern_reset_confirm_body, presetName)
                )
            },
            dismissButton = {
                TextButton(onClick = { resetConfirmationVisible = false }) {
                    Text(stringResource(R.string.modern_cancel))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        resetConfirmationVisible = false
                        onReset()
                    }
                ) {
                    Text(stringResource(R.string.modern_reset))
                }
            }
        )
    }
}

@Composable
internal fun ModernPlayerAppearancePreview(
    appearance: ModernPlayerAppearance,
    previewSong: Song?,
    modifier: Modifier = Modifier
) {
    // Preserve this compact preview's established presentation until the editor replacement.
    DefaultPlayerPreviewEnvironment {
        ModernPlayerAppearancePreviewContent(appearance, previewSong, modifier)
    }
}

@Composable
private fun ModernPlayerAppearancePreviewContent(
    appearance: ModernPlayerAppearance,
    previewSong: Song?,
    modifier: Modifier
) {
    val style = ModernPlayerDefaults.style()
    val artworkPalette = rememberModernArtworkPalette(previewSong, style.accentColor)
    val artworkSize = when (appearance.artwork.size) {
        ModernArtworkSize.COMPACT -> 100.dp
        ModernArtworkSize.STANDARD -> 124.dp
        ModernArtworkSize.LARGE -> 148.dp
    }
    val metadataAlignment = appearance.layout.metadataAlignment
    Surface(
        color = Color.Black,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(500.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            PreviewBackground(previewSong, style, appearance.background, artworkPalette)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = if (metadataAlignment == ModernMetadataAlignment.CENTER) {
                    Alignment.CenterHorizontally
                } else {
                    Alignment.Start
                }
            ) {
                Surface(
                    color = style.artworkContainerColor,
                    shape = RoundedCornerShape(appearance.artwork.shape.cornerRadiusDp.dp),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(artworkSize)
                        .shadow(
                            appearance.artwork.shadow.elevationDp.dp,
                            RoundedCornerShape(appearance.artwork.shape.cornerRadiusDp.dp)
                        )
                ) {
                    if (previewSong != null) {
                        ModernPlayerFramedAlbumImage(
                            currentSong = previewSong,
                            contentDescription = null,
                            artworkSize = artworkSize,
                            appearance = appearance.artwork,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = AppShellIcons.Deck,
                                contentDescription = null,
                                tint = style.contentColor.copy(alpha = 0.8f),
                                modifier = Modifier.size(54.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(13.dp))
                Text(
                text = previewSong?.title ?: stringResource(R.string.modern_preview_title_fallback),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = style.contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (metadataAlignment == ModernMetadataAlignment.CENTER) {
                        TextAlign.Center
                    } else {
                        TextAlign.Start
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = previewSong?.artist ?: "Sazanami",
                    style = MaterialTheme.typography.bodySmall,
                    color = style.secondaryContentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (metadataAlignment == ModernMetadataAlignment.CENTER) {
                        TextAlign.Center
                    } else {
                        TextAlign.Start
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (appearance.layout.showAudioQualityBadge) {
                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(
                                if (metadataAlignment == ModernMetadataAlignment.CENTER) {
                                    Alignment.CenterHorizontally
                                } else {
                                    Alignment.Start
                                }
                            )
                            .padding(top = 7.dp)
                    ) {
                        Text(
                            "FLAC / 24-bit",
                            style = MaterialTheme.typography.labelSmall,
                            color = style.secondaryContentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    ModernQueueHubButton(
                        onClick = {},
                        tint = style.contentColor
                    )
                }

                Spacer(
                    modifier = Modifier.height(
                        when (appearance.layout.density) {
                            ModernLayoutDensity.COMPACT -> 6.dp
                            ModernLayoutDensity.BALANCED -> 12.dp
                            ModernLayoutDensity.RELAXED -> 20.dp
                        }
                    )
                )
                ModernPlayerSeekBarContent(
                    currentPosition = 74_000,
                    duration = 214_000,
                    appearance = appearance.seekbar,
                    waveformSeed = previewSong?.let {
                        "${it.id}|${it.filePath}|${it.title}"
                    } ?: "default-player-preview",
                    artworkPalette = artworkPalette,
                    style = style,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val controlLayout = resolveModernControlRowLayout(
                        size = appearance.controls.size,
                        availableWidthDp = maxWidth.value
                    )
                    ModernPlayerControlsContent(
                        isPlaying = true,
                        isShuffleEnabled = false,
                        repeatMode = RepeatMode.OFF,
                        onPlayPauseClick = {},
                        onPreviousClick = {},
                        onNextClick = {},
                        onShuffleClick = {},
                        onRepeatClick = {},
                        style = style,
                        appearance = appearance.controls,
                        artworkPalette = artworkPalette,
                        controlScale = controlLayout.scale,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.PreviewBackground(
    previewSong: Song?,
    style: ModernPlayerStyle,
    appearance: ModernBackgroundAppearance,
    artworkPalette: io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkPalette
) {
    if (previewSong != null) {
        ModernPlayerBackground(
            currentSong = previewSong,
            style = style,
            appearance = appearance,
            artworkPalette = artworkPalette
        )
        return
    }

    val background = when (appearance.style) {
        ModernBackgroundStyle.PURE_BLACK -> Brush.verticalGradient(listOf(Color.Black, Color.Black))
        ModernBackgroundStyle.SOLID_COLOR -> Brush.verticalGradient(
            listOf(
                Color(sanitizeModernSolidColorArgb(appearance.solidColorArgb).toInt()),
                Color(sanitizeModernSolidColorArgb(appearance.solidColorArgb).toInt())
            )
        )
        ModernBackgroundStyle.ALBUM_GRADIENT -> {
            val gradient = resolveModernAlbumGradient(artworkPalette, style.accentColor)
            Brush.verticalGradient(listOf(gradient.top, gradient.center, gradient.bottom))
        }
        else -> Brush.verticalGradient(
            listOf(style.accentColor.copy(alpha = 0.72f), Color.Black)
        )
    }
    Box(
        modifier = Modifier
            .matchParentSize()
            .background(background)
    )
    if (appearance.style.supportsDimming) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = appearance.dimmingStrength.overlayAlpha))
        )
    }
    if (appearance.style == ModernBackgroundStyle.SOLID_COLOR) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Color.Black.copy(
                        alpha = modernSolidColorReadabilityScrimAlpha(
                            appearance.solidColorArgb
                        )
                    )
                )
        )
    }
}
