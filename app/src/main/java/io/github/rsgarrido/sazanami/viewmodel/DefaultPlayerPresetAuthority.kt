package io.github.rsgarrido.sazanami.viewmodel

import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetRepository
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetWriteResult
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Initialize once at the application state owner and continue observing persisted replacements. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class DefaultPlayerPresetAuthority(
    private val repository: DefaultPlayerPresetRepository,
    scope: CoroutineScope
) {
    private val attempts = MutableStateFlow(0)
    val storage: StateFlow<DefaultPlayerPresetStorage?> = attempts.flatMapLatest {
        flow<DefaultPlayerPresetStorage> {
            emit(DefaultPlayerPresetStorage.Uninitialized)
            val failure = when (val result = repository.initialize()) {
                is DefaultPlayerPresetWriteResult.StorageFailed -> result.cause
                is DefaultPlayerPresetWriteResult.SerializationFailed -> IOException(result.cause)
                else -> null
            }?.let { DefaultPlayerPresetStorage.ReadFailed(it) }
            if (failure != null) emit(failure)
            emitAll(repository.storage.map {
                if (it == DefaultPlayerPresetStorage.Uninitialized && failure != null) failure else it
            })
        }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    fun retry() {
        if (storage.value is DefaultPlayerPresetStorage.ReadFailed) attempts.update { it + 1 }
    }
}
