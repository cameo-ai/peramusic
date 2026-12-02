package io.github.rsgarrido.sazanami.ui.settings.editor

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetWriteResult
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerArrangement
import io.github.rsgarrido.sazanami.ui.player.modern.DefaultPlayerPresetEditorCommit

internal val LocalDefaultPlayerEditorInitialArrangement = compositionLocalOf { DefaultPlayerArrangement.Vertical }

/** Retains the active destination over recreation and clears its session when the editor closes. */
internal class DefaultPlayerEditorDestination : ViewModel() {
    private val sessionStore = ViewModelStore()
    private val owner = object : ViewModelStoreOwner {
        override val viewModelStore = sessionStore
    }
    var session by mutableStateOf<DefaultPlayerEditorSession?>(null)
        private set

    fun open(
        draft: DefaultPlayerEditorDraft,
        arrangement: DefaultPlayerArrangement,
        onCommit: suspend (DefaultPlayerPresetEditorCommit) -> DefaultPlayerPresetWriteResult
    ) {
        if (session != null) return
        val preview = when (arrangement) {
            DefaultPlayerArrangement.Vertical -> DefaultPlayerEditorPreviewArrangement.Vertical
            DefaultPlayerArrangement.Balanced -> DefaultPlayerEditorPreviewArrangement.Balanced
            DefaultPlayerArrangement.WideWaveform -> DefaultPlayerEditorPreviewArrangement.WideWaveform
        }
        val factory = DefaultPlayerEditorSession.factory(draft, preview, onCommit)
        session = ViewModelProvider(owner, factory)[DefaultPlayerEditorSession::class.java]
    }

    fun close(closing: DefaultPlayerEditorSession) {
        if (session !== closing) return
        session = null
        sessionStore.clear()
    }

    override fun onCleared() {
        sessionStore.clear()
    }
}
