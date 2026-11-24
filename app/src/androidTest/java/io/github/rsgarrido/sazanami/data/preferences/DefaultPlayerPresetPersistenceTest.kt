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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
        assertSuccess(presets.initialize())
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
        assertSuccess(presets.initialize())
        val initialized = readCatalog()
        assertEquals(colorful, initialized.state.selectedIdentity)
        assertEquals(latest, initialized.state.resolve(migrated)?.configuration?.appearance)
        assertSuccess(presets.rename(migrated, "Renamed"))
        preferences.selectModernAppearanceChoice(ModernAppearanceChoice.MY_PLAYER)
        preferences.editModernPlayerAppearance { minimal }
        assertSuccess(presets.initialize())
        assertEquals(migrated, readCatalog().state.selectedIdentity)
        assertEquals(minimal, readCatalog().state.selectedPreset.configuration.appearance)
        assertEquals("Renamed", readCatalog().state.customPresets.single().name)

        assertSuccess(presets.delete(migrated))
        val empty = readCatalog()
        store.edit { it.writeModernPlayerAppearance(latest) }
        job.cancelAndJoin()
        openStore()
        assertSuccess(presets.initialize())
        assertEquals(empty, readCatalog())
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

    @Test fun unsupportedSourceSurvivesLegacyEditsAndBlocksLossyOperationsAndExport() = runBlocking {
        assertSuccess(presets.initialize())
        assertSuccess(presets.create("one", "One", minimal, layout))
        val futureLayout = requireNotNull(raw()).replace("\"schemaVersion\":1", "\"schemaVersion\":25")
        store.edit { it[defaultPlayerPresetPayloadKey] = futureLayout }
        assertTrue(presets.rename(User("one"), "Rename") is DefaultPlayerPresetWriteResult.Blocked)
        assertTrue(presets.initialize() is DefaultPlayerPresetWriteResult.Blocked)
        preferences.editModernPlayerAppearance { minimal }
        assertEquals(minimal, snapshotLegacyPreferences().modernPlayerAppearance)
        assertTrue(runCatching { preferences.snapshotForBackup() }.exceptionOrNull() is IOException)
        assertEquals(futureLayout, raw())
    }

    @Test fun backupRestoreProjectsCustomAppearanceWhilePreservingLayoutsAndReplacesOnLegacyRestore() = runBlocking {
        withBackups { backups ->
            assertSuccess(presets.initialize())
            assertSuccess(presets.create("custom", "夜", minimal, layout, selectAfterSave = true))
            assertSuccess(presets.create("other", "Other", ModernPlayerAppearance.Default, DefaultPlayerLayoutRequest()))
            preferences.setModernLandscapeLayout(ModernLandscapeLayout.WIDE_WAVEFORM)
            val saved = readCatalog()
            val archive = AppBackupJson.decodeBackup(AppBackupJson.encodeBackup(backups.createBackup()))
            assertSuccess(presets.delete(User("custom")))
            assertSuccess(presets.delete(User("other")))
            backups.restoreBackup(archive)
            assertEquals(saved, readCatalog())
            val projected = snapshotLegacyPreferences()
            assertEquals(minimal, projected.modernPlayerAppearance)
            assertEquals(ModernLandscapeLayout.WIDE_WAVEFORM, projected.modernLandscapeLayout)

            preferences.selectModernAppearanceChoice(ModernAppearanceChoice.COLORFUL)
            preferences.selectModernAppearanceChoice(ModernAppearanceChoice.MY_PLAYER)
            preferences.editModernPlayerAppearance { it.copy(background = it.background.copy(style = ModernBackgroundStyle.ALBUM_GRADIENT)) }
            val edited = readCatalog().state.selectedPreset
            assertEquals(User("custom"), edited.identity)
            assertEquals(saved.state.selectedPreset.configuration.layout, edited.configuration.layout)
            assertEquals(ModernBackgroundStyle.ALBUM_GRADIENT, edited.configuration.appearance.background.style)
            preferences.resetModernPlayerAppearance()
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

    private suspend fun readCatalog() = (presets.storage.first() as DefaultPlayerPresetStorage.Writable).catalog

    private suspend fun snapshotLegacyPreferences() = decodeAppPreferences(store.data.first())

    private fun assertSuccess(result: DefaultPlayerPresetWriteResult) {
        assertTrue("Expected success, got $result", result is DefaultPlayerPresetWriteResult.Success)
    }
}
