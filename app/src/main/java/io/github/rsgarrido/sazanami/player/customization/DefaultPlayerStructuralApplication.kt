package io.github.rsgarrido.sazanami.player.customization

/** Supplied by the live owners later; responsive viewport changes must bypass this policy. */
data class DefaultPlayerStructuralActivity(
    val morphAtEndpoint: Boolean,
    val morphMoving: Boolean,
    val carouselIdle: Boolean,
    val seekActive: Boolean,
    val lyricsMoving: Boolean = false
) {
    val canApply: Boolean get() = morphAtEndpoint && !morphMoving && carouselIdle &&
        !seekActive && !lyricsMoving
}

/**
 * Latest request wins, including a request to retain the current value. No playback/navigation or
 * persistence effects. Sessions 5–7 must feed actual drag/animation/scrub activity and commit the
 * returned applied value to rendering at an idle boundary. Not wired to production preferences.
 */
class DefaultPlayerStructuralApplication<T : Any>(initial: T) {
    var applied: T = initial
        private set
    private var requested: T = initial

    fun request(value: T, activity: DefaultPlayerStructuralActivity): T {
        requested = value
        return advance(activity)
    }

    fun advance(activity: DefaultPlayerStructuralActivity): T {
        if (activity.canApply) applied = requested
        return applied
    }
}
