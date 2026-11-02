package io.github.rsgarrido.sazanami.player.customization

import java.util.Locale

enum class DefaultPlayerBuiltInPreset(val id: String) {
    DEFAULT("default"),
    ARTWORK_FOCUS("artwork_focus"),
    MINIMAL("minimal"),
    COLORFUL("colorful");

    companion object {
        fun fromId(id: String?): DefaultPlayerBuiltInPreset? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Identity only, not a new active-selection store. Names and configurations do not determine IDs.
 * Session 6 will define encoding and transactions; existing ModernAppearanceChoice remains active.
 */
sealed interface DefaultPlayerPresetIdentity {
    data object MyPlayer : DefaultPlayerPresetIdentity
    data class BuiltIn(val preset: DefaultPlayerBuiltInPreset) : DefaultPlayerPresetIdentity

    data class User(val id: String) : DefaultPlayerPresetIdentity {
        init {
            require(id.isNotBlank() && id == id.trim()) { "User preset IDs must be nonblank and trimmed" }
        }
    }

    /** My Player and built-ins are protected, regardless of a user's chosen ID or display name. */
    val isUserCreated: Boolean get() = this is User
}

/** Pure creation/rename constraints; no CRUD, truncation, ID generation, or collection persistence. */
object DefaultPlayerPresetConstraints {
    const val MAX_USER_PRESETS = 20
    const val MAX_NAME_CHARACTERS = 40

    /** Length counts Unicode code points, not UTF-16 units; whitespace is trimmed, never truncated. */
    fun normalizedNameOrNull(name: String): String? = name.trim().takeIf {
        it.isNotBlank() && it.codePointCount(0, it.length) <= MAX_NAME_CHARACTERS
    }

    /**
     * Compare trimmed names with Locale.ROOT lowercase. Internal whitespace and Unicode normalization
     * forms remain distinct. A rename caller excludes the record being renamed from existing names.
     */
    fun isNameAvailable(name: String, existingUserNames: Iterable<String>): Boolean {
        val normalized = normalizedNameOrNull(name) ?: return false
        val comparisonKey = normalized.lowercase(Locale.ROOT)
        return existingUserNames.none { it.trim().lowercase(Locale.ROOT) == comparisonKey }
    }

    /** Creation limit only; loading must never truncate an existing collection to this count. */
    fun canCreate(userPresetCount: Int): Boolean = userPresetCount in 0 until MAX_USER_PRESETS
}
