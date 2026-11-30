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
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearancePreset
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPreset
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetResult
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetState
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkShape
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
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
