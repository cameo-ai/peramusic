package io.github.rsgarrido.sazanami.ui.player.modern

import androidx.compose.ui.unit.dp

import io.github.rsgarrido.sazanami.player.customization.DEFAULT_PLAYER_LAYOUT_SCHEMA_VERSION
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutConfiguration
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutProfile
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.BuiltIn
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerRegion
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSectionRequest
import io.github.rsgarrido.sazanami.player.customization.normalizeDefaultPlayerLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class DefaultPlayerPresetStateTest {
    private val default = BuiltIn(DefaultPlayerBuiltInPreset.DEFAULT)
    private val colorful = BuiltIn(DefaultPlayerBuiltInPreset.COLORFUL)
    private val first = User("user-1")
    private val second = User("user-2")
    private val missing = User("missing")
    private val baseAppearance = ModernPlayerAppearance.Default
    private val colorfulAppearance = ModernAppearancePreset.COLORFUL.appearance()
    private val legacyLayout = DefaultPlayerLayoutConfiguration.legacyEquivalent()
    private val unsupportedLayout = DefaultPlayerLayoutRequest(
        schemaVersion = DEFAULT_PLAYER_LAYOUT_SCHEMA_VERSION + 1
    )
    private val editedLayout = DefaultPlayerLayoutRequest(
        sections = listOf(
            DefaultPlayerSectionRequest("progress", "lower_progress"),
            DefaultPlayerSectionRequest("artwork", "artwork_trailing"),
            DefaultPlayerSectionRequest("progress"),
            DefaultPlayerSectionRequest("unknown_section")
        ),
        hiddenElementIds = listOf("artist", "seek_bar", "unknown_element")
    )

    @Test
    fun builtInsResolveTheirAuthoritativeRecipesAndRejectManagementChanges() {
        val state = DefaultPlayerPresetState.empty()
        assertEquals(default, state.selectedIdentity)
        assertTrue(state.customPresets.isEmpty())
        val recipes = mapOf(
            DefaultPlayerBuiltInPreset.DEFAULT to ModernAppearancePreset.DEFAULT,
            DefaultPlayerBuiltInPreset.ARTWORK_FOCUS to ModernAppearancePreset.ARTWORK_FOCUS,
            DefaultPlayerBuiltInPreset.MINIMAL to ModernAppearancePreset.MINIMAL,
            DefaultPlayerBuiltInPreset.COLORFUL to ModernAppearancePreset.COLORFUL
        )
        val immersive = BuiltIn(DefaultPlayerBuiltInPreset.IMMERSIVE)
        assertEquals(recipes.keys.map(::BuiltIn) + immersive, DefaultPlayerPresetState.builtInPresets.map { it.identity })
        for ((preset, recipe) in recipes) {
            val identity = BuiltIn(preset)
            val selected = state.select(identity).state().selectedPreset
            assertEquals(identity, selected.identity)
            assertEquals(DefaultPlayerConfigurationSnapshot(recipe.appearance(), legacyLayout), selected.configuration)
            assertSame(state.resolve(identity), selected)
            assertRejected(DefaultPlayerPresetError.IMMUTABLE_PRESET, state.delete(identity))
            assertRejected(DefaultPlayerPresetError.IMMUTABLE_PRESET, state.rename(identity, "New name"))
            assertRejected(DefaultPlayerPresetError.IMMUTABLE_PRESET,
                state.update(identity, baseAppearance, editedLayout, selectAfterSave = true))
        }
        val selected = state.select(immersive).state()
        val configuration = selected.selectedPreset.configuration
        assertEquals(legacyLayout, configuration.layout)
        assertEquals(ModernPlayerAppearance(
            artwork = ModernArtworkAppearance(
                presentation = ModernArtworkPresentation.IMMERSIVE,
                immersiveCoverage = ModernImmersiveArtworkCoverage.BALANCED,
                immersiveFade = ModernImmersiveArtworkFade.MEDIUM,
                immersiveTrackDetailsPlacement = ModernImmersiveTrackDetailsPlacement.BELOW_ARTWORK,
                fit = ModernArtworkFit.CROP
            ),
            background = ModernBackgroundAppearance(
                style = ModernBackgroundStyle.BLURRED_ARTWORK, blurStrength = ModernBlurStrength.MEDIUM,
                dimmingStrength = ModernDimmingStrength.MEDIUM
            ),
            seekbar = ModernSeekbarAppearance(
                style = ModernSeekbarStyle.WAVEFORM_GLOW, waveformSize = ModernWaveformSize.TALL,
                waveformDensity = ModernWaveformDensity.DETAILED, colorMode = ModernSeekbarColorMode.WHITE,
                durationDisplay = ModernDurationDisplay.TOTAL, timingSize = ModernTimingSize.STANDARD,
                timingPlacement = ModernTimingPlacement.BELOW
            ),
            controls = ModernControlAppearance(
                style = ModernControlStyle.CAPSULE, size = ModernControlSize.STANDARD,
                accent = ModernControlAccent.WHITE, emphasis = ModernPlayPauseEmphasis.STANDARD,
                distribution = ModernControlDistribution.STANDARD
            ),
            layout = ModernLayoutAppearance(
                metadataAlignment = ModernMetadataAlignment.CENTER, density = ModernLayoutDensity.BALANCED,
                showAudioQualityBadge = true
            ),
            metadata = ModernMetadataAppearance(
                size = ModernMetadataSize.STANDARD, titleWeight = ModernTitleWeight.BOLD,
                secondaryEmphasis = ModernSecondaryMetadataEmphasis.STANDARD, spacing = ModernMetadataSpacing.COMPACT
            ),
            showStatusBar = false
        ), configuration.appearance)
        assertEquals(configuration.appearance, configuration.appearance.normalizedColors())
        for ((width, height) in listOf(412.dp to 760.dp, 800.dp to 1200.dp)) {
            val layout = resolveDefaultPlayerLayout(width, height, DefaultPlayerInsets(top = 24.dp, bottom = 24.dp),
                appearance = configuration.appearance, layoutConfiguration = configuration.layout)
            assertEquals(DefaultPlayerArrangement.Vertical, layout.arrangement)
            assertFalse(layout.scrollVertical)
            assertEquals(0.dp, layout.immersiveTrackDetailsInset)
        }
        assertRejected(DefaultPlayerPresetError.IMMUTABLE_PRESET, selected.delete(immersive))
        assertRejected(DefaultPlayerPresetError.IMMUTABLE_PRESET, selected.rename(immersive, "New name"))
        assertRejected(DefaultPlayerPresetError.IMMUTABLE_PRESET,
            selected.update(immersive, baseAppearance, editedLayout, selectAfterSave = true))
        val copy = selected.duplicate(immersive, first.id, "Immersive copy", selectAfterSave = true).state()
        assertEquals(first, copy.selectedIdentity)
        assertEquals(configuration, copy.selectedPreset.configuration)
        assertEquals(default, state.selectedIdentity)
    }

    @Test fun selectingRevisedImmersiveFactoryKeepsPreviouslySavedCopiesIntact() {
        val priorRecipe = ModernPlayerAppearance(
            artwork = ModernArtworkAppearance(presentation = ModernArtworkPresentation.IMMERSIVE,
                immersiveTrackDetailsPlacement = ModernImmersiveTrackDetailsPlacement.OVER_FADE),
            controls = ModernControlAppearance(style = ModernControlStyle.CAPSULE,
                emphasis = ModernPlayPauseEmphasis.PROMINENT),
            showStatusBar = false
        )
        val saved = DefaultPlayerPresetState.empty().create(
            first.id, "Saved immersive", priorRecipe, selectAfterSave = true).state()
        val factory = saved.select(BuiltIn(DefaultPlayerBuiltInPreset.IMMERSIVE)).state()
        assertNotEquals(priorRecipe, factory.selectedPreset.configuration.appearance)
        assertEquals(saved.customPresets, factory.customPresets)
        assertEquals(priorRecipe, factory.select(first).state().selectedPreset.configuration.appearance)
    }

    @Test fun localizedImmersiveNamesAreReservedForNewWritesButExistingOwnersRemainUsable() {
        val appearance = colorfulAppearance
        val recovered = DefaultPlayerPresetState.recover(listOf(
            DefaultPlayerPresetCandidate(first, "Immersive", appearance, editedLayout),
            DefaultPlayerPresetCandidate(second, "INMERSIVO", baseAppearance, DefaultPlayerLayoutRequest())
        ), first)
        assertTrue(recovered.problems.isEmpty())
        val catalog = recovered.state
        assertEquals(first, catalog.selectedIdentity)
        assertEquals(listOf("Immersive", "INMERSIVO"), catalog.customPresets.map { it.name })
        assertEquals(appearance, catalog.selectedPreset.configuration.appearance)
        assertEquals(second, catalog.select(second).state().selectedIdentity)
        assertSame(catalog, catalog.rename(first, " Immersive ").state())
        assertEquals(baseAppearance, catalog.update(first, baseAppearance, editedLayout).state()
            .selectedPreset.configuration.appearance)
        for (name in listOf(" IMMERSIVE ", "inmersivo")) {
            assertRejected(DefaultPlayerPresetError.DUPLICATE_NAME, catalog.create("new", name, baseAppearance))
            assertRejected(DefaultPlayerPresetError.DUPLICATE_NAME, catalog.rename(first, name))
            assertRejected(DefaultPlayerPresetError.DUPLICATE_NAME, catalog.duplicate(first, "copy", name))
        }
        assertEquals("My cover", catalog.rename(first, "My cover").state().selectedPreset
            .let { (it as DefaultPlayerPreset.Custom).name })
    }

    @Test
    fun createAndSelectCommitsCompleteNormalizedIntentWithoutChangingTheDraftOrSource() {
        val original = DefaultPlayerPresetState.empty().select(colorful).state()
        val recipe = original.selectedPreset.configuration
        val draft = recipe.copy(appearance = recipe.appearance.copy(
            layout = recipe.appearance.layout.copy(showAudioQualityBadge = false)
        ))
        val saved = original.create(first.id, "  Night Drive  ", draft.appearance, editedLayout,
            selectAfterSave = true).state()

        assertEquals(colorful, original.selectedIdentity)
        assertSame(recipe, original.selectedPreset.configuration)
        assertTrue(original.customPresets.isEmpty())
        assertEquals(first, saved.selectedIdentity)
        assertSame(saved.customPresets.single(), saved.selectedPreset)
        assertEquals("Night Drive", saved.customPresets.single().name)
        val resolved = saved.selectedPreset.configuration
        assertEquals(draft.appearance, resolved.appearance)
        assertEquals(listOf(DefaultPlayerSection.PROGRESS, DefaultPlayerSection.ARTWORK,
            DefaultPlayerSection.METADATA, DefaultPlayerSection.UTILITY_ACTIONS,
            DefaultPlayerSection.PLAYBACK_CONTROLS), resolved.layout.sections.map { it.section })
        assertEquals(DefaultPlayerRegion.CONTENT, resolved.layout.sections.first().region)
        assertEquals(setOf(DefaultPlayerElement.ARTIST), resolved.layout.hiddenElements)
        assertTrue(resolved.isVisible(DefaultPlayerElement.SEEK_BAR))
        assertFalse(resolved.isVisible(DefaultPlayerElement.AUDIO_QUALITY))
        assertEquals(legacyLayout, draft.layout)
    }

    @Test
    fun invalidCreationReturnsSpecificErrorsAndPreservesTheSavedState() {
        val state = stateWithTwoPresets()
        assertRejected(DefaultPlayerPresetError.INVALID_IDENTIFIER,
            state.create(" untrimmed", "Other", baseAppearance, selectAfterSave = true))
        assertRejected(DefaultPlayerPresetError.DUPLICATE_IDENTIFIER,
            state.create(first.id, "Other", baseAppearance))
        assertRejected(DefaultPlayerPresetError.BLANK_NAME, state.create("other", " \n\t ", baseAppearance))
        assertRejected(DefaultPlayerPresetError.NAME_TOO_LONG, state.create("other", "x".repeat(41), baseAppearance))
        assertRejected(DefaultPlayerPresetError.DUPLICATE_NAME, state.create("other", " NIGHT ", baseAppearance))
        assertRejected(DefaultPlayerPresetError.UNSUPPORTED_LAYOUT_SCHEMA,
            state.create("other", "Other", baseAppearance, unsupportedLayout, selectAfterSave = true))
        assertEquals(default, state.selectedIdentity)
        assertEquals(listOf(first, second), state.customPresets.map { it.identity })
    }

    @Test
    fun selectionUsesOneIdentityAndPreservesEverySavedConfiguration() {
        val state = stateWithTwoPresets()
        val custom = state.select(second).state()
        assertEquals(second, custom.selectedIdentity)
        assertSame(state.customPresets[1], custom.selectedPreset)
        assertSame(custom, custom.select(second).state())
        val builtIn = custom.select(colorful).state()
        assertEquals(colorful, builtIn.selectedIdentity)
        assertEquals(state.customPresets, builtIn.customPresets)
        assertRejected(DefaultPlayerPresetError.UNKNOWN_PRESET, builtIn.select(missing))
        assertRejected(DefaultPlayerPresetError.UNKNOWN_PRESET,
            builtIn.select(DefaultPlayerPresetIdentity.MyPlayer))
        assertNull(builtIn.resolve(missing))
    }

    @Test
    fun updateAndSelectReplacesBothPartsInPlaceAndRejectionLeavesTheOriginalIntact() {
        val state = stateWithTwoPresets().select(second).state()
        val unchangedApply = state.update(first, baseAppearance, legacyLayout.toRequest(), selectAfterSave = true).state()
        assertEquals(first, unchangedApply.selectedIdentity)
        assertSame(state.customPresets[0], unchangedApply.selectedPreset)
        val update = state.update(first, colorfulAppearance, editedLayout, selectAfterSave = true).state()
        assertEquals(first, update.selectedIdentity)
        assertEquals(listOf(first, second), update.customPresets.map { it.identity })
        assertEquals("Night", update.customPresets.first().name)
        assertEquals(colorfulAppearance, update.selectedPreset.configuration.appearance)
        assertEquals(setOf(DefaultPlayerElement.ARTIST), update.selectedPreset.configuration.layout.hiddenElements)
        assertSame(state.customPresets[1], update.customPresets[1])
        assertSame(update, update.update(first, colorfulAppearance, editedLayout, selectAfterSave = true).state())
        assertRejected(DefaultPlayerPresetError.UNSUPPORTED_LAYOUT_SCHEMA,
            state.update(first, colorfulAppearance, unsupportedLayout, selectAfterSave = true))
        assertRejected(DefaultPlayerPresetError.UNKNOWN_PRESET,
            state.update(missing, colorfulAppearance, editedLayout, selectAfterSave = true))
        assertEquals(second, state.selectedIdentity)
        assertEquals(DefaultPlayerConfigurationSnapshot(baseAppearance, legacyLayout),
            state.resolve(first)?.configuration)
    }

    @Test
    fun renamePreservesContentAndOrderAndUsesLocaleIndependentComparison() {
        val state = stateWithTwoPresets().select(first).state()
        val oldLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertRejected(DefaultPlayerPresetError.DUPLICATE_NAME, state.rename(second, "  NIGHT  "))
            assertRejected(DefaultPlayerPresetError.BLANK_NAME, state.rename(first, "\u2003"))
            val caseOnly = state.rename(first, "  NIGHT  ").state()
            assertEquals("NIGHT", caseOnly.customPresets.first().name)
            assertSame(caseOnly, caseOnly.rename(first, " NIGHT ").state())
            val renamed = caseOnly.rename(first, "  夜  🌊  ").state()

            assertEquals("夜  🌊", renamed.customPresets.first().name)
            assertEquals(first, renamed.selectedIdentity)
            assertSame(state.selectedPreset.configuration, renamed.selectedPreset.configuration)
            assertEquals(listOf(first, second), renamed.customPresets.map { it.identity })
            assertSame(state.customPresets[1], renamed.customPresets[1])
            assertEquals(DefaultPlayerMorphStructure.from(state.selectedPreset.configuration),
                DefaultPlayerMorphStructure.from(renamed.selectedPreset.configuration))
        } finally {
            Locale.setDefault(oldLocale)
        }
    }

    @Test
    fun duplicatesFromBuiltInsAndCustomPresetsHaveIndependentIdentitiesAndEdits() {
        val initial = DefaultPlayerPresetState.empty().select(colorful).state()
        val fromRecipe = initial.duplicate(colorful, first.id, "Colorful copy").state()
        assertEquals(colorful, fromRecipe.selectedIdentity)
        assertEquals(initial.selectedPreset.configuration, fromRecipe.customPresets.single().configuration)

        val source = fromRecipe.update(first, colorfulAppearance, editedLayout).state()
        val withCopy = source.duplicate(first, second.id, "Another copy").state()
        assertEquals(listOf(first, second), withCopy.customPresets.map { it.identity })
        assertSame(source.customPresets.single(), withCopy.customPresets[0])
        val firstSelected = withCopy.select(first).state()
        val secondSelected = firstSelected.select(second).state()
        assertNotEquals(firstSelected.selectedIdentity, secondSelected.selectedIdentity)
        assertEquals(firstSelected.selectedPreset.configuration, secondSelected.selectedPreset.configuration)
        assertEquals(DefaultPlayerMorphStructure.from(firstSelected.selectedPreset.configuration),
            DefaultPlayerMorphStructure.from(secondSelected.selectedPreset.configuration))
        assertRejected(DefaultPlayerPresetError.DUPLICATE_NAME,
            withCopy.duplicate(first, "another-id", " COLORFUL COPY "))
        assertRejected(DefaultPlayerPresetError.DUPLICATE_IDENTIFIER,
            withCopy.duplicate(first, second.id, "New name"))
        assertRejected(DefaultPlayerPresetError.UNKNOWN_PRESET,
            withCopy.duplicate(missing, "another-id", "New name"))

        val customizedCopy = secondSelected.update(second, baseAppearance, legacyLayout.toRequest()).state()
        assertSame(withCopy.customPresets[0], customizedCopy.customPresets[0])
        assertEquals(DefaultPlayerConfigurationSnapshot(baseAppearance, legacyLayout),
            customizedCopy.selectedPreset.configuration)
        assertEquals(initial.selectedPreset.configuration, customizedCopy.resolve(colorful)?.configuration)
    }

    @Test
    fun copyingAndSelectingCommitsTheCompleteCopyInOneState() {
        val state = DefaultPlayerPresetState.empty()
            .create(first.id, "Source", colorfulAppearance, editedLayout).state()
        val copied = state.duplicate(first, second.id, "Copy", selectAfterSave = true).state()

        assertEquals(second, copied.selectedIdentity)
        assertEquals(state.resolve(first)?.configuration, copied.selectedPreset.configuration)
        assertSame(state.customPresets.single(), copied.customPresets.first())
        assertEquals(default, state.selectedIdentity)
        assertNull(state.resolve(second))
    }

    @Test
    fun editorApplyRequiresChangesAndPreservesNameUsingCanonicalBaselineEquality() {
        val state = DefaultPlayerPresetState.empty()
            .create(first.id, "Source", colorfulAppearance, editedLayout).state()
        val saved = checkNotNull(state.resolve(first)).configuration
        val reconstructed = saved.copy(layout = normalizeDefaultPlayerLayout(saved.layout.toRequest()).configuration)
        val renamed = state.rename(first, "Renamed").state()
        val clean = DefaultPlayerPresetEditorCommit(
            sourceId = first,
            original = reconstructed,
            replacementEpoch = 0L,
            working = reconstructed,
            operation = DefaultPlayerPresetEditorCommit.Operation.Apply
        )
        assertRejected(DefaultPlayerPresetError.NO_CHANGES, renamed.commitEditor(clean))
        val completeEdit = saved.copy(appearance = baseAppearance, layout = legacyLayout)
        val applied = renamed.commitEditor(clean.copy(working = completeEdit)).state()

        assertEquals(default, renamed.selectedIdentity)
        assertEquals(first, applied.selectedIdentity)
        assertEquals("Renamed", applied.customPresets.single().name)
        assertEquals(completeEdit, applied.selectedPreset.configuration)
        assertEquals(saved, renamed.resolve(first)?.configuration)
        assertRejected(DefaultPlayerPresetError.SOURCE_CHANGED, applied.commitEditor(clean))
        assertRejected(DefaultPlayerPresetError.UNKNOWN_PRESET, applied.delete(first).state().commitEditor(clean))
    }

    @Test
    fun editorSaveAsNewCreatesAndSelectsAnIndependentCompleteCopy() {
        val state = stateWithTwoPresets()
        val source = checkNotNull(state.resolve(colorful)).configuration
        val working = source.copy(
            appearance = baseAppearance,
            layout = normalizeDefaultPlayerLayout(editedLayout).configuration
        )
        val request = DefaultPlayerPresetEditorCommit(
            sourceId = colorful,
            original = source,
            replacementEpoch = 0L,
            working = working,
            operation = DefaultPlayerPresetEditorCommit.Operation.SaveAsNew(missing, "  Wave  ")
        )
        assertRejected(DefaultPlayerPresetError.IMMUTABLE_PRESET, state.commitEditor(
            request.copy(operation = DefaultPlayerPresetEditorCommit.Operation.Apply)
        ))
        assertRejected(DefaultPlayerPresetError.DUPLICATE_NAME, state.commitEditor(
            request.copy(operation = DefaultPlayerPresetEditorCommit.Operation.SaveAsNew(missing, " NIGHT "))
        ))
        val saved = state.commitEditor(request).state()
        assertEquals(missing, saved.selectedIdentity)
        assertEquals(working, saved.selectedPreset.configuration)
        assertEquals("Wave", saved.customPresets.last().name)
        assertEquals(state.customPresets, saved.customPresets.dropLast(1))
        assertSame(source, saved.resolve(colorful)?.configuration)
    }

    @Test
    fun deletionPreservesInactiveSelectionAndFallsBackToDefaultWhenDeletingTheActivePreset() {
        val state = stateWithTwoPresets().select(first).state()
        val inactiveRemoved = state.delete(second).state()
        assertSame(state.selectedPreset, inactiveRemoved.selectedPreset)
        assertEquals(listOf(first), inactiveRemoved.customPresets.map { it.identity })
        val activeRemoved = state.delete(first).state()
        assertEquals(default, activeRemoved.selectedIdentity)
        assertSame(state.customPresets[1], activeRemoved.customPresets.single())
        assertNull(activeRemoved.resolve(first))
        assertRejected(DefaultPlayerPresetError.UNKNOWN_PRESET, activeRemoved.delete(first))
        assertEquals(first, state.selectedIdentity)
    }

    @Test
    fun customCollectionPreservesInsertionOrderBeyondTwentyRecords() {
        val ids = (1..22).map { User("preset-$it") }
        val state = ids.fold(DefaultPlayerPresetState.empty()) { state, id ->
            state.create(id.id, "Mix ${id.id}", baseAppearance).state()
        }
        assertEquals(ids, state.customPresets.map { it.identity })
        assertEquals(default, state.selectedIdentity)
    }

    @Test
    fun recoveryKeepsAcceptedRowsAndReportsInvalidOrFallbackRecordsByInputIndex() {
        val customDefault = User("default")
        val requests = listOf(
            candidate(default, "Corrupt built-in"),
            candidate(User.fromIdOrNull(" invalid"), "Bad ID"),
            candidate(first, "   "),
            candidate(first, "  夜 Night  ", editedLayout),
            candidate(first, "Duplicate ID"),
            candidate(second, "夜 NIGHT"),
            candidate(second, "Backup", unsupportedLayout),
            candidate(customDefault, "Default"),
            candidate(missing, "x".repeat(41)),
            candidate(DefaultPlayerPresetIdentity.MyPlayer, "Legacy token")
        )
        val result = DefaultPlayerPresetState.recover(requests, second)
        assertEquals(result, DefaultPlayerPresetState.recover(requests, second))
        assertEquals(listOf(first, second, customDefault), result.state.customPresets.map { it.identity })
        assertEquals("夜 Night", result.state.customPresets[0].name)
        assertEquals(setOf(DefaultPlayerElement.ARTIST),
            result.state.customPresets[0].configuration.layout.hiddenElements)
        assertEquals(DefaultPlayerConfigurationSnapshot(colorfulAppearance, legacyLayout),
            result.state.selectedPreset.configuration)
        assertEquals(second, result.state.selectedIdentity)
        assertFalse(result.selectionFellBack)
        assertEquals(baseAppearance, result.state.resolve(default)?.configuration?.appearance)
        assertEquals(colorfulAppearance, result.state.resolve(customDefault)?.configuration?.appearance)
        assertEquals(listOf(
            problem(0, DefaultPlayerPresetError.IMMUTABLE_PRESET),
            problem(1, DefaultPlayerPresetError.INVALID_IDENTIFIER),
            problem(2, DefaultPlayerPresetError.BLANK_NAME),
            problem(4, DefaultPlayerPresetError.DUPLICATE_IDENTIFIER),
            problem(5, DefaultPlayerPresetError.DUPLICATE_NAME),
            problem(6, DefaultPlayerPresetError.UNSUPPORTED_LAYOUT_SCHEMA),
            problem(8, DefaultPlayerPresetError.NAME_TOO_LONG),
            problem(9, DefaultPlayerPresetError.INVALID_IDENTIFIER)
        ), result.problems)
        assertSame(unsupportedLayout, requests[6].layout)
    }

    @Test
    fun recoveryFallsBackOnlyWhenSelectionCannotResolve() {
        val records = listOf(candidate(first, " Night "))
        val missingSelection = DefaultPlayerPresetState.recover(records, missing)
        assertTrue(missingSelection.selectionFellBack)
        assertEquals(default, missingSelection.state.selectedIdentity)
        assertEquals(first, missingSelection.state.customPresets.single().identity)
        val empty = DefaultPlayerPresetState.recover(emptyList(), null)
        assertTrue(empty.selectionFellBack)
        assertTrue(empty.problems.isEmpty())
        assertEquals(DefaultPlayerPresetState.empty(), empty.state)
        val builtIn = DefaultPlayerPresetState.recover(emptyList(), colorful)
        assertFalse(builtIn.selectionFellBack)
        assertEquals(colorful, builtIn.state.selectedIdentity)
    }

    @Test
    fun resolutionUsesCanonicalLayoutAcrossProfilesAndDetachesFromEditableInputs() {
        val sections = editedLayout.sections.toMutableList()
        val hidden = editedLayout.hiddenElementIds.toMutableList()
        val state = DefaultPlayerPresetState.empty().create(first.id, "Night", baseAppearance,
            editedLayout.copy(sections = sections, hiddenElementIds = hidden), selectAfterSave = true).state()
        sections.clear()
        hidden.clear()
        val resolved = state.selectedPreset.configuration

        fun region(profile: DefaultPlayerLayoutProfile, section: DefaultPlayerSection) =
            resolved.sectionsFor(profile).single { it.section == section }.region

        assertEquals(DefaultPlayerSection.PROGRESS, resolved.layout.sections.first().section)
        assertEquals(DefaultPlayerRegion.CONTENT, region(DefaultPlayerLayoutProfile.VERTICAL, DefaultPlayerSection.ARTWORK))
        assertEquals(DefaultPlayerRegion.ARTWORK_TRAILING,
            region(DefaultPlayerLayoutProfile.BALANCED, DefaultPlayerSection.ARTWORK))
        assertEquals(DefaultPlayerRegion.LOWER_PROGRESS,
            region(DefaultPlayerLayoutProfile.WIDE_WAVEFORM, DefaultPlayerSection.PROGRESS))
        assertEquals(DefaultPlayerRegion.CONTENT, resolved.layout.sections.first().region)
        assertFalse(resolved.isVisible(DefaultPlayerElement.ARTIST))
        assertSame(resolved, state.selectedPreset.configuration)
    }

    @Test
    fun savingReusesExistingSolidColorSanitization() {
        val translucent = baseAppearance.copy(background = baseAppearance.background.copy(solidColorArgb = 0x12112233))
        val state = DefaultPlayerPresetState.empty().create(first.id, "Tint", translucent, selectAfterSave = true).state()
        assertEquals(0xFF112233L, state.selectedPreset.configuration.appearance.background.solidColorArgb)
        val invalid = translucent.copy(background = translucent.background.copy(solidColorArgb = -2L))
        val updated = state.update(first, invalid, legacyLayout.toRequest()).state()
        assertEquals(DEFAULT_MODERN_SOLID_COLOR_ARGB,
            updated.selectedPreset.configuration.appearance.background.solidColorArgb)
    }

    private fun stateWithTwoPresets(): DefaultPlayerPresetState = DefaultPlayerPresetState.empty()
        .create(first.id, "Night", baseAppearance).state()
        .create(second.id, "Day", colorfulAppearance).state()

    private fun candidate(
        identity: DefaultPlayerPresetIdentity?,
        name: String,
        layout: DefaultPlayerLayoutRequest = DefaultPlayerLayoutRequest()
    ) = DefaultPlayerPresetCandidate(identity, name, colorfulAppearance, layout)

    private fun problem(index: Int, reason: DefaultPlayerPresetError) =
        DefaultPlayerPresetRecovery.Problem(index, reason)

    private fun DefaultPlayerPresetResult.state(): DefaultPlayerPresetState {
        check(this is DefaultPlayerPresetResult.Success) { "Expected success, got $this" }
        return state
    }

    private fun assertRejected(reason: DefaultPlayerPresetError, result: DefaultPlayerPresetResult) {
        assertEquals(DefaultPlayerPresetResult.Rejected(reason), result)
    }
}
