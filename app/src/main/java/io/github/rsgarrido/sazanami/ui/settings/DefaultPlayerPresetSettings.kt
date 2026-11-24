package io.github.rsgarrido.sazanami.ui.settings

import androidx.compose.runtime.compositionLocalOf
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetStorage
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetWriteResult
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance

/** Settings navigation uses the observed catalog and submits edits to the application owner. */
internal data class DefaultPlayerPresetSettings(
    val storage: DefaultPlayerPresetStorage?,
    val onOperation: suspend (DefaultPlayerPresetManagementAction, Long) -> DefaultPlayerPresetWriteResult,
    val onAppearanceEdit: (User, Long, (ModernPlayerAppearance) -> ModernPlayerAppearance) -> Unit,
    val onRetry: () -> Unit
)

internal val LocalDefaultPlayerPresetSettings = compositionLocalOf<DefaultPlayerPresetSettings?> { null }
