package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerRegion
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection

/**
 * Shared foreground arrangement with opt-in planning. Slots supply visuals and, only in the live adapter,
 * endpoint modifiers/callbacks. This function owns no playback, carousel, repository, morph,
 * or live gesture coordinator. Its local scrolling is presentation state only.
 * [layout] is resolved geometry, never persisted customization intent.
 *
 * [runtimePlan] provides region ordering. Live slots derive visibility and measurement publishers
 * from the same applied configuration. Preview slots provide display-only inputs.
 * [afterUtilityActions] preserves the existing caller-provided extension; production leaves it empty.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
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
    afterUtilityActions: @Composable () -> Unit = {},
    runtimePlan: DefaultPlayerRuntimePlan? = null
) {
    val arrangement = layout?.arrangement ?: DefaultPlayerArrangement.Vertical
    require(runtimePlan == null || runtimePlan.arrangement == arrangement) {
        "Resolve the runtime plan from the selected arrangement"
    }
    val customFlow = runtimePlan.isCustomFlow(appearance)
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
            .then(if (layout != null) {
                Modifier.padding(layout.safePadding)
            } else {
                Modifier.windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout))
            })
            .padding(
                horizontal = ModernPlayerDefaults.ContentHorizontalPadding,
                vertical = ModernPlayerDefaults.ContentVerticalPadding
            )
    ) {
        if (runtimePlan != null && arrangement != DefaultPlayerArrangement.Vertical) {
            val resolved = requireNotNull(layout)
            val horizontalRegions: @Composable () -> Unit = {
                Row(
                    modifier = Modifier.fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (runtimePlan.hasArtwork) resolved.regionGap else 0.dp)
                ) {
                    // Row interprets the sequence in logical layout direction. Details keep their
                    // parent/key when artwork changes sides; artwork may move between parents.
                    listOf(DefaultPlayerRegion.ARTWORK_LEADING, DefaultPlayerRegion.CONTENT,
                        DefaultPlayerRegion.ARTWORK_TRAILING).forEach { region ->
                        key(region) {
                            if (region == DefaultPlayerRegion.CONTENT) {
                                Column(
                                    modifier = Modifier.width(resolved.detailsWidth).fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    DefaultPlayerSectionFlow(runtimePlan.sectionsIn(region), arrangement,
                                        appearance, flexibleGap, artwork, metadata, utilityActions, progress,
                                        controls, afterUtilityActions, controlsWidth = minOf(resolved.detailsWidth,
                                            (appearance.controls.size.primarySizeDp +
                                                4 * appearance.controls.size.modeContainerSizeDp + 96).dp))
                                }
                            } else if (!runtimePlan.isRegionEmpty(region)) {
                                key(DefaultPlayerSection.ARTWORK) { artwork() }
                            }
                        }
                    }
                }
            }
            if (arrangement == DefaultPlayerArrangement.Balanced) {
                Box(Modifier.align(Alignment.Center)) { horizontalRegions() }
            } else {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f)) { horizontalRegions() }
                    Spacer(Modifier.height(resolved.regionGap))
                    Column(Modifier.fillMaxWidth().height(resolved.progressRegionHeight)) {
                        // Wide's required progress is composed once, outside the upper flow.
                        DefaultPlayerSectionFlow(runtimePlan.sectionsIn(DefaultPlayerRegion.LOWER_PROGRESS),
                            arrangement, appearance, flexibleGap, artwork, metadata, utilityActions,
                            progress, controls, afterUtilityActions)
                    }
                }
            }
        } else when (arrangement) {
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
                        if (usesDefaultPlayerVerticalScroll(appearance, layout, runtimePlan)) {
                            Modifier.verticalScroll(scrollState)
                        } else Modifier
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (runtimePlan == null) {
                        // Unchanged production path, including measurement placeholders and flexible gaps.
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
                    } else {
                        DefaultPlayerSectionFlow(runtimePlan.sectionsIn(DefaultPlayerRegion.CONTENT), arrangement,
                            appearance, flexibleGap, artwork, metadata, utilityActions, progress, controls, afterUtilityActions)
                    }
                }
            }
        }
    }
}

internal fun DefaultPlayerRuntimePlan?.isCustomFlow(appearance: ModernPlayerAppearance): Boolean =
    this != null && this != DefaultPlayerRuntimePlan.from(
        DefaultPlayerConfigurationSnapshot.fromLegacy(appearance), arrangement
    )

/** Keep the scroll viewport and floating content clip in agreement. */
internal fun usesDefaultPlayerVerticalScroll(
    appearance: ModernPlayerAppearance,
    layout: DefaultPlayerLayout?,
    plan: DefaultPlayerRuntimePlan?
): Boolean = layout?.scrollVertical == true ||
    plan?.arrangement == DefaultPlayerArrangement.Vertical && plan.isCustomFlow(appearance)

/** One bounded dispatcher shared by Vertical, horizontal details and Wide's lower progress. */
@Composable
private fun ColumnScope.DefaultPlayerSectionFlow(
    sections: List<DefaultPlayerSection>,
    arrangement: DefaultPlayerArrangement,
    appearance: ModernPlayerAppearance,
    flexibleGap: @Composable ColumnScope.() -> Unit,
    artwork: @Composable () -> Unit,
    metadata: @Composable () -> Unit,
    utilityActions: @Composable () -> Unit,
    progress: @Composable () -> Unit,
    controls: @Composable () -> Unit,
    afterUtilityActions: @Composable () -> Unit,
    controlsWidth: Dp? = null
) {
    sections.forEachIndexed { index, section ->
        key(section) {
            if (index > 0) when (playerRegionGap(sections[index - 1], section, arrangement)) {
                VerticalPlayerGap.NONE -> Unit
                VerticalPlayerGap.UTILITY_PROGRESS -> flexibleGap()
                else -> Spacer(Modifier.height(playerSectionGapDp(sections[index - 1], section,
                    arrangement, appearance.layout.density)))
            }
            when (section) {
                DefaultPlayerSection.ARTWORK -> artwork()
                DefaultPlayerSection.METADATA -> metadata()
                DefaultPlayerSection.UTILITY_ACTIONS -> { utilityActions(); afterUtilityActions() }
                DefaultPlayerSection.PROGRESS -> progress()
                DefaultPlayerSection.PLAYBACK_CONTROLS -> {
                    if (controlsWidth == null) controls() else Box(Modifier.width(controlsWidth)) { controls() }
                }
            }
        }
    }
    if (sections.lastOrNull() == DefaultPlayerSection.PLAYBACK_CONTROLS) Spacer(Modifier.height(20.dp))
}

internal fun playerRegionGap(before: DefaultPlayerSection, after: DefaultPlayerSection,
    arrangement: DefaultPlayerArrangement): VerticalPlayerGap =
    if (arrangement == DefaultPlayerArrangement.WideWaveform &&
        before == DefaultPlayerSection.UTILITY_ACTIONS && after == DefaultPlayerSection.PLAYBACK_CONTROLS) {
        VerticalPlayerGap.UTILITY_PROGRESS
    } else verticalPlayerGap(before, after)

/** Minimum rendered adjacency, also used by the plan-aware sizing budget. */
internal fun playerSectionGapDp(before: DefaultPlayerSection, after: DefaultPlayerSection,
    arrangement: DefaultPlayerArrangement, density: ModernLayoutDensity): Dp =
    when (playerRegionGap(before, after, arrangement)) {
        VerticalPlayerGap.NONE -> 0.dp
        VerticalPlayerGap.ARTWORK_METADATA -> 24.dp
        VerticalPlayerGap.PROGRESS_CONTROLS -> 18.dp
        VerticalPlayerGap.UTILITY_PROGRESS, VerticalPlayerGap.STANDARD ->
            if (density == ModernLayoutDensity.COMPACT) 16.dp else density.minimumFlexibleGapDp.dp
    }

/** Semantic adjacency only; physical values reuse the legacy renderer's spacing above. */
internal enum class VerticalPlayerGap { NONE, ARTWORK_METADATA, UTILITY_PROGRESS, PROGRESS_CONTROLS, STANDARD }

internal fun verticalPlayerGap(before: DefaultPlayerSection, after: DefaultPlayerSection): VerticalPlayerGap =
    when (before to after) {
        DefaultPlayerSection.ARTWORK to DefaultPlayerSection.METADATA -> VerticalPlayerGap.ARTWORK_METADATA
        DefaultPlayerSection.METADATA to DefaultPlayerSection.UTILITY_ACTIONS -> VerticalPlayerGap.NONE
        DefaultPlayerSection.UTILITY_ACTIONS to DefaultPlayerSection.PROGRESS -> VerticalPlayerGap.UTILITY_PROGRESS
        DefaultPlayerSection.PROGRESS to DefaultPlayerSection.PLAYBACK_CONTROLS -> VerticalPlayerGap.PROGRESS_CONTROLS
        else -> VerticalPlayerGap.STANDARD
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
