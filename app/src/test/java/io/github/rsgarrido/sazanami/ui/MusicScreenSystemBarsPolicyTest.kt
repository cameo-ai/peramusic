package io.github.rsgarrido.sazanami.ui

import io.github.rsgarrido.sazanami.data.PlayerTheme
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.rsgarrido.sazanami.ui.player.SystemBarPresentation
import io.github.rsgarrido.sazanami.ui.player.PlayerPresentationIdentity
import io.github.rsgarrido.sazanami.ui.player.PlayerSystemBarVisibility.Immersive
import io.github.rsgarrido.sazanami.ui.player.PlayerSystemBarVisibility.Ordinary
import io.github.rsgarrido.sazanami.ui.player.PlayerSystemBarVisibility.StatusBarHidden
import io.github.rsgarrido.sazanami.ui.player.resolvePlayerPresentation
import io.github.rsgarrido.sazanami.ui.player.theme.defaultTokens
import io.github.rsgarrido.sazanami.ui.player.applySystemBarPresentation
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify

class MusicScreenSystemBarsPolicyTest {
    @Test fun defaultStatusBarFollowsTheAppliedAppearanceOnlyWhileOwningTheWindow() {
        val hidden = ModernPlayerAppearance.Default.copy(showStatusBar = false)
        fun policy(expanded: Boolean = true, settled: Boolean = true, settings: Boolean = false,
            lyrics: Boolean = false, song: Boolean = true, appearance: ModernPlayerAppearance = hidden) =
            playerSystemBarPolicy(PlayerPresentationIdentity.Existing(PlayerTheme.DEFAULT), expanded, settled,
                song, isLyricsVisible = false, lyricsComposed = lyrics, appliedDefaultAppearance = appearance,
                defaultWindowAllowed = !settings, playerDrawsBehindStatusBar = true)

        assertEquals(PlayerSystemBarPolicy(StatusBarHidden, SystemBarSurface.MODERN_PLAYER), policy())
        assertEquals(Ordinary, policy(appearance = hidden.copy(showStatusBar = true)).visibility)
        assertEquals(Ordinary, policy(expanded = false).visibility)
        assertEquals(Ordinary, policy(settled = false).visibility)
        assertEquals(PlayerSystemBarPolicy(Ordinary, SystemBarSurface.SHELL), policy(settings = true))
        assertEquals(PlayerSystemBarPolicy(Ordinary, SystemBarSurface.SHELL), policy(song = false))
        assertEquals(PlayerSystemBarPolicy(Ordinary, SystemBarSurface.LYRICS), policy(lyrics = true))
        assertEquals(StatusBarHidden, policy().visibility)
    }

    @Test fun resolvedRetroOverrideKeepsImmersionWithEitherDefaultPreference() {
        for (identity in listOf(PlayerPresentationIdentity.PocketAdvance, PlayerPresentationIdentity.PocketHorizon,
            PlayerPresentationIdentity.Existing(PlayerTheme.CLASSIC_WHEEL))) {
            for (showStatusBar in listOf(false, true)) {
                fun policy(lyrics: Boolean) = playerSystemBarPolicy(identity, isExpanded = true, settledExpanded = true,
                    hasSong = true, isLyricsVisible = lyrics, lyricsComposed = lyrics,
                    appliedDefaultAppearance = ModernPlayerAppearance.Default.copy(showStatusBar = showStatusBar),
                    defaultWindowAllowed = true, playerDrawsBehindStatusBar = true)
                assertEquals(Immersive, policy(lyrics = false).visibility)
                assertEquals(Ordinary, policy(lyrics = true).visibility)
            }
        }
    }

    @Test fun lightPlayerBackgroundAndShellBandOverrideStatusIconsIndependentlyOfNavigation() {
        val appearance = ModernPlayerAppearance.Default
        val light = appearance.copy(background = appearance.background.copy(
            style = ModernBackgroundStyle.SOLID_COLOR, solidColorArgb = 0xFFFFFFFFL))
        fun policy(playerOwnsBand: Boolean, immersiveForeground: Boolean = false) = playerSystemBarPolicy(
            PlayerPresentationIdentity.Existing(PlayerTheme.DEFAULT), true, true, true,
            isLyricsVisible = false, lyricsComposed = false, appliedDefaultAppearance = light,
            defaultWindowAllowed = true, playerDrawsBehindStatusBar = playerOwnsBand,
            immersiveArtworkUnderStatusBar = immersiveForeground
        )
        val player = policy(true).surface
        assertTrue(shouldUseDarkStatusBarIcons(shellIsDark = true, player))
        assertFalse(shouldUseDarkSystemBarIcons(shellIsDark = false, player))
        val immersive = policy(true, immersiveForeground = true)
        assertEquals(Ordinary, immersive.visibility)
        assertFalse(shouldUseDarkStatusBarIcons(shellIsDark = true, immersive.surface))
        assertFalse(shouldUseDarkSystemBarIcons(shellIsDark = false, immersive.surface))
        val shellBand = policy(false).surface
        assertFalse(shouldUseDarkStatusBarIcons(shellIsDark = true, shellBand))
        assertTrue(shouldUseDarkStatusBarIcons(shellIsDark = false, shellBand))
        assertFalse(shouldUseDarkSystemBarIcons(shellIsDark = false, shellBand))
        assertFalse(shouldUseDarkStatusBarIcons(shellIsDark = false, SystemBarSurface.LYRICS))
        assertTrue(shouldUseDarkStatusBarIcons(shellIsDark = false, SystemBarSurface.SHELL))
    }

    @Test fun `pocket advance owns its expanded system bar surface and yields to lyrics`() {
        val identity = PlayerPresentationIdentity.PocketAdvance
        assertEquals(SystemBarSurface.SHELL, playerSystemBarSurface(identity, false, true, false))
        assertEquals(SystemBarSurface.SHELL, playerSystemBarSurface(identity, true, false, false))
        assertEquals(SystemBarSurface.MODERN_PLAYER, playerSystemBarSurface(identity, true, true, false))
        assertEquals(SystemBarSurface.LYRICS, playerSystemBarSurface(identity, true, true, true))
        assertTrue(shouldUseImmersivePlayerSystemBars(identity, true, false))
        assertFalse(shouldUseImmersivePlayerSystemBars(identity, false, false))
        assertFalse(shouldUseImmersivePlayerSystemBars(identity, true, true))
    }

    @Test fun `resolved existing players retain system bar policy at every presentation boundary`() {
        PlayerTheme.entries.forEach { theme ->
            val identity = resolvePlayerPresentation(theme, theme.defaultTokens()).identity
            listOf(false, true).forEach { expanded ->
                listOf(false, true).forEach { lyrics ->
                    assertEquals(shouldUseImmersivePlayerSystemBars(theme, expanded, lyrics),
                        shouldUseImmersivePlayerSystemBars(identity, expanded, lyrics))
                    listOf(false, true).forEach { hasSong ->
                        assertEquals(playerSystemBarSurface(theme, expanded, hasSong, lyrics),
                            playerSystemBarSurface(identity, expanded, hasSong, lyrics))
                    }
                }
            }
        }
    }

    @Test fun `dialog preserves hidden bars and transient swipe behavior`() {
        val controller = mock(WindowInsetsControllerCompat::class.java)
        val presentation = SystemBarPresentation(false, false,
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE, false, false)
        applySystemBarPresentation(controller, presentation)
        verify(controller).hide(WindowInsetsCompat.Type.statusBars())
        verify(controller).hide(WindowInsetsCompat.Type.navigationBars())
        verify(controller, never()).show(WindowInsetsCompat.Type.statusBars())
        verify(controller, never()).show(WindowInsetsCompat.Type.navigationBars())
        verify(controller).systemBarsBehavior = presentation.behavior
    }

    @Test fun `dialog preserves visible and independently hidden bars`() {
        val visible = mock(WindowInsetsControllerCompat::class.java)
        applySystemBarPresentation(visible, SystemBarPresentation(true, true, 1, true, true))
        verify(visible).show(WindowInsetsCompat.Type.statusBars())
        verify(visible).show(WindowInsetsCompat.Type.navigationBars())
        verify(visible, never()).hide(WindowInsetsCompat.Type.statusBars())
        verify(visible, never()).hide(WindowInsetsCompat.Type.navigationBars())
        val mixed = mock(WindowInsetsControllerCompat::class.java)
        applySystemBarPresentation(mixed, SystemBarPresentation(true, false, 1, false, false))
        verify(mixed).show(WindowInsetsCompat.Type.statusBars())
        verify(mixed).hide(WindowInsetsCompat.Type.navigationBars())
    }

    @Test fun `retro rack uses immersive bars only while expanded player owns presentation`() {
        assertTrue(shouldUseImmersivePlayerSystemBars(PlayerTheme.RETRO_RACK, true, false))
        assertFalse(shouldUseImmersivePlayerSystemBars(PlayerTheme.RETRO_RACK, false, false))
        assertFalse(shouldUseImmersivePlayerSystemBars(PlayerTheme.RETRO_RACK, true, true))
    }

    @Test fun `default and classic wheel retain their existing system bar policies`() {
        assertFalse(shouldUseImmersivePlayerSystemBars(PlayerTheme.DEFAULT, true, false))
        assertTrue(shouldUseImmersivePlayerSystemBars(PlayerTheme.CLASSIC_WHEEL, true, false))
        assertFalse(shouldUseImmersivePlayerSystemBars(PlayerTheme.CLASSIC_WHEEL, false, false))
    }
}
