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
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.BuiltIn
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetError
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetState
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearanceChoice
import io.github.rsgarrido.sazanami.ui.player.modern.ModernAppearancePreset
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernLandscapeLayout
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarStyle
import io.github.rsgarrido.sazanami.ui.state.committedDefaultPlayerConfiguration
import io.github.rsgarrido.sazanami.viewmodel.DefaultPlayerPresetAuthority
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
        assertSuccess(presets.update(User("two"), ModernPlayerAppearance.Default, layout, selectAfterSave = true))
        assertEquals(initial.customPresets.map { it.identity }, readCatalog().state.customPresets.map { it.identity })
        assertEquals("Renamed", readCatalog().state.customPresets.single { it.identity == User("two") }.name)
        assertSuccess(presets.duplicate(User("two"), "copy", "Copy"))
        assertSuccess(presets.select(User("copy")))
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
        val epoch = readWritable().replacementEpoch
        assertSuccess(presets.select(migrated, epoch))
        assertSuccess(presets.editAppearance(migrated, epoch) { minimal })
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
        assertTrue(failingRepository(SerializationException("forced serialization failure"))
            .create("not-written", "Test", minimal, layout, true) is DefaultPlayerPresetWriteResult.SerializationFailed)
        assertTrue(failingRepository(IOException("forced write failure"))
            .create("not-written", "Test", minimal, layout, true) is DefaultPlayerPresetWriteResult.StorageFailed)
        assertEquals(recoverable, raw())
    }

    @Test fun unsupportedSourceBlocksEditsInitializationAndExport() = runBlocking {
        assertSuccess(presets.initialize())
        assertSuccess(presets.create("one", "One", minimal, layout))
        val futureLayout = requireNotNull(raw()).replace("\"schemaVersion\":1", "\"schemaVersion\":25")
        store.edit { it[defaultPlayerPresetPayloadKey] = futureLayout }
        assertTrue(presets.rename(User("one"), "Rename") is DefaultPlayerPresetWriteResult.Blocked)
        assertTrue(presets.editAppearance(User("one"), 0) { ModernPlayerAppearance.Default }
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
        withBackups { backups ->
            val authority = launchAuthority()
            authority.awaitWritable()
            assertSuccess(presets.create("custom", "夜", minimal, layout, selectAfterSave = true))
            assertSuccess(presets.create("other", "Other", ModernPlayerAppearance.Default, DefaultPlayerLayoutRequest()))
            preferences.setModernLandscapeLayout(ModernLandscapeLayout.WIDE_WAVEFORM)
            val saved = readCatalog()
            val beforeRestore = readWritable().replacementEpoch
            val archive = AppBackupJson.decodeBackup(AppBackupJson.encodeBackup(backups.createBackup()))
            assertSuccess(presets.delete(User("custom")))
            assertSuccess(presets.delete(User("other")))
            backups.restoreBackup(archive)
            assertEquals(saved, readCatalog())
            val projected = snapshotLegacyPreferences()
            assertEquals(minimal, projected.modernPlayerAppearance)
            assertEquals(ModernLandscapeLayout.WIDE_WAVEFORM, projected.modernLandscapeLayout)

            val customId = User("custom")
            val epoch = readWritable().replacementEpoch
            assertEquals(beforeRestore + 1, epoch)
            val observedRestore = authority.awaitWritable { it.replacementEpoch == epoch }
            assertEquals(saved.state.selectedPreset.configuration,
                observedRestore.committedDefaultPlayerConfiguration(ModernPlayerAppearance.Default))
            val restoredBytes = raw()
            assertEquals(DefaultPlayerPresetWriteResult.Rejected(DefaultPlayerPresetError.CATALOG_REPLACED),
                presets.editAppearance(customId, beforeRestore) { error("Stale transform ran") })
            assertEquals(DefaultPlayerPresetWriteResult.Rejected(DefaultPlayerPresetError.CATALOG_REPLACED),
                presets.rename(customId, "Stale name", expectedReplacementEpoch = beforeRestore))
            assertEquals(restoredBytes, raw())

            assertSuccess(presets.select(colorful, epoch))
            assertSuccess(presets.select(customId, epoch))
            assertSuccess(presets.editAppearance(customId, epoch) {
                it.copy(background = it.background.copy(style = ModernBackgroundStyle.ALBUM_GRADIENT))
            })
            val edited = readCatalog().state.selectedPreset
            assertEquals(User("custom"), edited.identity)
            assertEquals(saved.state.selectedPreset.configuration.layout, edited.configuration.layout)
            assertEquals(ModernBackgroundStyle.ALBUM_GRADIENT, edited.configuration.appearance.background.style)
            assertSuccess(presets.editAppearance(customId, epoch) { ModernPlayerAppearance.Default })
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

    @Test fun latestAppearanceWritesPreserveStructureAndTargetAcrossSelectionAndDeletion() = runBlocking {
        assertSuccess(presets.initialize())
        val target = User("one")
        val copy = User("two")
        val epoch = readWritable().replacementEpoch
        assertSuccess(presets.create(target.id, "One", minimal, layout, selectAfterSave = true))
        val original = readCatalog().state.selectedPreset.configuration
        assertSuccess(presets.copyAndSelect(target, copy.id, "Two", epoch))
        assertEquals(copy, readCatalog().state.selectedIdentity)
        assertEquals(original, readCatalog().state.selectedPreset.configuration)
        assertSuccess(presets.rename(target, "Renamed", epoch))
        val latestLayout = layout.copy(hiddenElementIds = listOf("title", "total_time"))
        assertSuccess(presets.update(target, minimal, latestLayout))

        val changeBackground = async(Dispatchers.IO) {
            presets.editAppearance(target, epoch) {
                it.copy(background = it.background.copy(style = ModernBackgroundStyle.DETAILED_ARTWORK))
            }
        }
        val changeSeekbar = async(Dispatchers.IO) {
            presets.editAppearance(target, epoch) {
                it.copy(seekbar = it.seekbar.copy(style = ModernSeekbarStyle.SEGMENTED))
            }
        }
        assertSuccess(changeBackground.await())
        assertSuccess(changeSeekbar.await())
        val updated = readCatalog().state
        val edited = updated.customPresets.first { it.identity == target }
        assertEquals("Renamed", edited.name)
        assertEquals(setOf(DefaultPlayerElement.TITLE, DefaultPlayerElement.TOTAL_TIME), edited.configuration.layout.hiddenElements)
        assertEquals(ModernBackgroundStyle.DETAILED_ARTWORK, edited.configuration.appearance.background.style)
        assertEquals(ModernSeekbarStyle.SEGMENTED, edited.configuration.appearance.seekbar.style)
        assertEquals(copy, updated.selectedIdentity)
        assertEquals(original, updated.selectedPreset.configuration)

        assertSuccess(presets.delete(target, epoch))
        assertEquals(DefaultPlayerPresetWriteResult.Rejected(DefaultPlayerPresetError.UNKNOWN_PRESET),
            presets.editAppearance(target, epoch) { error("Deleted target transform ran") })
        assertEquals(listOf(copy), readCatalog().state.customPresets.map { it.identity })
    }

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

    private suspend fun snapshotLegacyPreferences() = decodeAppPreferences(store.data.first())

    private fun assertSuccess(result: DefaultPlayerPresetWriteResult) {
        assertTrue("Expected success, got $result", result is DefaultPlayerPresetWriteResult.Success)
    }
}
