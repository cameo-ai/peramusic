package io.github.rsgarrido.sazanami.player.customization

import java.util.Collections

/** Layout-intent schema, independent of the app release and the application backup schema. */
const val DEFAULT_PLAYER_LAYOUT_SCHEMA_VERSION = 1

/** Semantic regions only: no dimensions, insets, or physical coordinates belong here. */
enum class DefaultPlayerRegion(val id: String) {
    CONTENT("content"),
    ARTWORK_LEADING("artwork_leading"),
    ARTWORK_TRAILING("artwork_trailing"),
    /** Derived for Wide Waveform; never an independently assignable intent region. */
    LOWER_PROGRESS("lower_progress");

    companion object {
        fun fromId(id: String?): DefaultPlayerRegion? = entries.firstOrNull { it.id == id }
    }
}

/** The five real sections in ModernExpandedPlayer. Their children cannot be positioned separately. */
enum class DefaultPlayerSection(val id: String, val defaultRegion: DefaultPlayerRegion) {
    ARTWORK("artwork", DefaultPlayerRegion.ARTWORK_LEADING),
    METADATA("metadata", DefaultPlayerRegion.CONTENT),
    UTILITY_ACTIONS("utility_actions", DefaultPlayerRegion.CONTENT),
    PROGRESS("progress", DefaultPlayerRegion.CONTENT),
    PLAYBACK_CONTROLS("playback_controls", DefaultPlayerRegion.CONTENT);

    fun acceptsIntentRegion(region: DefaultPlayerRegion): Boolean = when (this) {
        ARTWORK -> region == DefaultPlayerRegion.ARTWORK_LEADING ||
            region == DefaultPlayerRegion.ARTWORK_TRAILING
        else -> region == DefaultPlayerRegion.CONTENT
    }

    /** Established child order, including shuffle/previous/play/next/repeat in a single row. */
    val elements: List<DefaultPlayerElement>
        get() = DefaultPlayerElement.entries.filter { it.section == this }

    companion object {
        fun fromId(id: String?): DefaultPlayerSection? = entries.firstOrNull { it.id == id }
    }
}

enum class DefaultPlayerVisibilityRule {
    OPTIONAL,
    REQUIRED,
    /** The existing ModernLayoutAppearance.showAudioQualityBadge remains authoritative. */
    APPEARANCE_OWNED
}

enum class DefaultPlayerElement(
    val id: String,
    val section: DefaultPlayerSection,
    val visibilityRule: DefaultPlayerVisibilityRule
) {
    ARTWORK("artwork", DefaultPlayerSection.ARTWORK, DefaultPlayerVisibilityRule.OPTIONAL),
    TITLE("title", DefaultPlayerSection.METADATA, DefaultPlayerVisibilityRule.OPTIONAL),
    ARTIST("artist", DefaultPlayerSection.METADATA, DefaultPlayerVisibilityRule.OPTIONAL),
    ALBUM("album", DefaultPlayerSection.METADATA, DefaultPlayerVisibilityRule.OPTIONAL),
    AUDIO_QUALITY("audio_quality", DefaultPlayerSection.METADATA, DefaultPlayerVisibilityRule.APPEARANCE_OWNED),
    MORE("more", DefaultPlayerSection.UTILITY_ACTIONS, DefaultPlayerVisibilityRule.REQUIRED),
    QUEUE_HUB("queue_hub", DefaultPlayerSection.UTILITY_ACTIONS, DefaultPlayerVisibilityRule.REQUIRED),
    SEEK_BAR("seek_bar", DefaultPlayerSection.PROGRESS, DefaultPlayerVisibilityRule.REQUIRED),
    ELAPSED_TIME("elapsed_time", DefaultPlayerSection.PROGRESS, DefaultPlayerVisibilityRule.OPTIONAL),
    TOTAL_TIME("total_time", DefaultPlayerSection.PROGRESS, DefaultPlayerVisibilityRule.OPTIONAL),
    // Modes stay required until an accessible alternative is implemented in a later session.
    SHUFFLE("shuffle", DefaultPlayerSection.PLAYBACK_CONTROLS, DefaultPlayerVisibilityRule.REQUIRED),
    PREVIOUS("previous", DefaultPlayerSection.PLAYBACK_CONTROLS, DefaultPlayerVisibilityRule.REQUIRED),
    PLAY_PAUSE("play_pause", DefaultPlayerSection.PLAYBACK_CONTROLS, DefaultPlayerVisibilityRule.REQUIRED),
    NEXT("next", DefaultPlayerSection.PLAYBACK_CONTROLS, DefaultPlayerVisibilityRule.REQUIRED),
    REPEAT("repeat", DefaultPlayerSection.PLAYBACK_CONTROLS, DefaultPlayerVisibilityRule.REQUIRED);

    companion object {
        fun fromId(id: String?): DefaultPlayerElement? = entries.firstOrNull { it.id == id }
    }
}

/** Supplied by a future runtime adapter, never saved as a device-specific layout preference. */
enum class DefaultPlayerLayoutProfile(val id: String) {
    VERTICAL("vertical"),
    BALANCED("balanced"),
    WIDE_WAVEFORM("wide_waveform");

    companion object {
        /** An unsupported presentation receives the conservative vertical semantic mapping. */
        fun fromId(id: String?): DefaultPlayerLayoutProfile =
            entries.firstOrNull { it.id == id } ?: VERTICAL
    }
}

data class DefaultPlayerSectionPlacement(
    val section: DefaultPlayerSection,
    val region: DefaultPlayerRegion
)

/**
 * Normalized user intent. List order is the canonical vertical order; horizontal profiles keep
 * the relative order of details and route artwork to its bounded leading/trailing region.
 * Every section has one entry, even when its optional children are all hidden. Visibility,
 * rather than omission from this list, expresses hiding. Backgrounds and safe areas are not sections.
 *
 * Construct through legacyEquivalent or normalizeDefaultPlayerLayout. Collections are detached
 * and unmodifiable so configuration snapshots cannot share mutable editor collections.
 */
class DefaultPlayerLayoutConfiguration internal constructor(
    sections: List<DefaultPlayerSectionPlacement>,
    hiddenElements: Set<DefaultPlayerElement>
) {
    val schemaVersion: Int get() = DEFAULT_PLAYER_LAYOUT_SCHEMA_VERSION
    val sections: List<DefaultPlayerSectionPlacement> = Collections.unmodifiableList(sections.toList())
    val hiddenElements: Set<DefaultPlayerElement> =
        Collections.unmodifiableSet(LinkedHashSet(hiddenElements))

    /** The badge value is supplied from appearance on each interpretation, never copied into layout. */
    fun isVisible(element: DefaultPlayerElement, showAudioQualityBadge: Boolean): Boolean =
        when (element.visibilityRule) {
            DefaultPlayerVisibilityRule.REQUIRED -> true
            DefaultPlayerVisibilityRule.APPEARANCE_OWNED -> showAudioQualityBadge
            DefaultPlayerVisibilityRule.OPTIONAL -> element !in hiddenElements
        }

    fun visibleElements(
        section: DefaultPlayerSection,
        showAudioQualityBadge: Boolean
    ): List<DefaultPlayerElement> = section.elements.filter { isVisible(it, showAudioQualityBadge) }

    /**
     * Pure semantic mapping, not measurement or rendering. Empty optional sections/regions have
     * no entries. This never mutates canonical intent when a runtime profile falls back.
     * The future renderer must omit these sections and their gaps, not retain transparent slots.
     */
    fun sectionsFor(
        profile: DefaultPlayerLayoutProfile,
        showAudioQualityBadge: Boolean
    ): List<DefaultPlayerSectionPlacement> = sections.mapNotNull { placement ->
        if (visibleElements(placement.section, showAudioQualityBadge).isEmpty()) {
            null
        } else {
            placement.copy(region = when {
                profile == DefaultPlayerLayoutProfile.VERTICAL -> DefaultPlayerRegion.CONTENT
                placement.section == DefaultPlayerSection.ARTWORK -> placement.region
                profile == DefaultPlayerLayoutProfile.WIDE_WAVEFORM &&
                    placement.section == DefaultPlayerSection.PROGRESS -> DefaultPlayerRegion.LOWER_PROGRESS
                else -> DefaultPlayerRegion.CONTENT
            })
        }
    }

    /**
     * Canonical boundary value for normalization/idempotence, not a lossless storage round trip.
     * Unknown source data is absent here; retain the original source when persistence is introduced.
     */
    fun toRequest(): DefaultPlayerLayoutRequest = DefaultPlayerLayoutRequest(
        schemaVersion = schemaVersion,
        sections = sections.map { DefaultPlayerSectionRequest(it.section.id, it.region.id) },
        hiddenElementIds = DefaultPlayerElement.entries.filter { it in hiddenElements }.map { it.id }
    )

    override fun equals(other: Any?): Boolean = other is DefaultPlayerLayoutConfiguration &&
        sections == other.sections && hiddenElements == other.hiddenElements

    override fun hashCode(): Int = 31 * sections.hashCode() + hiddenElements.hashCode()

    override fun toString(): String =
        "DefaultPlayerLayoutConfiguration(sections=$sections, hiddenElements=$hiddenElements)"

    companion object {
        /** Matches 1.3.0 section structure; appearance still decides whether the badge is shown. */
        fun legacyEquivalent(): DefaultPlayerLayoutConfiguration =
            DefaultPlayerLayoutConfiguration(legacyDefaultPlayerSections(), emptySet())
    }
}

internal fun legacyDefaultPlayerSections(): List<DefaultPlayerSectionPlacement> = listOf(
    DefaultPlayerSectionPlacement(DefaultPlayerSection.ARTWORK, DefaultPlayerRegion.ARTWORK_LEADING),
    DefaultPlayerSectionPlacement(DefaultPlayerSection.METADATA, DefaultPlayerRegion.CONTENT),
    DefaultPlayerSectionPlacement(DefaultPlayerSection.UTILITY_ACTIONS, DefaultPlayerRegion.CONTENT),
    DefaultPlayerSectionPlacement(DefaultPlayerSection.PROGRESS, DefaultPlayerRegion.CONTENT),
    DefaultPlayerSectionPlacement(DefaultPlayerSection.PLAYBACK_CONTROLS, DefaultPlayerRegion.CONTENT)
)
