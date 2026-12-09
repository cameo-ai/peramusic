package io.github.rsgarrido.sazanami.ui.settings.editor

import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.data.preferences.StoredDefaultPlayerPresets
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutConfiguration
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.BuiltIn
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerRegion
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSectionRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerVisibilityRule
import io.github.rsgarrido.sazanami.ui.player.modern.DEFAULT_MODERN_SOLID_COLOR_ARGB
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPreset
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetResult
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetState
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearancePreset
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkBorderColorMode
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkBorderThickness
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkCornerRounding
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkShape
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkPresentation
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveArtworkCoverage
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveArtworkFade
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveTrackDetailsPlacement
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBlurStrength
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernDimmingStrength
import io.github.rsgarrido.sazanami.ui.player.modern.ModernGradientDirection
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataAlignment
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataSpacing
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSecondaryMetadataEmphasis
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTitleWeight
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformDensity
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlayerEditorDraftTest {
    private val id = User("editor-test")
    private val builtIn = BuiltIn(DefaultPlayerBuiltInPreset.DEFAULT)
    private val epoch = 5L
    private val layout = DefaultPlayerLayoutRequest(
        sections = listOf(DefaultPlayerSectionRequest("progress"), DefaultPlayerSectionRequest("artwork", "artwork_trailing")),
        hiddenElementIds = listOf("artist")
    )
    private val catalog = DefaultPlayerPresetState.empty().create(
        id.id, "Evening", ModernAppearancePreset.COLORFUL.appearance(), layout
    ).state()
    private val saved = catalog.customPresets.single()

    @Test fun customDraftCapturesCompleteSnapshotWithoutSelectingOrEditingItsSource() {
        val draft = open()
        assertEquals(id, draft.sourceId)
        assertEquals(epoch, draft.replacementEpoch)
        assertEquals(saved.configuration, draft.original)
        assertEquals(DefaultPlayerSection.PROGRESS, draft.working.layout.sections.first().section)
        assertTrue(draft.canApply)
        assertFalse(draft.isDirty)
        val changed = draft.editAppearance { it.copy(artwork = it.artwork.copy(shape = ModernArtworkShape.SQUARE)) }
            .replaceLayout(layout.copy(hiddenElementIds = listOf("title", "seek_bar")))
        assertTrue(changed.isDirty)
        assertSame(saved.configuration, changed.original)
        assertEquals(ModernArtworkShape.SQUARE, changed.working.appearance.artwork.shape)
        assertEquals(setOf(DefaultPlayerElement.TITLE), changed.working.layout.hiddenElements)
        assertEquals(builtIn, catalog.selectedIdentity)
        assertSame(saved, catalog.resolve(id))
        assertEquals(DefaultPlayerRegion.ARTWORK_TRAILING,
            changed.working.layout.sections.single { it.section == DefaultPlayerSection.ARTWORK }.region)
    }

    @Test fun builtInDraftUsesAuthoritativeSnapshotAndCannotApplyToSource() {
        val source = catalog.resolve(builtIn) as DefaultPlayerPreset.BuiltIn
        val draft = DefaultPlayerEditorDraft.open(source, "Default", epoch)
        assertSame(source.configuration, draft.original)
        assertFalse(draft.canApply)
        assertEquals(DefaultPlayerEditorTargetStatus.Ready, draft.targetStatus(storage()))
        assertTrue(draft.replaceLayout(layout).isDirty)
        assertEquals(listOf(saved), catalog.customPresets)
    }

    @Test fun normalizedNoOpsAndRestoringOriginalValuesDoNotLeaveDirtyState() {
        val draft = open()
        assertSame(draft, draft.replaceLayout(draft.working.layout.toRequest().copy(
            hiddenElementIds = listOf("artist", "seek_bar", "artist", "future_id")
        )))
        val equivalentColor = draft.working.appearance.background.solidColorArgb and 0x00FFFFFFL
        assertSame(draft, draft.editAppearance {
            it.copy(background = it.background.copy(solidColorArgb = equivalentColor))
        })
        assertSame(draft, draft.replaceLayout(layout.copy(schemaVersion = 200)))
        val edited = draft.resetAppearance().resetLayout()
        assertEquals(ModernPlayerAppearance.Default, edited.working.appearance)
        assertEquals(DefaultPlayerLayoutConfiguration.legacyEquivalent().sections, edited.working.layout.sections)
        assertEquals(draft.working.layout.hiddenElements, edited.working.layout.hiddenElements)
        assertTrue(edited.isDirty)
        val restored = edited.editAppearance { draft.original.appearance }.replaceLayout(draft.original.layout.toRequest())
        assertFalse(restored.isDirty)
        assertFalse(edited.restoreOriginal().isDirty)
        assertSame(saved.configuration.layout, draft.resetAppearance().working.layout)
        assertSame(saved.configuration.appearance, draft.resetLayout().working.appearance)
    }

    @Test fun sequentialAppearanceEditsPreserveEarlierFieldsAndStructuralIntent() {
        val draft = open()
        val structural = draft.moveSection(DefaultPlayerSection.ARTWORK, -1)
            .setArtworkPlacement(DefaultPlayerRegion.ARTWORK_LEADING)
            .setElementVisible(DefaultPlayerElement.ARTWORK, false)
        val edited = structural
            .editAppearance { it.copy(artwork = it.artwork.copy(shape = ModernArtworkShape.SQUARE)) }
            .editAppearance { it.copy(artwork = it.artwork.copy(size = ModernArtworkSize.LARGE)) }
            .editAppearance { it.copy(controls = it.controls.copy(style = ModernControlStyle.OUTLINE)) }
            .editAppearance { it.copy(layout = it.layout.copy(metadataAlignment = ModernMetadataAlignment.LEFT)) }

        val initial = draft.original.appearance
        assertEquals(initial.copy(
            artwork = initial.artwork.copy(shape = ModernArtworkShape.SQUARE, size = ModernArtworkSize.LARGE),
            controls = initial.controls.copy(style = ModernControlStyle.OUTLINE),
            layout = initial.layout.copy(metadataAlignment = ModernMetadataAlignment.LEFT)
        ), edited.working.appearance)
        assertSame(structural.working.layout, edited.working.layout)
        assertFalse(edited.working.isVisible(DefaultPlayerElement.ARTWORK))
        val visibleAgain = edited.setElementVisible(DefaultPlayerElement.ARTWORK, true)
        assertEquals(edited.working.appearance, visibleAgain.working.appearance)
        assertSame(draft.original, edited.original)
        assertEquals(draft.sourceId, edited.sourceId)
        assertEquals(draft.replacementEpoch, edited.replacementEpoch)
        assertSame(saved, catalog.resolve(id))
    }

    @Test fun statusBarIsAnAppearanceEditWithScopedResetAndCopyBehavior() {
        for (recipe in ModernAppearancePreset.entries) assertTrue(recipe.appearance().showStatusBar)
        val original = open()
        val hidden = original.editAppearance {
            it.copy(showStatusBar = false,
                background = it.background.copy(solidColorArgb = it.background.solidColorArgb and 0x00FFFFFFL))
        }
        assertTrue(hidden.isDirty)
        assertFalse(hidden.working.appearance.showStatusBar)
        assertEquals(original.working.appearance.copy(showStatusBar = false), hidden.working.appearance)
        assertTrue(hidden.original.appearance.showStatusBar)
        assertSame(original.working.layout, hidden.working.layout)
        assertFalse(hidden.resetLayout().working.appearance.showStatusBar)
        assertFalse(hidden.resetVisibility().working.appearance.showStatusBar)
        assertTrue(hidden.resetAppearance().working.appearance.showStatusBar)
        assertFalse(hidden.editAppearance { it.copy(showStatusBar = true) }.isDirty)
    }

    @Test fun typographyEditsAreIndependentAndOnlyAppearanceResetRestoresThem() {
        val defaults = ModernMetadataAppearance()
        for (recipe in ModernAppearancePreset.entries) assertEquals(defaults, recipe.appearance().metadata)
        val draft = open()
        val changed = draft
            .editAppearance { it.copy(showStatusBar = false, metadata = it.metadata.copy(size = ModernMetadataSize.LARGE)) }
            .editAppearance { it.copy(metadata = it.metadata.copy(titleWeight = ModernTitleWeight.REGULAR)) }
            .editAppearance { it.copy(metadata = it.metadata.copy(secondaryEmphasis = ModernSecondaryMetadataEmphasis.SUBTLE)) }
            .editAppearance { it.copy(metadata = it.metadata.copy(spacing = ModernMetadataSpacing.SPACIOUS)) }
        val typography = ModernMetadataAppearance(ModernMetadataSize.LARGE, ModernTitleWeight.REGULAR,
            ModernSecondaryMetadataEmphasis.SUBTLE, ModernMetadataSpacing.SPACIOUS)
        val expected = draft.original.appearance.copy(showStatusBar = false, metadata = typography)
        assertTrue(changed.isDirty)
        assertEquals(expected, changed.working.appearance)
        assertEquals(defaults, changed.original.appearance.metadata)
        assertEquals(expected, changed.resetLayout().working.appearance)
        assertEquals(typography, changed.resetVisibility().working.appearance.metadata)
        assertFalse(changed.resetVisibility().working.appearance.showStatusBar)
        assertEquals(defaults, changed.resetAppearance().working.appearance.metadata)
        assertTrue(changed.resetAppearance().working.appearance.showStatusBar)
        assertFalse(changed.restoreOriginal().isDirty)
    }

    @Test fun switchingBackgroundAndSeekbarStylesKeepsTheirInactiveValues() {
        val configured = open()
            .editAppearance { it.copy(background = it.background.copy(style = ModernBackgroundStyle.SOLID_COLOR)) }
            .editAppearance { it.copy(background = it.background.copy(solidColorArgb = 0xFF314B60L)) }
            .editAppearance { it.copy(background = it.background.copy(style = ModernBackgroundStyle.DETAILED_ARTWORK)) }
            .editAppearance { it.copy(background = it.background.copy(blurStrength = ModernBlurStrength.HIGH)) }
            .editAppearance { it.copy(background = it.background.copy(dimmingStrength = ModernDimmingStrength.LOW)) }
            .editAppearance { it.copy(seekbar = it.seekbar.copy(waveformSize = ModernWaveformSize.TALL)) }
            .editAppearance { it.copy(seekbar = it.seekbar.copy(waveformDensity = ModernWaveformDensity.SPARSE)) }

        val inactive = configured
            .editAppearance { it.copy(background = it.background.copy(style = ModernBackgroundStyle.PURE_BLACK)) }
            .editAppearance { it.copy(seekbar = it.seekbar.copy(style = ModernSeekbarStyle.CLASSIC_BAR)) }
        val appearance = inactive.working.appearance
        assertEquals(0xFF314B60L, appearance.background.solidColorArgb)
        assertEquals(ModernBlurStrength.HIGH, appearance.background.blurStrength)
        assertEquals(ModernDimmingStrength.LOW, appearance.background.dimmingStrength)
        assertEquals(ModernWaveformSize.TALL, appearance.seekbar.waveformSize)
        assertEquals(ModernWaveformDensity.SPARSE, appearance.seekbar.waveformDensity)

        val backToActive = inactive
            .editAppearance { it.copy(background = it.background.copy(style = ModernBackgroundStyle.DETAILED_ARTWORK)) }
            .editAppearance { it.copy(seekbar = it.seekbar.copy(style = ModernSeekbarStyle.CONTINUOUS_WAVEFORM)) }
        assertEquals(configured.working, backToActive.working)
    }

    @Test fun solidColorEditsCompareSanitizedValuesForDirtyState() {
        val draft = open()
        val edited = draft.editAppearance { it.copy(background = it.background.copy(solidColorArgb = 0x40112233L)) }
        assertEquals(0xFF112233L, edited.working.appearance.background.solidColorArgb)
        assertTrue(edited.isDirty)
        val sameColor = edited.editAppearance { it.copy(background = it.background.copy(solidColorArgb = 0x112233L)) }
        assertSame(edited, sameColor)

        val restored = edited.editAppearance { it.copy(background = it.background.copy(solidColorArgb = 0x100000000L)) }
        assertEquals(DEFAULT_MODERN_SOLID_COLOR_ARGB, restored.working.appearance.background.solidColorArgb)
        assertFalse(restored.isDirty)
        assertSame(draft.working.layout, restored.working.layout)
    }

    @Test fun artworkAndGradientDraftValuesSurviveInactiveModesAndScopedResets() {
        val opened = open()
        fun swap(draft: DefaultPlayerEditorDraft) = draft.editAppearance {
            it.copy(background = it.background.copy(gradient = it.background.gradient.swapColors()))
        }
        assertFalse(swap(swap(opened)).isDirty)
        val equalColors = opened.editAppearance {
            it.copy(background = it.background.copy(gradient = it.background.gradient.copy(
                endColorArgb = it.background.gradient.startColorArgb
            )))
        }
        assertSame(equalColors, swap(equalColors))
        val decorated = opened.editAppearance {
            it.copy(
                artwork = it.artwork.copy(
                    cornerRounding = ModernArtworkCornerRounding.GENEROUS,
                    borderThickness = ModernArtworkBorderThickness.THICK,
                    borderColorMode = ModernArtworkBorderColorMode.CUSTOM,
                    borderColorArgb = 0x00010203L
                ),
                background = it.background.copy(style = ModernBackgroundStyle.CUSTOM_GRADIENT,
                    gradient = it.background.gradient.copy(direction = ModernGradientDirection.DOWN_LEFT))
            )
        }
        val inactive = decorated.editAppearance {
            it.copy(
                artwork = it.artwork.copy(
                    shape = ModernArtworkShape.SQUARE,
                    borderThickness = ModernArtworkBorderThickness.OFF
                ),
                background = it.background.copy(style = ModernBackgroundStyle.PURE_BLACK)
            )
        }
        val appearance = inactive.working.appearance
        assertEquals(0xFF010203L, appearance.artwork.borderColorArgb)
        assertEquals(ModernArtworkBorderColorMode.CUSTOM, appearance.artwork.borderColorMode)
        assertEquals(ModernArtworkCornerRounding.GENEROUS, appearance.artwork.cornerRounding)
        assertEquals(decorated.working.appearance.background.gradient, appearance.background.gradient)
        for (reset in listOf(inactive.resetLayout(), inactive.resetVisibility())) {
            assertEquals(appearance.artwork, reset.working.appearance.artwork)
            assertEquals(appearance.background, reset.working.appearance.background)
        }
        val reset = inactive.resetAppearance().working.appearance
        assertEquals(ModernPlayerAppearance.Default.artwork, reset.artwork)
        assertEquals(ModernPlayerAppearance.Default.background, reset.background)
    }

    @Test fun appearanceResetRestoresFactoryStylingWithoutResettingVisibilityOrEditTarget() {
        val draft = open()
        val edited = draft.moveSection(DefaultPlayerSection.ARTWORK, -1)
            .setArtworkPlacement(DefaultPlayerRegion.ARTWORK_LEADING)
            .setElementVisible(DefaultPlayerElement.ARTWORK, false)
            .setElementVisible(DefaultPlayerElement.AUDIO_QUALITY, false)
            .editAppearance { it.copy(artwork = it.artwork.copy(shape = ModernArtworkShape.SQUARE)) }
        val reset = edited.resetAppearance()
        val defaults = ModernPlayerAppearance.Default
        assertEquals(defaults.copy(layout = defaults.layout.copy(showAudioQualityBadge = false)), reset.working.appearance)
        assertSame(edited.working.layout, reset.working.layout)
        assertFalse(reset.working.isVisible(DefaultPlayerElement.ARTWORK))
        assertFalse(reset.working.isVisible(DefaultPlayerElement.AUDIO_QUALITY))
        assertTrue(reset.isDirty)
        assertSame(reset, reset.resetAppearance())
        assertSame(draft.original, reset.original)
        assertEquals(draft.sourceId, reset.sourceId)
        assertEquals(draft.sourceName, reset.sourceName)
        assertEquals(draft.replacementEpoch, reset.replacementEpoch)
        assertEquals(
            DefaultPlayerEditorTargetStatus.CatalogReplaced,
            reset.targetStatus(storage(replacementEpoch = epoch + 1))
        )
    }

    @Test fun factoryAppearanceResetLeavesDirtyStateUntilStructureIsAlsoRestored() {
        val preset = requireNotNull(catalog.resolve(builtIn))
        val draft = DefaultPlayerEditorDraft.open(preset, "Default", epoch)
        val structural = draft.setArtworkPlacement(DefaultPlayerRegion.ARTWORK_TRAILING)
        val combined = structural.editAppearance { it.copy(artwork = it.artwork.copy(shape = ModernArtworkShape.SQUARE)) }
        val reset = combined.resetAppearance()

        assertEquals(draft.original.appearance, reset.working.appearance)
        assertEquals(structural.working, reset.working)
        assertTrue(reset.isDirty)
        assertFalse(reset.resetLayout().isDirty)
    }

    @Test fun immersiveDraftLocksArtworkAndReordersAcrossItsDormantSlot() {
        val original = open()
        val draft = original.editAppearance { it.copy(artwork = it.artwork.copy(
            presentation = ModernArtworkPresentation.IMMERSIVE,
            immersiveCoverage = ModernImmersiveArtworkCoverage.EXTENDED,
            immersiveFade = ModernImmersiveArtworkFade.LONG,
            immersiveTrackDetailsPlacement = ModernImmersiveTrackDetailsPlacement.OVER_FADE
        )) }
        val savedPlacement = draft.working.layout.sections[1]
        assertTrue(draft.isDirty)
        assertEquals(original.working.layout, draft.working.layout)
        assertSame(draft, draft.moveSection(DefaultPlayerSection.ARTWORK, 1))
        assertSame(draft, draft.moveSection(DefaultPlayerSection.PROGRESS, -1))
        val moved = draft.moveSection(DefaultPlayerSection.PLAYBACK_CONTROLS, -3)
        assertEquals(savedPlacement, moved.working.layout.sections[1])
        assertEquals(DefaultPlayerSection.PLAYBACK_CONTROLS, moved.working.layout.sections.first().section)
        assertEquals(listOf(DefaultPlayerSection.ARTWORK, DefaultPlayerSection.PLAYBACK_CONTROLS),
            moved.working.editorSectionOrder().take(2).map { it.section })
        val hidden = moved.setElementVisible(DefaultPlayerElement.ARTWORK, false)
        assertSame(hidden, hidden.moveSection(DefaultPlayerSection.ARTWORK, -1))
        val traditional = hidden.editAppearance { it.copy(artwork = it.artwork.copy(
            presentation = ModernArtworkPresentation.TRADITIONAL
        )) }
        assertEquals(savedPlacement, traditional.working.editorSectionOrder()[1])
        assertEquals(ModernImmersiveArtworkFade.LONG, traditional.working.appearance.artwork.immersiveFade)
        assertEquals(ModernImmersiveTrackDetailsPlacement.OVER_FADE,
            traditional.working.appearance.artwork.immersiveTrackDetailsPlacement)
        assertEquals(draft.working.appearance.artwork, hidden.resetLayout().resetVisibility().working.appearance.artwork)
        assertEquals(ModernPlayerAppearance.Default.artwork, hidden.resetAppearance().working.appearance.artwork)
    }

    @Test fun movingASectionUsesItsIdentityAndKeepsTheCompleteNormalizedOrder() {
        val draft = open()
        val originalOrder = draft.working.layout.sections.map { it.section }
        assertSame(draft, draft.moveSection(DefaultPlayerSection.PROGRESS, -1))
        assertSame(draft, draft.moveSection(DefaultPlayerSection.PLAYBACK_CONTROLS, 1))
        assertSame(draft, draft.moveSection(DefaultPlayerSection.ARTWORK, 0))
        assertSame(draft, draft.moveSection(DefaultPlayerSection.ARTWORK, 5))

        val up = draft.moveSection(DefaultPlayerSection.ARTWORK, -1)
        assertEquals(listOf(DefaultPlayerSection.ARTWORK, DefaultPlayerSection.PROGRESS) + originalOrder.drop(2),
            up.working.layout.sections.map { it.section })
        val down = up.moveSection(DefaultPlayerSection.ARTWORK, 3)
        assertEquals(originalOrder.toMutableList().apply { add(3, removeAt(1)) },
            down.working.layout.sections.map { it.section })
        assertEquals(draft.working.layout.sections.associate { it.section to it.region },
            down.working.layout.sections.associate { it.section to it.region })
        assertEquals(draft.working.layout.hiddenElements, down.working.layout.hiddenElements)
        assertSame(draft.original.appearance, down.working.appearance)
        assertTrue(down.isDirty)

        val restored = down.moveSection(DefaultPlayerSection.ARTWORK, -2)
        assertEquals(draft.original, restored.working)
        assertFalse(restored.isDirty)
    }

    @Test fun optionalVisibilityAndArtworkPlacementPreserveTheOtherFieldsAndHiddenOrder() {
        val draft = open()
        assertSame(draft, draft.setArtworkPlacement(DefaultPlayerRegion.CONTENT))
        assertSame(draft, draft.setArtworkPlacement(DefaultPlayerRegion.LOWER_PROGRESS))
        for (element in DefaultPlayerElement.entries.filter { it.visibilityRule == DefaultPlayerVisibilityRule.REQUIRED }) {
            assertSame(draft, draft.setElementVisible(element, false))
            assertTrue(draft.working.isVisible(element))
        }

        val edited = draft.setElementVisible(DefaultPlayerElement.ARTWORK, false)
            .moveSection(DefaultPlayerSection.ARTWORK, 2)
            .setArtworkPlacement(DefaultPlayerRegion.ARTWORK_LEADING)
            .setElementVisible(DefaultPlayerElement.TITLE, false)
            .setElementVisible(DefaultPlayerElement.ELAPSED_TIME, false)
        assertEquals(setOf(DefaultPlayerElement.ARTWORK, DefaultPlayerElement.TITLE,
            DefaultPlayerElement.ARTIST, DefaultPlayerElement.ELAPSED_TIME), edited.working.layout.hiddenElements)
        assertTrue(edited.working.isVisible(DefaultPlayerElement.ALBUM))
        assertTrue(edited.working.isVisible(DefaultPlayerElement.TOTAL_TIME))
        assertTrue(edited.working.isVisible(DefaultPlayerElement.SEEK_BAR))
        assertEquals(DefaultPlayerSection.ARTWORK, edited.working.layout.sections[3].section)
        assertEquals(DefaultPlayerRegion.ARTWORK_LEADING, edited.working.layout.sections[3].region)
        assertSame(draft.original.appearance, edited.working.appearance)

        val shown = edited.setElementVisible(DefaultPlayerElement.ARTWORK, true)
        assertEquals(edited.working.layout.sections, shown.working.layout.sections)
        assertEquals(edited.working.layout.hiddenElements - DefaultPlayerElement.ARTWORK, shown.working.layout.hiddenElements)
        assertTrue(shown.working.isVisible(DefaultPlayerElement.ARTWORK))
        assertSame(shown, shown.setElementVisible(DefaultPlayerElement.ARTWORK, true))
    }

    @Test fun categoryResetsAreScopedAndBadgeVisibilityOnlyUpdatesAppearance() {
        val draft = open()
        val badgeOff = draft.setElementVisible(DefaultPlayerElement.AUDIO_QUALITY, false)
        assertSame(draft.working.layout, badgeOff.working.layout)
        assertEquals(draft.working.appearance.copy(layout = draft.working.appearance.layout.copy(showAudioQualityBadge = false)),
            badgeOff.working.appearance)
        assertFalse(badgeOff.working.isVisible(DefaultPlayerElement.AUDIO_QUALITY))
        assertTrue(badgeOff.setElementVisible(DefaultPlayerElement.AUDIO_QUALITY, true).working
            .isVisible(DefaultPlayerElement.AUDIO_QUALITY))

        val hidden = badgeOff.setElementVisible(DefaultPlayerElement.ARTWORK, false)
        val resetLayout = hidden.resetLayout()
        val defaults = DefaultPlayerLayoutConfiguration.legacyEquivalent()
        assertEquals(defaults.sections, resetLayout.working.layout.sections)
        assertEquals(hidden.working.layout.hiddenElements, resetLayout.working.layout.hiddenElements)
        assertSame(hidden.working.appearance, resetLayout.working.appearance)
        assertTrue(resetLayout.isDirty)

        val resetVisibility = hidden.resetVisibility()
        assertEquals(hidden.working.layout.sections, resetVisibility.working.layout.sections)
        assertEquals(defaults.hiddenElements, resetVisibility.working.layout.hiddenElements)
        assertEquals(hidden.working.appearance.copy(layout = hidden.working.appearance.layout.copy(
            showAudioQualityBadge = ModernPlayerAppearance.Default.layout.showAudioQualityBadge
        )), resetVisibility.working.appearance)
        assertTrue(resetVisibility.isDirty)
        assertFalse(resetVisibility.setElementVisible(DefaultPlayerElement.ARTIST, false).isDirty)
        for (reset in listOf(resetLayout, resetVisibility)) {
            assertSame(draft.original, reset.original)
            assertEquals(draft.sourceId, reset.sourceId)
            assertEquals(draft.replacementEpoch, reset.replacementEpoch)
        }
    }

    @Test fun validityComparesCapturedEpochAndConfigurationWhileAllowingRenameAndSelection() {
        val draft = open().resetLayout()
        val renamed = catalog.rename(id, "Renamed").state().select(id).state()
        assertEquals(DefaultPlayerEditorTargetStatus.Ready, draft.targetStatus(storage(renamed)))
        assertEquals("Renamed", draft.displayName(storage(renamed)))
        assertEquals(DefaultPlayerEditorTargetStatus.CatalogReplaced,
            draft.targetStatus(storage(renamed, replacementEpoch = epoch + 1)))
        assertEquals("Evening", draft.displayName(storage(renamed, replacementEpoch = epoch + 1)))
        val updated = catalog.update(id, ModernPlayerAppearance.Default, layout).state()
        assertEquals(DefaultPlayerEditorTargetStatus.SourceChanged, draft.targetStatus(storage(updated)))
        assertEquals(DefaultPlayerEditorTargetStatus.SourceMissing, draft.targetStatus(storage(catalog.delete(id).state())))
        assertEquals(DefaultPlayerEditorTargetStatus.StorageUnavailable, draft.targetStatus(null))
        assertEquals(DefaultPlayerEditorTargetStatus.StorageUnavailable,
            draft.targetStatus(DefaultPlayerPresetStorage.ReadOnly(DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY, catalog)))
        assertSame(saved.configuration, draft.original)
        assertTrue(draft.isDirty)
    }

    private fun open() = DefaultPlayerEditorDraft.open(saved, saved.name, epoch)

    private fun storage(state: DefaultPlayerPresetState = catalog, replacementEpoch: Long = epoch) =
        DefaultPlayerPresetStorage.Writable(StoredDefaultPlayerPresets(state), replacementEpoch = replacementEpoch)

    private fun DefaultPlayerPresetResult.state() = (this as DefaultPlayerPresetResult.Success).state
}
