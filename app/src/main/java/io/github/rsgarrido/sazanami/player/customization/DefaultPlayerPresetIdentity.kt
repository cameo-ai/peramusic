package io.github.rsgarrido.sazanami.player.customization

import java.util.Locale

enum class DefaultPlayerBuiltInPreset(val id: String) {
    DEFAULT("default"),
    ARTWORK_FOCUS("artwork_focus"),
    MINIMAL("minimal"),
    COLORFUL("colorful"),
    IMMERSIVE("immersive");

    companion object {
        fun fromId(id: String?): DefaultPlayerBuiltInPreset? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Names and configurations do not determine IDs. Built-in and user IDs occupy distinct namespaces.
 */
sealed interface DefaultPlayerPresetIdentity {
    /** Legacy selection token. The unified catalog represents a migrated My Player as [User]. */
    data object MyPlayer : DefaultPlayerPresetIdentity
    data class BuiltIn(val preset: DefaultPlayerBuiltInPreset) : DefaultPlayerPresetIdentity

    data class User(val id: String) : DefaultPlayerPresetIdentity {
        init {
            require(id.isValidUserPresetId()) { "User preset IDs must be nonblank and trimmed" }
        }

        companion object {
            /** Use when interpreting a caller-supplied or decoded ID without throwing. */
            fun fromIdOrNull(id: String?): User? =
                id?.takeIf { it.isValidUserPresetId() }?.let(::User)
        }
    }

    /** My Player and built-ins are protected, regardless of a user's chosen ID or display name. */
    val isUserCreated: Boolean get() = this is User
}

private fun String.isValidUserPresetId(): Boolean = isNotBlank() && this == trim()

/** Display-name rules shared by management operations and recovery. */
object DefaultPlayerPresetConstraints {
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
        val comparisonKey = nameComparisonKey(normalized)
        return existingUserNames.none { nameComparisonKey(it) == comparisonKey }
    }

    internal fun nameComparisonKey(name: String): String = name.trim().lowercase(Locale.ROOT)

    /** These names were available before the fifth built-in. Recovery uses its existing rules. */
    internal fun isImmersiveFactoryName(name: String): Boolean =
        when (nameComparisonKey(name)) {
            "immersive", "inmersivo" -> true
            else -> false
        }
}
