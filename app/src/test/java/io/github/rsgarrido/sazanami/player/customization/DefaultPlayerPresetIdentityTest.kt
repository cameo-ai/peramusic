package io.github.rsgarrido.sazanami.player.customization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlayerPresetIdentityTest {
    @Test
    fun builtInIdsAreStableAndUnknownOrLocalizedNamesDoNotResolve() {
        assertEquals(listOf("default", "artwork_focus", "minimal", "colorful"),
            DefaultPlayerBuiltInPreset.entries.map { it.id })
        DefaultPlayerBuiltInPreset.entries.forEach { assertEquals(it, DefaultPlayerBuiltInPreset.fromId(it.id)) }
        assertNull(DefaultPlayerBuiltInPreset.fromId("Artwork Focus"))
        assertNull(DefaultPlayerBuiltInPreset.fromId("future"))
        assertNull(DefaultPlayerBuiltInPreset.fromId(null))
    }

    @Test
    fun onlyUserIdentityIsUserCreatedEvenWhenItsIdMatchesABuiltIn() {
        val builtIn = DefaultPlayerPresetIdentity.BuiltIn(DefaultPlayerBuiltInPreset.DEFAULT)
        val user = DefaultPlayerPresetIdentity.User("default")
        assertFalse(DefaultPlayerPresetIdentity.MyPlayer.isUserCreated)
        DefaultPlayerBuiltInPreset.entries.forEach {
            assertFalse(DefaultPlayerPresetIdentity.BuiltIn(it).isUserCreated)
        }
        assertTrue(user.isUserCreated)
        assertNotEquals(builtIn, user)
        assertNotEquals(DefaultPlayerPresetIdentity.MyPlayer, DefaultPlayerPresetIdentity.User("my_player"))
        assertEquals(user, DefaultPlayerPresetIdentity.User("default"))
        assertNotEquals(user, DefaultPlayerPresetIdentity.User("Default"))
    }

    @Test
    fun userIdsCannotBeBlankOrSilentlyTrimmed() {
        listOf("", " ", " id", "id ").forEach { id ->
            assertThrows(IllegalArgumentException::class.java) { DefaultPlayerPresetIdentity.User(id) }
        }
    }

    @Test
    fun namesAreTrimmedAndLengthValidatedWithoutTruncation() {
        assertEquals("Night", DefaultPlayerPresetConstraints.normalizedNameOrNull("  Night  "))
        assertNull(DefaultPlayerPresetConstraints.normalizedNameOrNull(" \n\t "))
        assertEquals("x".repeat(40), DefaultPlayerPresetConstraints.normalizedNameOrNull("x".repeat(40)))
        assertNull(DefaultPlayerPresetConstraints.normalizedNameOrNull("x".repeat(41)))
        val wave = "\uD83C\uDF0A"
        assertEquals(wave.repeat(40), DefaultPlayerPresetConstraints.normalizedNameOrNull(wave.repeat(40)))
        assertNull(DefaultPlayerPresetConstraints.normalizedNameOrNull(wave.repeat(41)))
    }

    @Test
    fun duplicateComparisonIgnoresOuterWhitespaceAndCaseButPreservesInternalWhitespace() {
        assertFalse(DefaultPlayerPresetConstraints.isNameAvailable(" night ", listOf("NIGHT")))
        assertFalse(DefaultPlayerPresetConstraints.isNameAvailable("MIX", listOf(" mix ")))
        assertTrue(DefaultPlayerPresetConstraints.isNameAvailable("Road  Trip", listOf("Road Trip")))
        assertTrue(DefaultPlayerPresetConstraints.isNameAvailable("Night", emptyList()))
        assertFalse(DefaultPlayerPresetConstraints.isNameAvailable(" ", emptyList()))
        assertFalse(DefaultPlayerPresetConstraints.isNameAvailable("x".repeat(41), emptyList()))
        assertTrue(DefaultPlayerPresetConstraints.isNameAvailable("\u00e9", listOf("e\u0301")))
    }

    @Test
    fun creationAllowsTwentyUserPresetsAndRejectsInvalidCounts() {
        assertTrue(DefaultPlayerPresetConstraints.canCreate(0))
        assertTrue(DefaultPlayerPresetConstraints.canCreate(19))
        assertFalse(DefaultPlayerPresetConstraints.canCreate(20))
        assertFalse(DefaultPlayerPresetConstraints.canCreate(21))
        assertFalse(DefaultPlayerPresetConstraints.canCreate(-1))
    }
}
