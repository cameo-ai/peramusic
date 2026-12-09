package io.github.rsgarrido.sazanami.ui.settings

import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetRepository
import io.github.rsgarrido.sazanami.data.preferences.DefaultPlayerPresetWriteResult
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User

internal sealed interface DefaultPlayerPresetManagementAction {
    data class Select(val identity: DefaultPlayerPresetIdentity) : DefaultPlayerPresetManagementAction
    data class Copy(
        val source: DefaultPlayerPresetIdentity,
        val id: User,
        val name: String,
        val selectAfterSave: Boolean
    ) : DefaultPlayerPresetManagementAction
    data class Rename(val id: User, val name: String) : DefaultPlayerPresetManagementAction
    data class Delete(val id: User) : DefaultPlayerPresetManagementAction
}

internal suspend fun DefaultPlayerPresetRepository.applyManagementAction(
    action: DefaultPlayerPresetManagementAction,
    replacementEpoch: Long
): DefaultPlayerPresetWriteResult = when (action) {
    is DefaultPlayerPresetManagementAction.Select -> select(action.identity, replacementEpoch)
    is DefaultPlayerPresetManagementAction.Copy -> if (action.selectAfterSave) {
        copyAndSelect(action.source, action.id.id, action.name, replacementEpoch)
    } else {
        duplicate(action.source, action.id.id, action.name, replacementEpoch)
    }
    is DefaultPlayerPresetManagementAction.Rename -> rename(action.id, action.name, replacementEpoch)
    is DefaultPlayerPresetManagementAction.Delete -> delete(action.id, replacementEpoch)
}
