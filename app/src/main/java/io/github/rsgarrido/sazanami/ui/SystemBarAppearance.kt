package io.github.rsgarrido.sazanami.ui

import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import io.github.rsgarrido.sazanami.data.PlayerTheme
import io.github.rsgarrido.sazanami.ui.player.PlayerPresentationIdentity
import io.github.rsgarrido.sazanami.ui.player.PlayerSystemBarVisibility
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.defaultPlayerUsesDarkStatusBarIcons

internal enum class SystemBarSurface {
    SHELL,
    MODERN_PLAYER,
    MODERN_PLAYER_LIGHT_TOP,
    MODERN_PLAYER_SHELL_TOP,
    LYRICS
}

internal val LocalSystemBarSurfaceSetter =
    staticCompositionLocalOf<(SystemBarSurface) -> Unit> { {} }

@Composable
internal fun rememberSystemBarSurfaceSetter(window: Window, shellIsDark: Boolean): (SystemBarSurface) -> Unit {
    val surface = remember(window) { mutableStateOf(SystemBarSurface.SHELL) }
    SystemBarIconAppearanceEffect(window,
        darkIcons = shouldUseDarkSystemBarIcons(shellIsDark, surface.value),
        darkStatusIcons = shouldUseDarkStatusBarIcons(shellIsDark, surface.value))
    return remember(surface) { { value: SystemBarSurface -> surface.value = value } }
}

internal fun shouldUseDarkSystemBarIcons(
    shellIsDark: Boolean,
    surface: SystemBarSurface
): Boolean = !shellIsDark && surface == SystemBarSurface.SHELL

internal fun shouldUseDarkStatusBarIcons(shellIsDark: Boolean, surface: SystemBarSurface): Boolean =
    when (surface) {
        SystemBarSurface.MODERN_PLAYER_LIGHT_TOP -> true
        SystemBarSurface.MODERN_PLAYER_SHELL_TOP -> !shellIsDark
        else -> shouldUseDarkSystemBarIcons(shellIsDark, surface)
    }

internal data class PlayerSystemBarPolicy(
    val visibility: PlayerSystemBarVisibility,
    val surface: SystemBarSurface
)

internal fun playerSystemBarPolicy(
    presentation: PlayerPresentationIdentity,
    isExpanded: Boolean,
    settledExpanded: Boolean,
    hasSong: Boolean,
    isLyricsVisible: Boolean,
    lyricsComposed: Boolean,
    appliedDefaultAppearance: ModernPlayerAppearance?,
    defaultWindowAllowed: Boolean,
    playerDrawsBehindStatusBar: Boolean,
    immersiveArtworkUnderStatusBar: Boolean = false
): PlayerSystemBarPolicy {
    val ordinary = PlayerSystemBarVisibility.Ordinary
    val lyricsVisible = isLyricsVisible || lyricsComposed
    if (presentation == PlayerPresentationIdentity.Existing(PlayerTheme.DEFAULT) && appliedDefaultAppearance != null) {
        return when {
            !defaultWindowAllowed || !isExpanded || !hasSong ->
                PlayerSystemBarPolicy(ordinary, SystemBarSurface.SHELL)
            lyricsVisible -> PlayerSystemBarPolicy(ordinary, SystemBarSurface.LYRICS)
            !settledExpanded -> PlayerSystemBarPolicy(ordinary, SystemBarSurface.MODERN_PLAYER_SHELL_TOP)
            else -> {
                val surface = when {
                    !playerDrawsBehindStatusBar -> SystemBarSurface.MODERN_PLAYER_SHELL_TOP
                    immersiveArtworkUnderStatusBar -> SystemBarSurface.MODERN_PLAYER
                    defaultPlayerUsesDarkStatusBarIcons(appliedDefaultAppearance.background) ->
                        SystemBarSurface.MODERN_PLAYER_LIGHT_TOP
                    else -> SystemBarSurface.MODERN_PLAYER
                }
                val visibility = if (appliedDefaultAppearance.showStatusBar) ordinary
                    else PlayerSystemBarVisibility.StatusBarHidden
                PlayerSystemBarPolicy(visibility, surface)
            }
        }
    }
    val visibility = if (shouldUseImmersivePlayerSystemBars(presentation, isExpanded, isLyricsVisible))
        PlayerSystemBarVisibility.Immersive else ordinary
    return PlayerSystemBarPolicy(visibility, playerSystemBarSurface(presentation, isExpanded, hasSong, lyricsVisible))
}

internal fun playerSystemBarSurface(
    presentation: PlayerPresentationIdentity,
    isExpanded: Boolean,
    hasSong: Boolean,
    lyricsVisible: Boolean
): SystemBarSurface = when (presentation) {
    is PlayerPresentationIdentity.Existing -> playerSystemBarSurface(
        presentation.theme, isExpanded, hasSong, lyricsVisible
    )
    PlayerPresentationIdentity.PocketAdvance, PlayerPresentationIdentity.PocketHorizon -> when {
        !isExpanded || !hasSong -> SystemBarSurface.SHELL
        lyricsVisible -> SystemBarSurface.LYRICS
        else -> SystemBarSurface.MODERN_PLAYER
    }
}

internal fun playerSystemBarSurface(
    theme: PlayerTheme,
    isExpanded: Boolean,
    hasSong: Boolean,
    lyricsVisible: Boolean
): SystemBarSurface = when {
    !isExpanded || !hasSong -> SystemBarSurface.SHELL
    lyricsVisible -> SystemBarSurface.LYRICS
    theme == PlayerTheme.DEFAULT -> SystemBarSurface.MODERN_PLAYER
    else -> SystemBarSurface.SHELL
}

@Composable
internal fun SystemBarIconAppearanceEffect(window: Window, darkIcons: Boolean, darkStatusIcons: Boolean = darkIcons) {
    val view = LocalView.current
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            if (isAppearanceLightStatusBars != darkStatusIcons) isAppearanceLightStatusBars = darkStatusIcons
            if (isAppearanceLightNavigationBars != darkIcons) isAppearanceLightNavigationBars = darkIcons
        }
    }
}
