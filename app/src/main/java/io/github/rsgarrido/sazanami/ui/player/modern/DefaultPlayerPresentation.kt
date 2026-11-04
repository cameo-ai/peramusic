package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Shared legacy foreground arrangement. Slots supply visuals and, only in the live adapter,
 * endpoint modifiers/callbacks. This function owns no playback, carousel, repository, morph,
 * or live gesture coordinator. Its local scrolling is presentation state only.
 * [layout] is resolved geometry, never persisted customization intent.
 *
 * Keep the existing section order until structural customization is integrated in a later session.
 * [afterUtilityActions] preserves the existing caller-provided extension; production leaves it empty.
 */
@Composable
internal fun DefaultPlayerPresentation(
    appearance: ModernPlayerAppearance,
    layout: DefaultPlayerLayout?,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    artwork: @Composable () -> Unit,
    metadata: @Composable () -> Unit,
    utilityActions: @Composable () -> Unit,
    progress: @Composable () -> Unit,
    controls: @Composable () -> Unit,
    afterUtilityActions: @Composable () -> Unit = {}
) {
    val arrangement = layout?.arrangement ?: DefaultPlayerArrangement.Vertical
    val flexibleGap: @Composable ColumnScope.() -> Unit = {
        when (appearance.layout.density) {
            ModernLayoutDensity.COMPACT -> Spacer(modifier = Modifier.height(16.dp))
            ModernLayoutDensity.BALANCED -> Spacer(
                modifier = Modifier.weight(1f, fill = false).heightIn(min = 18.dp, max = 72.dp)
            )
            ModernLayoutDensity.RELAXED -> Spacer(
                modifier = Modifier.weight(1f).heightIn(min = 24.dp)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(modifier)
            .then(if (arrangement != DefaultPlayerArrangement.Vertical || layout?.scrollVertical == true) {
                Modifier.padding(requireNotNull(layout).safePadding)
            } else {
                Modifier.statusBarsPadding().navigationBarsPadding()
            })
            .padding(
                horizontal = ModernPlayerDefaults.ContentHorizontalPadding,
                vertical = ModernPlayerDefaults.ContentVerticalPadding
            )
    ) {
        when (arrangement) {
            DefaultPlayerArrangement.Balanced -> {
                val resolved = requireNotNull(layout)
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(resolved.regionGap)
                ) {
                    artwork()
                    Column(
                        modifier = Modifier.width(resolved.detailsWidth).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        metadata()
                        utilityActions()
                        afterUtilityActions()
                        flexibleGap()
                        progress()
                        Spacer(Modifier.height(18.dp))
                        Box(Modifier.width(minOf(resolved.detailsWidth,
                            (appearance.controls.size.primarySizeDp +
                                4 * appearance.controls.size.modeContainerSizeDp + 96).dp))) {
                            controls()
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
            DefaultPlayerArrangement.WideWaveform -> {
                val resolved = requireNotNull(layout)
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(resolved.regionGap)
                    ) {
                        artwork()
                        Column(
                            modifier = Modifier.width(resolved.detailsWidth).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            metadata()
                            utilityActions()
                            afterUtilityActions()
                            flexibleGap()
                            Box(Modifier.width(minOf(resolved.detailsWidth,
                                (appearance.controls.size.primarySizeDp +
                                    4 * appearance.controls.size.modeContainerSizeDp + 96).dp))) {
                                controls()
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                    Spacer(Modifier.height(resolved.regionGap))
                    Box(Modifier.fillMaxWidth().height(resolved.progressRegionHeight)) {
                        progress()
                    }
                }
            }
            DefaultPlayerArrangement.Vertical -> {
                Column(
                    modifier = Modifier.fillMaxSize().then(
                        if (layout?.scrollVertical == true) Modifier.verticalScroll(scrollState) else Modifier
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    artwork()
                    Spacer(Modifier.height(24.dp))
                    metadata()
                    utilityActions()
                    afterUtilityActions()
                    flexibleGap()
                    progress()
                    Spacer(Modifier.height(18.dp))
                    controls()
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

/** Visual utility row. Eligibility and application actions are supplied by the live caller. */
@Composable
internal fun ModernPlayerUtilityActions(
    onOpenMoreClick: (() -> Unit)?,
    onOpenQueueClick: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier.fillMaxWidth(),
    moreEnabled: Boolean = true,
    queueEnabled: Boolean = true
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.End) {
        if (onOpenMoreClick != null) {
            ModernMoreButton(onClick = onOpenMoreClick, enabled = moreEnabled, tint = tint)
        }
        ModernQueueHubButton(onClick = onOpenQueueClick, enabled = queueEnabled, tint = tint)
    }
}
