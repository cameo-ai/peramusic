package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalDensity
import io.github.rsgarrido.sazanami.R
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.data.Song
import io.github.rsgarrido.sazanami.player.audioquality.AudioQualityInfo
import io.github.rsgarrido.sazanami.player.audioquality.AudioQualityRepository
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement

@Composable
internal fun ModernPlayerMetadataCarousel(
    carouselSongs: ModernCarouselSongs,
    carouselState: ModernArtworkCarouselState,
    audioQualityRepository: AudioQualityRepository,
    transitionStyle: ModernArtworkTransitionStyle,
    style: ModernPlayerStyle,
    layoutAppearance: ModernLayoutAppearance = ModernLayoutAppearance(),
    modifier: Modifier = Modifier,
    onPersistentContentBoundsChanged: (Rect) -> Unit = {},
    hidePersistentContent: Boolean = false,
    onOpenAlbumClick: (() -> Unit)? = null,
    onOpenArtistClick: (() -> Unit)? = null,
    onTrackInfoClick: (() -> Unit)? = null,
    expandedContentAlpha: Float = 1f,
    loadExpandedMetadata: Boolean = true,
    unclippedDestinationBounds: Boolean = false,
    measurementIdentity: Any? = null,
    runtimePlan: DefaultPlayerRuntimePlan? = null,
    metadataAppearance: ModernMetadataAppearance = ModernMetadataAppearance()
) {
    val metadataVisibility = runtimePlan?.metadataVisibility ?: DefaultMorphMetadataVisibility()
    var pageWidthPx by remember { mutableFloatStateOf(1f) }
    var stableAnchorBounds by remember(measurementIdentity, metadataVisibility) { mutableStateOf<Rect?>(null) }
    var persistentContentSize by remember(measurementIdentity, metadataVisibility) { mutableStateOf(IntSize.Zero) }

    fun publishStableDestination() {
        if (!metadataVisibility.hasDestination) return
        resolveStableMetadataDestination(
            anchorBounds = stableAnchorBounds,
            persistentContentSize = persistentContentSize
        )?.let(onPersistentContentBoundsChanged)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { size ->
                if (size.width > 0) {
                    pageWidthPx = size.width.toFloat()
                }
            }
            .onGloballyPositioned { coordinates ->
                stableAnchorBounds = coordinates.defaultPlayerDestinationBounds(unclippedDestinationBounds)
                publishStableDestination()
            },
        contentAlignment = if (layoutAppearance.metadataAlignment == ModernMetadataAlignment.CENTER) {
            Alignment.TopCenter
        } else {
            Alignment.TopStart
        }
    ) {
        carouselSongs.items().forEach { item ->
            key(item.song.id) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val gestureOffset = normalizedModernCarouselOffset(
                                offsetX = carouselState.offsetX,
                                artworkWidthPx = carouselState.artworkWidthPx
                            )
                            val transform = modernMetadataPageTransform(
                                style = transitionStyle,
                                gestureOffset = gestureOffset,
                                restingOffset = item.restingOffsetMultiplier,
                                isCurrent = item.isCurrent
                            )
                            translationX = transform.translationMultiplier * pageWidthPx
                            scaleX = transform.scale
                            scaleY = transform.scale
                            alpha = transform.alpha
                            rotationY = transform.rotationY
                            transformOrigin = TransformOrigin.Center
                            if (transform.rotationY != 0f) {
                                cameraDistance =
                                    COVER_FLOW_METADATA_CAMERA_DISTANCE_MULTIPLIER * density
                            }
                        }
                        // Neighbor pages support carousel motion, just as in the floating owner.
                        // Their text is not part of the accessible current-track presentation.
                        .suppressDefaultMorphSemantics(runtimePlan != null && !item.isCurrent),
                    contentAlignment = if (
                        layoutAppearance.metadataAlignment == ModernMetadataAlignment.CENTER
                    ) Alignment.TopCenter else Alignment.TopStart
                ) {
                    ModernPlayerMetadataPage(
                        song = item.song,
                        audioQualityRepository = audioQualityRepository,
                        style = style,
                        layoutAppearance = layoutAppearance,
                        onPersistentContentSizeChanged = if (item.isCurrent) {
                            { size ->
                                persistentContentSize = size
                                publishStableDestination()
                            }
                        } else {
                            {}
                        },
                        hidePersistentContent = hidePersistentContent,
                        onOpenAlbumClick = if (item.isCurrent) onOpenAlbumClick else null,
                        onTrackInfoClick = onTrackInfoClick.takeIf {
                            item.isCurrent && carouselState.offsetX == 0f && expandedContentAlpha == 1f
                        },
                        onOpenArtistClick = if (item.isCurrent && !hidePersistentContent &&
                            carouselState.offsetX == 0f
                        ) onOpenArtistClick else null,
                        expandedContentAlpha = expandedContentAlpha,
                        loadExpandedMetadata = loadExpandedMetadata,
                        runtimePlan = runtimePlan,
                        metadataAppearance = metadataAppearance
                    )
                }
            }
        }
    }
}

@Composable
private fun ModernPlayerMetadataPage(
    song: Song,
    audioQualityRepository: AudioQualityRepository,
    style: ModernPlayerStyle,
    layoutAppearance: ModernLayoutAppearance,
    onPersistentContentSizeChanged: (IntSize) -> Unit,
    hidePersistentContent: Boolean,
    onOpenAlbumClick: (() -> Unit)?,
    onOpenArtistClick: (() -> Unit)?,
    onTrackInfoClick: (() -> Unit)?,
    expandedContentAlpha: Float,
    loadExpandedMetadata: Boolean,
    runtimePlan: DefaultPlayerRuntimePlan?,
    metadataAppearance: ModernMetadataAppearance
) {
    var audioQualityInfo by remember(song.id, song.filePath) {
        mutableStateOf<AudioQualityInfo?>(null)
    }

    LaunchedEffect(
        song.id,
        song.filePath,
        loadExpandedMetadata,
        layoutAppearance.showAudioQualityBadge
    ) {
        audioQualityInfo = if (
            loadExpandedMetadata && layoutAppearance.showAudioQualityBadge
        ) {
            audioQualityRepository.getAudioQualityInfo(song)
        } else {
            null
        }
    }

    ModernPlayerMetadataContent(
        song = song,
        audioQualityInfo = audioQualityInfo,
        style = style,
        layoutAppearance = layoutAppearance,
        onPersistentContentSizeChanged = onPersistentContentSizeChanged,
        hidePersistentContent = hidePersistentContent,
        onOpenAlbumClick = onOpenAlbumClick,
        onOpenArtistClick = onOpenArtistClick,
        onTrackInfoClick = onTrackInfoClick,
        expandedContentAlpha = expandedContentAlpha,
        runtimePlan = runtimePlan,
        metadataAppearance = metadataAppearance
    )
}

/**
 * Visual metadata/badge assembly. Loading and carousel ownership stay in the live page above.
 * An opt-in [runtimePlan] supplies text visibility; [layoutAppearance] from that same snapshot
 * remains the badge authority. Null preserves the production inventory and loading geometry.
 */
@Composable
internal fun ModernPlayerMetadataContent(
    song: Song,
    audioQualityInfo: AudioQualityInfo?,
    style: ModernPlayerStyle,
    layoutAppearance: ModernLayoutAppearance,
    onPersistentContentSizeChanged: (IntSize) -> Unit = {},
    hidePersistentContent: Boolean = false,
    onOpenAlbumClick: (() -> Unit)? = null,
    onOpenArtistClick: (() -> Unit)? = null,
    onTrackInfoClick: (() -> Unit)? = null,
    expandedContentAlpha: Float = 1f,
    runtimePlan: DefaultPlayerRuntimePlan? = null,
    metadataAppearance: ModernMetadataAppearance = ModernMetadataAppearance()
) {
    val metadataVisibility = runtimePlan?.metadataVisibility ?: DefaultMorphMetadataVisibility()
    val showAlbum = runtimePlan?.isVisible(DefaultPlayerElement.ALBUM) ?: true
    val hasText = metadataVisibility.hasDestination || showAlbum
    if (!hasText && !layoutAppearance.showAudioQualityBadge) return
    // Preserve legacy badge loading/padding when the original text inventory is unchanged.
    // Partial metadata reserves a badge line even while loading, without leading top padding
    // for a badge-only section. Data arrival doesn't choose section presence or arrangement.
    val partialMetadata = !metadataVisibility.title || !metadataVisibility.artist || !showAlbum
    val badgeHeight = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() } + 10.dp
    Column(modifier = Modifier.fillMaxWidth()) {
        if (hasText) ModernPlayerMetadata(
            currentSong = song,
            style = style,
            alignment = layoutAppearance.metadataAlignment,
            onPersistentContentSizeChanged = onPersistentContentSizeChanged,
            hidePersistentContent = hidePersistentContent,
            onOpenAlbumClick = onOpenAlbumClick,
            onOpenArtistClick = onOpenArtistClick,
            expandedContentAlpha = expandedContentAlpha,
            visibility = metadataVisibility,
            showAlbum = showAlbum,
            refreshPersistentSizeOnPlacement = runtimePlan != null,
            metadataAppearance = metadataAppearance
        )

        if (layoutAppearance.showAudioQualityBadge) {
            val badgeModifier = Modifier
                .align(
                    if (layoutAppearance.metadataAlignment == ModernMetadataAlignment.CENTER) {
                        Alignment.CenterHorizontally
                    } else {
                        Alignment.Start
                    }
                )
                .padding(top = if (hasText) 12.dp else 0.dp)
                .graphicsLayer { alpha = expandedContentAlpha }
            if (partialMetadata) {
                Box(modifier = badgeModifier.heightIn(min = badgeHeight)) {
                    ModernPlayerAudioQualityBadge(audioQualityInfo, style, onTrackInfoClick = onTrackInfoClick)
                }
            } else ModernPlayerAudioQualityBadge(
                audioQualityInfo = audioQualityInfo,
                style = style,
                onTrackInfoClick = onTrackInfoClick,
                modifier = badgeModifier
            )
        }
    }
}

@Composable
internal fun ModernPlayerMetadata(
    currentSong: Song,
    style: ModernPlayerStyle,
    alignment: ModernMetadataAlignment = ModernMetadataAlignment.LEFT,
    onPersistentContentSizeChanged: (IntSize) -> Unit = {},
    hidePersistentContent: Boolean = false,
    onOpenAlbumClick: (() -> Unit)? = null,
    onOpenArtistClick: (() -> Unit)? = null,
    expandedContentAlpha: Float = 1f,
    visibility: DefaultMorphMetadataVisibility = DefaultMorphMetadataVisibility(),
    showAlbum: Boolean = true,
    refreshPersistentSizeOnPlacement: Boolean = false,
    metadataAppearance: ModernMetadataAppearance = ModernMetadataAppearance()
) {
    if (!visibility.hasDestination && !showAlbum) return
    val textStyles = resolveModernMetadataTextStyles(MaterialTheme.typography, metadataAppearance)
    val spacing = metadataAppearance.spacing
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (alignment == ModernMetadataAlignment.CENTER) {
            Alignment.CenterHorizontally
        } else {
            Alignment.Start
        }
    ) {
        if (visibility.hasDestination) Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (refreshPersistentSizeOnPlacement) {
                    // A host boundary can invalidate the cached size without resizing this group.
                    Modifier.onGloballyPositioned { onPersistentContentSizeChanged(it.size) }
                } else Modifier.onSizeChanged(onPersistentContentSizeChanged))
                .hiddenFromDefaultMorph(hidePersistentContent)
        ) {
            if (visibility.title) Text(
                text = currentSong.title.ifBlank { stringResource(R.string.player_unknown_title) },
                style = textStyles.title,
                color = style.contentColor,
                maxLines = 2,
                textAlign = alignment.textAlign(),
                modifier = Modifier.fillMaxWidth()
            )

            if (visibility.title && visibility.artist) {
                Spacer(modifier = Modifier.height(spacing.titleArtistGapDp.dp))
            }

            if (visibility.artist) Text(
                text = currentSong.artist.ifBlank { stringResource(R.string.player_unknown_artist) },
                style = textStyles.artist,
                color = metadataAppearance.secondaryEmphasis.resolveColor(style.secondaryContentColor, style.contentColor),
                maxLines = 1,
                textAlign = alignment.textAlign(),
                modifier = Modifier
                    .align(if (alignment == ModernMetadataAlignment.CENTER) {
                        Alignment.CenterHorizontally
                    } else {
                        Alignment.Start
                    })
                    .artistNavigationClick(onOpenArtistClick.takeUnless { hidePersistentContent })
            )
        }

        if (showAlbum && visibility.hasDestination) Spacer(modifier = Modifier.height(spacing.albumGapDp.dp))

        if (showAlbum) Text(
            text = currentSong.album.ifBlank { stringResource(R.string.player_unknown_album) },
            style = textStyles.album,
            color = metadataAppearance.secondaryEmphasis.resolveColor(style.tertiaryContentColor, style.contentColor),
            maxLines = 1,
            textAlign = alignment.textAlign(),
            modifier = Modifier
                .graphicsLayer { alpha = expandedContentAlpha }
                .then(
                    if (onOpenAlbumClick != null) {
                        Modifier.clickable(
                            role = Role.Button,
            onClickLabel = stringResource(R.string.player_open_current_album),
                            onClick = onOpenAlbumClick
                        )
                    } else Modifier
                )
        )
    }
}

private fun ModernMetadataAlignment.textAlign(): TextAlign = when (this) {
    ModernMetadataAlignment.LEFT -> TextAlign.Start
    ModernMetadataAlignment.CENTER -> TextAlign.Center
}

internal fun resolveStableMetadataDestination(
    anchorBounds: Rect?,
    persistentContentSize: IntSize
): Rect? {
    if (!anchorBounds.isValidMorphRect() ||
        persistentContentSize.width <= 0 ||
        persistentContentSize.height <= 0
    ) {
        return null
    }

    return Rect(
        left = anchorBounds!!.left,
        top = anchorBounds.top,
        right = anchorBounds.left + persistentContentSize.width,
        bottom = anchorBounds.top + persistentContentSize.height
    )
}

/** Scroll viewports clip boundsInRoot; morph destinations need the whole element, even offscreen.
 * These remain root pixels and undergo the existing single host-local conversion as a snapshot.
 */
internal fun LayoutCoordinates.defaultPlayerDestinationBounds(unclipped: Boolean): Rect =
    if (unclipped) findRootCoordinates().localBoundingBoxOf(this, clipBounds = false)
    else boundsInRoot()

