package io.github.rsgarrido.sazanami.player.customization

/**
 * Untrusted boundary values, not a storage format or serialization adapter. String IDs let a
 * future decoder retain unknown identities in its source while requesting a safe interpretation.
 * List position expresses order; negative indices and conflicting numeric ranks are unrepresentable.
 */
data class DefaultPlayerSectionRequest(val sectionId: String, val regionId: String? = null)

data class DefaultPlayerLayoutRequest(
    val schemaVersion: Int = DEFAULT_PLAYER_LAYOUT_SCHEMA_VERSION,
    val sections: List<DefaultPlayerSectionRequest> = legacyDefaultPlayerSections().map {
        DefaultPlayerSectionRequest(it.section.id, it.region.id)
    },
    val hiddenElementIds: List<String> = emptyList()
)

data class DefaultPlayerLayoutNormalization(
    val configuration: DefaultPlayerLayoutConfiguration,
    val sourceSchemaVersion: Int
) {
    val isSupportedSchema: Boolean get() = sourceSchemaVersion == DEFAULT_PLAYER_LAYOUT_SCHEMA_VERSION
}

/**
 * Runtime interpretation ONLY. Never use this result to overwrite a stored source automatically:
 * unknown IDs and unsupported versions may contain recoverable data owned by a newer schema.
 * The caller keeps the original source; no input collection is modified here.
 *
 * Recovery rules for the supported schema:
 * - Ignore unknown sections; the first occurrence of each known section wins.
 * - Preserve that relative order, then append missing sections in legacy order.
 * - Missing/unknown/disallowed regions use the section's legacy region. Only artwork has a choice.
 * - Keep only optional hidden-element IDs, deduplicated in catalog order. Required controls and
 *   appearance-owned badge visibility cannot be overridden through layout data.
 * - Unsupported schema versions receive the complete legacy layout, explicitly flagged in the result.
 */
fun normalizeDefaultPlayerLayout(request: DefaultPlayerLayoutRequest): DefaultPlayerLayoutNormalization {
    if (request.schemaVersion != DEFAULT_PLAYER_LAYOUT_SCHEMA_VERSION) {
        return DefaultPlayerLayoutNormalization(
            DefaultPlayerLayoutConfiguration.legacyEquivalent(), request.schemaVersion
        )
    }

    val seen = mutableSetOf<DefaultPlayerSection>()
    val sections = request.sections.mapNotNull { entry ->
        val section = DefaultPlayerSection.fromId(entry.sectionId) ?: return@mapNotNull null
        if (!seen.add(section)) return@mapNotNull null
        val region = DefaultPlayerRegion.fromId(entry.regionId)
            ?.takeIf(section::acceptsIntentRegion) ?: section.defaultRegion
        DefaultPlayerSectionPlacement(section, region)
    } + legacyDefaultPlayerSections().filter { it.section !in seen }

    val requestedHidden = request.hiddenElementIds.toSet()
    val hidden = DefaultPlayerElement.entries.filter {
        it.visibilityRule == DefaultPlayerVisibilityRule.OPTIONAL && it.id in requestedHidden
    }.toSet()

    return DefaultPlayerLayoutNormalization(
        DefaultPlayerLayoutConfiguration(sections, hidden), request.schemaVersion
    )
}
