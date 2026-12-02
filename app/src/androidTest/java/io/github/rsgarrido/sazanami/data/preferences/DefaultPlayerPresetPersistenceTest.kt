package io.github.rsgarrido.sazanami.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.rsgarrido.sazanami.data.FavoritesRepository
import io.github.rsgarrido.sazanami.data.ListeningHistoryRepository
import io.github.rsgarrido.sazanami.data.PlaylistsRepository
import io.github.rsgarrido.sazanami.data.backup.AppBackup
import io.github.rsgarrido.sazanami.data.backup.AppBackupJson
import io.github.rsgarrido.sazanami.data.backup.BackupDefaultPlayerPresets
import io.github.rsgarrido.sazanami.data.backup.BackupListeningHistoryV2
import io.github.rsgarrido.sazanami.data.backup.BackupPreferences
import io.github.rsgarrido.sazanami.data.backup.BackupRepository
import io.github.rsgarrido.sazanami.data.local.AppDatabase
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerLayoutRequest
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.BuiltIn
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.player.customization.normalizeDefaultPlayerLayout
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerConfigurationSnapshot
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetEditorCommit
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetEditorCommit.Operation
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetError
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetState
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearanceChoice
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearancePreset
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkBorderColorMode
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkBorderThickness
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkCornerRounding
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkPresentation
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveArtworkCoverage
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveArtworkFade
import io.github.rsgarrido.sazanami.ui.player.modern.ModernImmersiveTrackDetailsPlacement
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlDistribution
import io.github.rsgarrido.sazanami.ui.player.modern.ModernDurationDisplay
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayPauseEmphasis
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTimingPlacement
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTimingSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformDensity
import io.github.rsgarrido.sazanami.ui.player.modern.ModernCustomGradientAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernGradientDirection
import io.github.rsgarrido.sazanami.ui.player.modern.ModernLandscapeLayout
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataSpacing
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSecondaryMetadataEmphasis
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTitleWeight
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarStyle
import io.github.rsgarrido.sazanami.ui.state.committedDefaultPlayerConfiguration
import io.github.rsgarrido.sazanami.viewmodel.DefaultPlayerPresetAuthority
import io.github.rsgarrido.sazanami.widget.WidgetAppearanceMode
import io.github.rsgarrido.sazanami.widget.resolveWidgetAppearance
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class DefaultPlayerPresetPersistenceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var preferencesFile: File
    private lateinit var job: Job
    private lateinit var store: DataStore<Preferences>
    private lateinit var preferences: AppPreferencesRepository
    private val presets get() = preferences.defaultPlayerPresets
    private val default = BuiltIn(DefaultPlayerBuiltInPreset.DEFAULT)
    private val colorful = BuiltIn(DefaultPlayerBuiltInPreset.COLORFUL)
    private val migrated = User("legacy-my-player")
    private val minimal = ModernAppearancePreset.MINIMAL.appearance()
    private val layout = DefaultPlayerLayoutRequest(hiddenElementIds = listOf("artwork", "artist"))

    @Before fun open() {
        preferencesFile = context.preferencesDataStoreFile("preset_test_${System.nanoTime()}.preferences_pb")
        openStore()
    }

    @After fun close() = runBlocking {
        job.cancelAndJoin()
        check(!preferencesFile.exists() || preferencesFile.delete())
    }

    @Test fun managementTransactionsPreserveConcurrentCreationsAndPersistAcrossReopening() = runBlocking {
        val fresh = launchAuthority().awaitWritable().catalog.state
        assertEquals(default, fresh.selectedIdentity)
        assertTrue(fresh.customPresets.isEmpty())
        val first = async(Dispatchers.IO) { presets.create("one", "One", minimal, layout, selectAfterSave = true) }
        val second = async(Dispatchers.IO) { presets.create("two", "Two", minimal, DefaultPlayerLayoutRequest()) }
        assertSuccess(first.await())
        assertSuccess(second.await())
        val initial = readCatalog().state
        assertEquals(setOf(User("one"), User("two")), initial.customPresets.map { it.identity }.toSet())
        assertEquals(User("one"), initial.selectedIdentity)
        assertSuccess(presets.rename(User("two"), "Renamed"))
        // Keep decorations and gradient inactive here to cover preservation during duplication.
        val updatedAppearance = customizedAppearance(ModernPlayerAppearance.Default).let {
            it.copy(
                background = it.background.copy(style = ModernBackgroundStyle.PURE_BLACK),
                artwork = it.artwork.copy(borderThickness = ModernArtworkBorderThickness.OFF)
            )
        }
        assertSuccess(presets.update(User("two"), updatedAppearance, layout, selectAfterSave = true))
        assertEquals(initial.customPresets.map { it.identity }, readCatalog().state.customPresets.map { it.identity })
        assertEquals("Renamed", readCatalog().state.customPresets.single { it.identity == User("two") }.name)
        assertSuccess(presets.duplicate(User("two"), "copy", "Copy"))
        assertSuccess(presets.select(User("copy")))
        assertEquals(updatedAppearance, readCatalog().state.selectedPreset.configuration.appearance)
        assertSuccess(presets.delete(User("copy")))
        val saved = readCatalog()
        assertEquals(default, saved.state.selectedIdentity)
        assertEquals(2, saved.state.customPresets.size)
        job.cancelAndJoin()
        openStore()
        assertEquals(saved, readCatalog())
        assertEquals(ModernLandscapeLayout.BALANCED, preferences.awaitLoadedState().modernLandscapeLayout)
    }

    @Test fun stagedInitializationReadsLatestLegacyValuesAndNeverRecreatesDeletedPreset() = runBlocking {
        assertEquals(DefaultPlayerPresetStorage.Uninitialized, presets.storage.first())
        assertTrue(presets.select(colorful) is DefaultPlayerPresetWriteResult.Blocked)
        preferences.editModernPlayerAppearance { minimal }
        preferences.snapshotForBackup()
        assertEquals(DefaultPlayerPresetStorage.Uninitialized, presets.storage.first())
        val latest = minimal.copy(background = minimal.background.copy(style = ModernBackgroundStyle.ALBUM_GRADIENT))
        preferences.editModernPlayerAppearance { latest }
        preferences.selectModernAppearanceChoice(ModernAppearanceChoice.COLORFUL)
        val initialized = launchAuthority().awaitWritable().catalog
        assertEquals(colorful, initialized.state.selectedIdentity)
        assertEquals(latest, initialized.state.resolve(migrated)?.configuration?.appearance)
        preferences.editModernPlayerAppearance { error("Legacy writer ran after cutover") }
        assertEquals(initialized, readCatalog())
        assertSuccess(presets.rename(migrated, "Renamed"))
        assertSuccess(presets.commitEditor(editorCommit(migrated) { it.copy(appearance = minimal) }))
        assertSuccess(presets.initialize())
        assertEquals(migrated, readCatalog().state.selectedIdentity)
        assertEquals(minimal, readCatalog().state.selectedPreset.configuration.appearance)
        assertEquals("Renamed", readCatalog().state.customPresets.single().name)

        assertSuccess(presets.delete(migrated))
        val empty = readCatalog()
        store.edit { it.writeModernPlayerAppearance(latest) }
        job.cancelAndJoin()
        openStore()
        assertEquals(empty, launchAuthority().awaitWritable().catalog)
        assertEquals(default, empty.state.selectedIdentity)
    }

    @Test fun immersiveBuiltInProjectsWidgetAppearanceWithoutOverwritingMyPlayer() = runBlocking {
        val immersive = BuiltIn(DefaultPlayerBuiltInPreset.IMMERSIVE)
        val factoryProjection = ModernAppearancePreset.DEFAULT.appearance()
        preferences.editModernPlayerAppearance { minimal }
        assertSuccess(presets.initialize())
        assertEquals(minimal, snapshotLegacyPreferences().modernPlayerAppearance)

        assertSuccess(presets.select(immersive))
        val selected = readCatalog()
        val projected = snapshotLegacyPreferences()
        assertEquals(immersive, selected.state.selectedIdentity)
        assertEquals(minimal, selected.state.resolve(migrated)?.configuration?.appearance)
        assertEquals(factoryProjection, projected.modernPlayerAppearance)
        assertEquals(minimal, projected.myPlayerAppearance)
        assertEquals(
            resolveWidgetAppearance(
                WidgetAppearanceMode.SAZANAMI_DEFAULT,
                projected.copy(modernPlayerAppearance = selected.state.selectedPreset.configuration.appearance)
            ),
            resolveWidgetAppearance(WidgetAppearanceMode.SAZANAMI_DEFAULT, projected)
        )

        // Reproduce the earlier projection on an already initialized catalog, then reopen it.
        store.edit { it.selectModernAppearanceChoice(ModernAppearanceChoice.MY_PLAYER) }
        assertEquals(minimal, snapshotLegacyPreferences().modernPlayerAppearance)
        val originalPayload = requireNotNull(raw())
        job.cancelAndJoin()
        openStore()
        assertEquals(selected, launchAuthority().awaitWritable().catalog)
        assertEquals(factoryProjection, snapshotLegacyPreferences().modernPlayerAppearance)
        assertEquals(minimal, snapshotLegacyPreferences().myPlayerAppearance)
        assertEquals(originalPayload, raw())
    }

    @Test fun rejectionsNoOpsAndFailedTransactionsKeepTheOriginalBytes() = runBlocking {
        assertSuccess(presets.initialize())
        val initial = requireNotNull(raw())
        // Missing selection has a safe interpretation. Re-selecting that fallback need not write.
        val recoverable = initial.replace(""","selected":{"kind":"builtin","id":"default"}""", "")
        store.edit { it[defaultPlayerPresetPayloadKey] = recoverable }
        assertTrue((presets.storage.first() as DefaultPlayerPresetStorage.Writable).recoveredSelection)
        assertSuccess(presets.select(default))
        assertEquals(DefaultPlayerPresetWriteResult.Rejected(DefaultPlayerPresetError.BLANK_NAME),
            presets.create("bad", " ", minimal, layout, selectAfterSave = true))
        assertEquals(recoverable, raw())

        fun failingRepository(error: Exception) = DefaultPlayerPresetRepository(object : DataStore<Preferences> by store {
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                store.updateData {
                    transform(it)
                    throw error
                }
        })
        val request = editorCommit(default, Operation.SaveAsNew(User("not-written"), "Test")) {
            it.copy(appearance = minimal, layout = normalizeDefaultPlayerLayout(layout).configuration)
        }
        assertTrue(failingRepository(SerializationException("forced serialization failure"))
            .commitEditor(request) is DefaultPlayerPresetWriteResult.SerializationFailed)
        assertTrue(failingRepository(IOException("forced write failure"))
            .commitEditor(request) is DefaultPlayerPresetWriteResult.StorageFailed)
        assertEquals(recoverable, raw())
    }

    @Test fun unsupportedSourceBlocksEditsInitializationAndExport() = runBlocking {
        assertSuccess(presets.initialize())
        assertSuccess(presets.create("one", "One", minimal, layout))
        val request = editorCommit(User("one")) { it.copy(appearance = ModernPlayerAppearance.Default) }
        val futureLayout = requireNotNull(raw()).replace("\"schemaVersion\":1", "\"schemaVersion\":25")
        store.edit { it[defaultPlayerPresetPayloadKey] = futureLayout }
        assertTrue(presets.rename(User("one"), "Rename") is DefaultPlayerPresetWriteResult.Blocked)
        assertTrue(presets.commitEditor(request) is DefaultPlayerPresetWriteResult.Blocked)
        assertTrue(presets.commitEditor(request.copy(operation = Operation.SaveAsNew(User("copy"), "Copy")))
            is DefaultPlayerPresetWriteResult.Blocked)
        assertTrue(presets.initialize() is DefaultPlayerPresetWriteResult.Blocked)
        val observed = withTimeout(5_000) {
            launchAuthority().storage.filterIsInstance<DefaultPlayerPresetStorage.ReadOnly>().first()
        }
        assertEquals(DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY, observed.reason)
        assertTrue(runCatching { preferences.snapshotForBackup() }.exceptionOrNull() is IOException)
        assertEquals(futureLayout, raw())
    }

    @Test fun backupRestoreProjectsCustomAppearanceWhilePreservingLayoutsAndReplacesOnLegacyRestore() = runBlocking {
        launchAuthority().awaitWritable()
        val customId = User("custom")
        val savedConfiguration = DefaultPlayerConfigurationSnapshot(
            customizedAppearance(minimal), normalizeDefaultPlayerLayout(layout).configuration
        )
        assertSuccess(presets.commitEditor(editorCommit(default, Operation.SaveAsNew(customId, "夜")) {
            savedConfiguration
        }))
        val otherBase = ModernPlayerAppearance.Default
        val inactiveAppearance = otherBase.copy(
            background = otherBase.background.copy(
                style = ModernBackgroundStyle.ALBUM_GRADIENT,
                gradient = ModernCustomGradientAppearance(0xFF120D41L, 0xFFB48788L, ModernGradientDirection.DOWN_LEFT)
            ),
            artwork = otherBase.artwork.copy(
                borderColorMode = ModernArtworkBorderColorMode.CUSTOM,
                borderColorArgb = 0xFF28191BL
            ),
            controls = otherBase.controls.copy(style = ModernControlStyle.KEYCAPS,
                emphasis = ModernPlayPauseEmphasis.UNIFORM, distribution = ModernControlDistribution.COMPACT),
            seekbar = otherBase.seekbar.copy(style = ModernSeekbarStyle.DOT_TRAIL,
                waveformSize = ModernWaveformSize.TALL, waveformDensity = ModernWaveformDensity.SPARSE,
                durationDisplay = ModernDurationDisplay.REMAINING, timingPlacement = ModernTimingPlacement.ABOVE)
        )
        val inactiveLayout = DefaultPlayerLayoutRequest(hiddenElementIds = listOf("elapsed_time", "total_time"))
        assertSuccess(presets.create("other", "Other", inactiveAppearance, inactiveLayout))
        preferences.setModernLandscapeLayout(ModernLandscapeLayout.WIDE_WAVEFORM)
        val saved = readCatalog()
        job.cancelAndJoin()
        openStore()
        assertEquals(saved, readCatalog())

        withBackups { backups ->
            val authority = launchAuthority()
            authority.awaitWritable()
            val stale = editorCommit(customId) { DefaultPlayerConfigurationSnapshot.fromLegacy(ModernPlayerAppearance.Default) }
            val archiveText = AppBackupJson.encodeBackup(backups.createBackup())
            assertFalse(archiveText.contains("replacementEpoch"))
            assertFalse(archiveText.contains(defaultPlayerPresetReplacementEpochKey.name))
            val archive = AppBackupJson.decodeBackup(archiveText)
            assertSuccess(presets.delete(customId))
            assertSuccess(presets.delete(User("other")))
            backups.restoreBackup(archive)
            assertEquals(saved, readCatalog())
            assertFalse(readCatalog().state.selectedPreset.configuration.appearance.showStatusBar)
            assertEquals(typography, readCatalog().state.selectedPreset.configuration.appearance.metadata)
            val otherConfiguration = requireNotNull(readCatalog().state.resolve(User("other"))).configuration
            assertEquals(normalizeDefaultPlayerLayout(inactiveLayout).configuration, otherConfiguration.layout)
            val other = otherConfiguration.appearance
            assertEquals(inactiveAppearance, other)
            assertTrue(other.showStatusBar)
            assertEquals(ModernMetadataAppearance(), other.metadata)
            val projected = snapshotLegacyPreferences()
            // The legacy appearance keys provide the compatibility view for older consumers.
            assertEquals(minimal.copy(
                background = minimal.background.copy(style = ModernBackgroundStyle.ALBUM_GRADIENT),
                controls = minimal.controls.copy(style = ModernControlStyle.TONAL),
                seekbar = minimal.seekbar.copy(style = ModernSeekbarStyle.CONTINUOUS_WAVEFORM)),
                projected.modernPlayerAppearance)
            assertEquals(ModernLandscapeLayout.WIDE_WAVEFORM, projected.modernLandscapeLayout)

            val epoch = readWritable().replacementEpoch
            assertEquals(stale.replacementEpoch + 1, epoch)
            val observedRestore = authority.awaitWritable { it.replacementEpoch == epoch }
            assertEquals(saved.state.selectedPreset.configuration,
                observedRestore.committedDefaultPlayerConfiguration(ModernPlayerAppearance.Default))
            val restoredBytes = raw()
            assertEquals(DefaultPlayerPresetWriteResult.Rejected(DefaultPlayerPresetError.CATALOG_REPLACED),
                presets.commitEditor(stale))
            assertEquals(DefaultPlayerPresetWriteResult.Rejected(DefaultPlayerPresetError.CATALOG_REPLACED),
                presets.commitEditor(stale.copy(operation = Operation.SaveAsNew(User("stale"), "Stale draft"))))
            assertEquals(DefaultPlayerPresetWriteResult.Rejected(DefaultPlayerPresetError.CATALOG_REPLACED),
                presets.rename(customId, "Stale name", expectedReplacementEpoch = stale.replacementEpoch))
            assertEquals(restoredBytes, raw())

            assertSuccess(presets.select(colorful, epoch))
            assertSuccess(presets.commitEditor(editorCommit(customId) {
                it.copy(appearance = it.appearance.copy(
                    background = it.appearance.background.copy(style = ModernBackgroundStyle.ALBUM_GRADIENT)
                ))
            }))
            val edited = readCatalog().state.selectedPreset
            assertEquals(User("custom"), edited.identity)
            assertEquals(saved.state.selectedPreset.configuration.layout, edited.configuration.layout)
            assertEquals(ModernBackgroundStyle.ALBUM_GRADIENT, edited.configuration.appearance.background.style)
            assertEquals(savedConfiguration.appearance.background.gradient, edited.configuration.appearance.background.gradient)
            assertEquals(savedConfiguration.appearance.artwork, edited.configuration.appearance.artwork)
            assertFalse(edited.configuration.appearance.showStatusBar)
            assertEquals(typography, edited.configuration.appearance.metadata)
            assertSuccess(presets.commitEditor(editorCommit(customId) {
                it.copy(appearance = ModernPlayerAppearance.Default)
            }))
            assertEquals(ModernPlayerAppearance.Default, readCatalog().state.selectedPreset.configuration.appearance)
            assertEquals(setOf(DefaultPlayerElement.ARTWORK, DefaultPlayerElement.ARTIST),
                readCatalog().state.selectedPreset.configuration.layout.hiddenElements)

            val legacy = AppBackup(schemaVersion = 18, createdAt = 1, canonicalListeningHistory = BackupListeningHistoryV2(),
                preferences = BackupPreferences(modernActiveAppearanceChoice = "COLORFUL", modernBackgroundStyle = "pure_black"))
            backups.restoreBackup(AppBackupJson.decodeBackup(AppBackupJson.encodeBackup(legacy)))
            val replaced = readCatalog().state
            assertEquals(colorful, replaced.selectedIdentity)
            assertEquals(migrated, replaced.customPresets.single().identity)
            assertEquals(minimal.background.style, replaced.customPresets.single().configuration.appearance.background.style)
            assertTrue(replaced.customPresets.single().configuration.appearance.showStatusBar)
            assertEquals(ModernMetadataAppearance(), replaced.customPresets.single().configuration.appearance.metadata)
            val observedLegacy = authority.awaitWritable { it.replacementEpoch == epoch + 1 }
            assertEquals(replaced.selectedPreset.configuration,
                observedLegacy.committedDefaultPlayerConfiguration(ModernPlayerAppearance.Default))

            val empty = DefaultPlayerPresetCodec.encode(StoredDefaultPlayerPresets(DefaultPlayerPresetState.empty()))
            backups.restoreBackup(archive.copy(preferences = archive.preferences.copy(
                defaultPlayerPresets = BackupDefaultPlayerPresets.Present(empty)
            )))
            assertSuccess(presets.initialize())
            assertTrue(readCatalog().state.customPresets.isEmpty())
            assertEquals(default, readCatalog().state.selectedIdentity)
        }
    }

    @Test fun malformedUnifiedBackupFailsBeforeDatabaseOrPreferenceReplacement() = runBlocking {
        withBackups { backups ->
            assertSuccess(presets.initialize())
            assertSuccess(presets.create("kept", "Kept", minimal, layout, selectAfterSave = true))
            preferences.setModernLandscapeLayout(ModernLandscapeLayout.WIDE_WAVEFORM)
            val before = store.data.first()
            var databaseCommitted = false
            val archive = AppBackup(createdAt = 1, canonicalListeningHistory = BackupListeningHistoryV2(),
                preferences = BackupPreferences(defaultPlayerPresets = BackupDefaultPlayerPresets.Present(JsonPrimitive("broken"))))
            val failure = runCatching { backups.restoreBackup(archive) { databaseCommitted = true } }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
            assertFalse(databaseCommitted)
            assertEquals(before, store.data.first())
        }
    }

    @Test fun editorApplyPreservesTargetRenameAndOtherEntriesAfterSelectionChanges() = runBlocking {
        assertSuccess(presets.initialize())
        val target = User("one")
        val other = User("two")
        assertSuccess(presets.create(target.id, "One", minimal, layout, selectAfterSave = true))
        val latestLayout = layout.copy(hiddenElementIds = listOf("title", "total_time"))
        val request = editorCommit(target) {
            val appearance = it.appearance
            it.copy(
                appearance = appearance.copy(seekbar = appearance.seekbar.copy(style = ModernSeekbarStyle.SEGMENTED)),
                layout = normalizeDefaultPlayerLayout(latestLayout).configuration
            )
        }
        assertSuccess(presets.rename(target, "Renamed"))
        assertSuccess(presets.create(other.id, "Other", ModernPlayerAppearance.Default, layout, selectAfterSave = true))
        val unaffected = readCatalog().state.selectedPreset
        assertSuccess(presets.commitEditor(request))
        val updated = readCatalog().state
        val edited = updated.customPresets.first { it.identity == target }
        assertEquals("Renamed", edited.name)
        assertEquals(setOf(DefaultPlayerElement.TITLE, DefaultPlayerElement.TOTAL_TIME), edited.configuration.layout.hiddenElements)
        assertEquals(request.working, edited.configuration)
        assertEquals(target, updated.selectedIdentity)
        assertEquals(listOf(target, other), updated.customPresets.map { it.identity })
        assertEquals(unaffected, updated.resolve(other))
        assertEquals(request.working.appearance, snapshotLegacyPreferences().modernPlayerAppearance)

        val beforeDeletion = editorCommit(target)
        assertSuccess(presets.delete(target))
        val afterDeletion = raw()
        assertRejected(DefaultPlayerPresetError.UNKNOWN_PRESET, presets.commitEditor(beforeDeletion))
        assertRejected(DefaultPlayerPresetError.UNKNOWN_PRESET,
            presets.commitEditor(beforeDeletion.copy(operation = Operation.SaveAsNew(User("copy"), "Copy"))))
        assertEquals(afterDeletion, raw())
    }

    @Test fun editorSaveAsNewChecksCurrentNamesAndPreservesBuiltInSources() = runBlocking {
        assertSuccess(presets.initialize())
        val newId = User("copy")
        val clean = editorCommit(colorful, Operation.SaveAsNew(newId, "Night"))
        val source = readCatalog().state.resolve(colorful)
        assertSuccess(presets.create("collision", "NIGHT", minimal, layout))
        val original = raw()
        assertRejected(DefaultPlayerPresetError.IMMUTABLE_PRESET,
            presets.commitEditor(clean.copy(operation = Operation.Apply)))
        assertRejected(DefaultPlayerPresetError.BLANK_NAME,
            presets.commitEditor(clean.copy(operation = Operation.SaveAsNew(newId, " "))))
        assertRejected(DefaultPlayerPresetError.DUPLICATE_NAME, presets.commitEditor(clean))
        assertEquals(original, raw())

        val renamed = clean.copy(operation = Operation.SaveAsNew(newId, "Other night"))
        assertSuccess(presets.commitEditor(renamed))
        val committed = readCatalog().state
        assertEquals(newId, committed.selectedIdentity)
        assertEquals(clean.original, committed.selectedPreset.configuration)
        assertEquals(source, committed.resolve(colorful))
        assertRejected(DefaultPlayerPresetError.DUPLICATE_IDENTIFIER, presets.commitEditor(renamed))
        assertEquals(committed, readCatalog().state)
    }

    @Test fun competingEditorCommitsValidateBaselineInsideTheMutation() = runBlocking {
        assertSuccess(presets.initialize())
        val target = User("source")
        assertSuccess(presets.create(target.id, "Source", minimal, layout))
        val first = editorCommit(target) { it.copy(appearance = ModernPlayerAppearance.Default) }
        val second = first.copy(working = first.original.copy(
            layout = normalizeDefaultPlayerLayout(DefaultPlayerLayoutRequest()).configuration
        ))
        val start = CompletableDeferred<Unit>()
        val firstCommit = async(Dispatchers.IO) {
            start.await()
            presets.commitEditor(first)
        }
        val secondCommit = async(Dispatchers.IO) {
            start.await()
            presets.commitEditor(second)
        }
        start.complete(Unit)

        val results = listOf(firstCommit.await(), secondCommit.await())
        val winner = results.filterIsInstance<DefaultPlayerPresetWriteResult.Success>().single()
        assertRejected(DefaultPlayerPresetError.SOURCE_CHANGED,
            results.filterIsInstance<DefaultPlayerPresetWriteResult.Rejected>().single())
        assertEquals(winner.state, readCatalog().state)
        assertEquals(target, winner.state.selectedIdentity)
        val beforeRetry = raw()
        assertRejected(DefaultPlayerPresetError.SOURCE_CHANGED,
            presets.commitEditor(first.copy(operation = Operation.SaveAsNew(User("obsolete"), "Obsolete"))))
        assertEquals(beforeRetry, raw())
    }

    private val typography = ModernMetadataAppearance(ModernMetadataSize.LARGE, ModernTitleWeight.MEDIUM,
        ModernSecondaryMetadataEmphasis.PROMINENT, ModernMetadataSpacing.SPACIOUS)

    private fun customizedAppearance(base: ModernPlayerAppearance) = base.copy(
        showStatusBar = false,
        metadata = typography,
        background = base.background.copy(
            style = ModernBackgroundStyle.CUSTOM_GRADIENT,
            gradient = ModernCustomGradientAppearance(0xFF143258L, 0xFF401B38L, ModernGradientDirection.DOWN_RIGHT)
        ),
        artwork = base.artwork.copy(
            cornerRounding = ModernArtworkCornerRounding.GENEROUS,
            borderThickness = ModernArtworkBorderThickness.MEDIUM,
            borderColorMode = ModernArtworkBorderColorMode.CUSTOM,
            borderColorArgb = 0xFF9ABCEFL,
            presentation = ModernArtworkPresentation.IMMERSIVE,
            immersiveCoverage = ModernImmersiveArtworkCoverage.EXTENDED,
            immersiveFade = ModernImmersiveArtworkFade.LONG,
            immersiveTrackDetailsPlacement = ModernImmersiveTrackDetailsPlacement.OVER_FADE
        ),
        controls = base.controls.copy(style = ModernControlStyle.CAPSULE,
            emphasis = ModernPlayPauseEmphasis.PROMINENT, distribution = ModernControlDistribution.SPREAD),
        seekbar = base.seekbar.copy(style = ModernSeekbarStyle.WAVEFORM_HORIZON,
            durationDisplay = ModernDurationDisplay.REMAINING, timingPlacement = ModernTimingPlacement.ABOVE,
            timingSize = ModernTimingSize.LARGE)
    )

    private fun openStore() {
        job = SupervisorJob()
        val scope = CoroutineScope(job + Dispatchers.IO)
        store = PreferenceDataStoreFactory.create(scope = scope, produceFile = { preferencesFile })
        preferences = AppPreferencesRepository(store, scope)
    }

    private suspend fun withBackups(block: suspend (BackupRepository) -> Unit) {
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            block(BackupRepository(
                context, FavoritesRepository(database.favoriteSongDao()), PlaylistsRepository(database.playlistDao()),
                ListeningHistoryRepository(database.songPlayStatsDao()), database, preferences
            ))
        } finally {
            database.close()
        }
    }

    private suspend fun raw() = store.data.first()[defaultPlayerPresetPayloadKey]

    private fun launchAuthority() = DefaultPlayerPresetAuthority(presets, CoroutineScope(job + Dispatchers.IO))

    private suspend fun DefaultPlayerPresetAuthority.awaitWritable(
        predicate: (DefaultPlayerPresetStorage.Writable) -> Boolean = { true }
    ): DefaultPlayerPresetStorage.Writable = withTimeout(5_000) {
        storage.filterIsInstance<DefaultPlayerPresetStorage.Writable>().first { predicate(it) }
    }

    private suspend fun readWritable() = presets.storage.first() as DefaultPlayerPresetStorage.Writable

    private suspend fun readCatalog() = readWritable().catalog

    private suspend fun editorCommit(
        sourceId: DefaultPlayerPresetIdentity,
        operation: Operation = Operation.Apply,
        edit: (DefaultPlayerConfigurationSnapshot) -> DefaultPlayerConfigurationSnapshot = { it }
    ): DefaultPlayerPresetEditorCommit {
        val catalog = readWritable()
        val original = checkNotNull(catalog.catalog.state.resolve(sourceId)).configuration
        return DefaultPlayerPresetEditorCommit(sourceId, original, catalog.replacementEpoch, edit(original), operation)
    }

    private suspend fun snapshotLegacyPreferences() = decodeAppPreferences(store.data.first())

    private fun assertSuccess(result: DefaultPlayerPresetWriteResult) {
        assertTrue("Expected success, got $result", result is DefaultPlayerPresetWriteResult.Success)
    }

    private fun assertRejected(error: DefaultPlayerPresetError, result: DefaultPlayerPresetWriteResult) {
        assertEquals(DefaultPlayerPresetWriteResult.Rejected(error), result)
    }
}
