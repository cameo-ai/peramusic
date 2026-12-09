package io.github.rsgarrido.sazanami.ui.settings.editor

import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetWriteResult
import io.github.rsgarrido.sazanami.data.preferences.StoredDefaultPlayerPresets
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetEditorCommit
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetEditorCommit.Operation
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetError
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetResult
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetState
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlayerEditorSessionTest {
    private val originalCatalog = (DefaultPlayerPresetState.empty().create(
        "evening", "Evening", ModernPlayerAppearance.Default
    ) as DefaultPlayerPresetResult.Success).state
    private val storage = DefaultPlayerPresetStorage.Writable(
        StoredDefaultPlayerPresets(originalCatalog), replacementEpoch = 4
    )
    private val custom = originalCatalog.customPresets.single()
    private val draft = DefaultPlayerEditorDraft.open(custom, custom.name, storage.replacementEpoch)

    @Test fun applyCapturesOneImmutableRequestAndBlocksCompetingActionsAndAbandonment() = runBlocking {
        val submissions = mutableListOf<DefaultPlayerPresetEditorCommit>()
        val pending = CompletableDeferred<DefaultPlayerPresetWriteResult>()
        val session = DefaultPlayerEditorSession(draft, onCommit = {
            submissions += it
            pending.await()
        }, commitScope = this)

        session.apply(storage)
        assertEquals(DefaultPlayerEditorTransaction.Idle, session.transaction)
        session.setElementVisible(DefaultPlayerElement.ARTWORK, false)
        val submitted = requireNotNull(session.draft)
        session.apply(storage)
        session.apply(storage)
        session.requestSaveAsNew(storage)
        session.setElementVisible(DefaultPlayerElement.ARTWORK, true)
        assertTrue(session.isCommitting)
        assertFalse(session.abandon())
        assertSame(submitted, session.draft)
        yield()
        assertEquals(listOf(submitted.commit(Operation.Apply)), submissions)

        val committed = originalCatalog.update(custom.identity, submitted.working.appearance,
            submitted.working.layout.toRequest(), selectAfterSave = true) as DefaultPlayerPresetResult.Success
        pending.complete(DefaultPlayerPresetWriteResult.Success(committed.state))
        yield()
        assertTrue(session.consumeSuccess())
        assertFalse(session.consumeSuccess())
        assertNull(session.draft)
    }

    @Test fun cleanBuiltInCanSaveOnceAndAnAbandonedNameCanNeverSubmit() = runBlocking {
        val builtIn = originalCatalog.selectedPreset
        val builtinDraft = DefaultPlayerEditorDraft.open(builtIn, "Default", storage.replacementEpoch)
        val accepted = CompletableDeferred<DefaultPlayerPresetEditorCommit>()
        val pending = CompletableDeferred<DefaultPlayerPresetWriteResult>()
        val session = DefaultPlayerEditorSession(builtinDraft, onCommit = {
            check(accepted.complete(it))
            pending.await()
        }, commitScope = this)
        session.requestSaveAsNew(storage)
        session.changeProposedName("Abandoned name")
        session.cancelSaveAsNew()
        session.confirmSaveAsNew(storage)
        assertFalse(accepted.isCompleted)
        assertSame(builtinDraft, session.draft)

        session.requestSaveAsNew(storage)
        session.changeProposedName("   ")
        session.confirmSaveAsNew(storage)
        assertEquals(DefaultPlayerPresetError.BLANK_NAME,
            ((session.transaction as DefaultPlayerEditorTransaction.Naming).failure as DefaultPlayerPresetWriteResult.Rejected).reason)
        val longestAllowedName = "𝄞".repeat(40)
        session.changeProposedName(longestAllowedName + "𝄞")
        session.confirmSaveAsNew(storage)
        assertEquals(DefaultPlayerPresetError.NAME_TOO_LONG,
            ((session.transaction as DefaultPlayerEditorTransaction.Naming).failure as DefaultPlayerPresetWriteResult.Rejected).reason)
        session.changeProposedName("  $longestAllowedName  ")
        session.confirmSaveAsNew(storage)
        session.confirmSaveAsNew(storage)
        session.apply(storage)
        val request = withTimeout(5_000) { accepted.await() }
        val save = request.operation as Operation.SaveAsNew
        assertEquals(longestAllowedName, save.name)
        assertEquals(builtIn.identity, request.sourceId)
        assertEquals(builtIn.configuration, request.original)
        assertEquals(builtIn.configuration, request.working)
        val committed = originalCatalog.create(save.id.id, save.name, request.working.appearance,
            request.working.layout.toRequest(), selectAfterSave = true) as DefaultPlayerPresetResult.Success
        pending.complete(DefaultPlayerPresetWriteResult.Success(committed.state))
        yield()
        assertTrue(session.consumeSuccess())
    }

    @Test fun failurePreservesDraftAndRetryIsBlockedIfAuthoritativeBaselineWasRejected() = runBlocking {
        val submissions = mutableListOf<DefaultPlayerPresetEditorCommit>()
        val retry = DefaultPlayerPresetWriteResult.Rejected(DefaultPlayerPresetError.SOURCE_CHANGED)
        val session = DefaultPlayerEditorSession(draft, onCommit = {
            submissions += it
            if (submissions.size == 1) DefaultPlayerPresetWriteResult.StorageFailed(IOException("test write failure"))
            else retry
        }, commitScope = this)
        session.setElementVisible(DefaultPlayerElement.ARTWORK, false)
        val changed = requireNotNull(session.draft)
        session.apply(storage)
        yield()
        assertSame(changed, session.draft)
        assertTrue(session.canStartCommit(storage))

        session.apply(storage)
        yield()
        assertSame(changed, session.draft)
        assertEquals(listOf(changed.commit(Operation.Apply), changed.commit(Operation.Apply)), submissions)
        assertEquals(DefaultPlayerEditorTargetStatus.SourceChanged, session.targetStatus(storage))
        assertFalse(session.canStartCommit(storage))
        session.requestSaveAsNew(storage)
        assertEquals(DefaultPlayerEditorTransaction.Failed(retry), session.transaction)
    }

    @Test fun interruptedSaveWaitsForMatchingAuthoritativeResultWithoutResubmitting() = runBlocking {
        val submitted = CompletableDeferred<DefaultPlayerPresetEditorCommit>()
        val session = DefaultPlayerEditorSession(draft, onCommit = {
            check(submitted.complete(it))
            throw CancellationException("Result delivery interrupted")
        }, commitScope = this)
        session.requestSaveAsNew(storage)
        session.changeProposedName("A copy")
        session.confirmSaveAsNew(storage)
        val request = withTimeout(5_000) { submitted.await() }
        val copy = request.operation as Operation.SaveAsNew
        assertEquals(DefaultPlayerEditorTransaction.Unconfirmed(request), session.transaction)
        assertFalse(session.canStartCommit(storage))
        assertFalse(session.consumeSuccess())

        val committed = originalCatalog.create(copy.id.id, copy.name, request.working.appearance,
            request.working.layout.toRequest(), selectAfterSave = true) as DefaultPlayerPresetResult.Success
        val newerSelection = committed.state.select(custom.identity) as DefaultPlayerPresetResult.Success
        val stored = storage.copy(catalog = StoredDefaultPlayerPresets(newerSelection.state))
        session.reconcileCommit(storage)
        session.reconcileCommit(stored.copy(replacementEpoch = storage.replacementEpoch + 1))
        assertEquals(DefaultPlayerEditorTransaction.Unconfirmed(request), session.transaction)
        session.reconcileCommit(stored)
        assertTrue(session.consumeSuccess())
        session.reconcileCommit(stored)
        assertFalse(session.consumeSuccess())
    }
}
