package io.github.rsgarrido.sazanami.player.customization

/** Optional activities are idle when the host has no participating owner. */
data class DefaultPlayerStructuralActivity(
    val morphAtEndpoint: Boolean,
    val morphMoving: Boolean,
    val carouselIdle: Boolean = true,
    val seekActive: Boolean = false,
    val lyricsMoving: Boolean = false
) {
    val canApply: Boolean get() = morphAtEndpoint && !morphMoving && carouselIdle &&
        !seekActive && !lyricsMoving
}

/**
 * Latest request wins, including a request to retain the current value. No playback/navigation or
 * persistence effects. Responsive viewport changes bypass this policy.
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
        if (activity.canApply && applied != requested) applied = requested
        return applied
    }
}
