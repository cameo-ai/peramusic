package io.github.rsgarrido.sazanami.data.preferences

import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerBuiltInPreset
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerElement
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.BuiltIn
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerPresetIdentity.User
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerRegion
import io.github.rsgarrido.sazanami.player.customization.DefaultPlayerSection
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkBorderColorMode
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkBorderThickness
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkCornerRounding
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkFit
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkShadow
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkShape
import io.github.rsgarrido.sazanami.ui.player.modern.ModernArtworkSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBackgroundStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernBlurStrength
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlAccent
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlDistribution
import io.github.rsgarrido.sazanami.ui.player.modern.ModernDurationDisplay
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayPauseEmphasis
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTimingPlacement
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTimingSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernControlStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernCustomGradientAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernDimmingStrength
import io.github.rsgarrido.sazanami.ui.player.modern.ModernGradientDirection
import io.github.rsgarrido.sazanami.ui.player.modern.ModernLayoutAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernLayoutDensity
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataAlignment
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataSize
import io.github.rsgarrido.sazanami.ui.player.modern.ModernMetadataSpacing
import io.github.rsgarrido.sazanami.ui.player.modern.ModernPlayerAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarAppearance
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarColorMode
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSeekbarStyle
import io.github.rsgarrido.sazanami.ui.player.modern.ModernSecondaryMetadataEmphasis
import io.github.rsgarrido.sazanami.ui.player.modern.ModernTitleWeight
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformDensity
import io.github.rsgarrido.sazanami.ui.player.modern.ModernWaveformSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultPlayerPresetCodecTest {
    @Test fun independentlyWrittenFixturePreservesEveryAppearanceValueAndCanonicalStructure() {
        val storage = writable(catalogJson())
        val selection = storage.catalog.state.selectedPreset
        assertEquals(User("default"), selection.identity)
        assertEquals(User("default"), storage.catalog.legacySlot)
        assertEquals("夜 🌊", storage.catalog.state.customPresets.single().name)
        assertEquals(
            ModernPlayerAppearance(
                ModernSeekbarAppearance(ModernSeekbarStyle.SEGMENTED, ModernWaveformSize.TALL,
                    ModernWaveformDensity.SPARSE, ModernSeekbarColorMode.APP_ACCENT),
                ModernBackgroundAppearance(ModernBackgroundStyle.SOLID_COLOR, ModernBlurStrength.HIGH,
                    ModernDimmingStrength.LOW, 0xFF123456L),
                ModernArtworkAppearance(ModernArtworkShape.EXTRA_ROUNDED, ModernArtworkSize.LARGE,
                    ModernArtworkFit.SHOW_FULL, ModernArtworkShadow.STRONG),
                ModernControlAppearance(ModernControlStyle.TONAL, ModernControlSize.LARGE, ModernControlAccent.ALBUM_DERIVED),
                ModernLayoutAppearance(ModernLayoutDensity.RELAXED, ModernMetadataAlignment.CENTER, false)
            ),
            selection.configuration.appearance
        )
        assertEquals(listOf(DefaultPlayerSection.PROGRESS, DefaultPlayerSection.METADATA, DefaultPlayerSection.ARTWORK,
            DefaultPlayerSection.UTILITY_ACTIONS, DefaultPlayerSection.PLAYBACK_CONTROLS),
            selection.configuration.layout.sections.map { it.section })
        assertEquals(DefaultPlayerRegion.ARTWORK_TRAILING,
            selection.configuration.layout.sections.single { it.section == DefaultPlayerSection.ARTWORK }.region)
        assertEquals(setOf(DefaultPlayerElement.ARTWORK, DefaultPlayerElement.TITLE, DefaultPlayerElement.ARTIST,
            DefaultPlayerElement.TOTAL_TIME), selection.configuration.layout.hiddenElements)
        assertFalse(storage.recoveredSelection)

        val reencoded = DefaultPlayerPresetCodec.encode(storage.catalog)
        assertEquals(storage, DefaultPlayerPresetCodec.decode(reencoded))
        assertTrue(reencoded.toString().contains("\"selected\":{\"kind\":\"custom\",\"id\":\"default\"}"))
    }

    @Test fun builtInSelectionAndCustomIdsRemainDistinctAndInsertionOrderSurvivesEncoding() {
        val second = record.replace("\"default\"", "\"second\"").replace("夜 🌊", "Second")
        val raw = catalogJson("$second,$record", selected = """{"kind":"builtin","id":"default"}""")
        val catalog = writable(raw).catalog
        assertEquals(BuiltIn(DefaultPlayerBuiltInPreset.DEFAULT), catalog.state.selectedIdentity)
        assertEquals(listOf(User("second"), User("default")), catalog.state.customPresets.map { it.identity })
        assertEquals(catalog, writable(DefaultPlayerPresetCodec.encode(catalog).toString()).catalog)
    }

    @Test fun absenceEmptyAndRepairableSelectionHaveDifferentInterpretations() {
        assertEquals(DefaultPlayerPresetStorage.Uninitialized, DefaultPlayerPresetCodec.decode(null as String?))
        val empty = writable(catalogJson(records = "", selected = """{"kind":"builtin","id":"default"}"""))
        assertTrue(empty.catalog.state.customPresets.isEmpty())
        assertFalse(empty.recoveredSelection)
        val noSelection = writable("""{"formatVersion":1,"customPresets":[""" + record + "]}")
        assertTrue(noSelection.recoveredSelection)
        assertEquals(empty.catalog.state.selectedIdentity, noSelection.catalog.state.selectedIdentity)
        assertEquals(User("default"), noSelection.catalog.state.customPresets.single().identity)
        assertTrue(writable(catalogJson(selected = """{"kind":"custom","id":"deleted"}""")).recoveredSelection)
        val noAppearanceFields = writable(catalogJson(presetRecord("{}")))
        assertFalse(noAppearanceFields.recoveredSelection)
        val selected = noAppearanceFields.catalog.state.selectedPreset
        assertEquals(User("default"), selected.identity)
        assertEquals(ModernPlayerAppearance.Default, selected.configuration.appearance)
    }

    @Test fun malformedAndFuturePayloadsAreNeverWritable() {
        assertEquals(DefaultPlayerPresetStorage.Reason.MALFORMED, readOnly("[").reason)
        assertEquals(DefaultPlayerPresetStorage.Reason.MALFORMED, readOnly("""{"formatVersion":1}""").reason)
        val future = readOnly(catalogJson().replace("\"formatVersion\":1", "\"formatVersion\":85"))
        assertEquals(DefaultPlayerPresetStorage.Reason.UNSUPPORTED_FORMAT, future.reason)
        assertEquals(85, future.formatVersion)
    }

    @Test fun missingStatusBarFieldDefaultsToShownAndExplicitValuesRoundTrip() {
        val historical = writable(catalogJson())
        assertTrue(historical.catalog.state.selectedPreset.configuration.appearance.showStatusBar)
        for (shown in listOf(true, false)) {
            val raw = catalogJson(presetRecord(appearance.dropLast(1) + ""","showStatusBar":$shown}"""))
            val decoded = writable(raw).catalog
            assertEquals(shown, decoded.state.selectedPreset.configuration.appearance.showStatusBar)
            assertEquals(decoded, writable(DefaultPlayerPresetCodec.encode(decoded).toString()).catalog)
        }
        for (unsupported in listOf("null", "0", "\"false\"", "{}")) {
            val raw = catalogJson(presetRecord(appearance.dropLast(1) + ""","showStatusBar":$unsupported}"""))
            assertEquals(DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY, readOnly(raw).reason)
        }
    }

    @Test fun typographyOptionsRoundTripInPartialAndCombinedRecords() {
        val defaults = ModernMetadataAppearance()
        fun check(fields: String, expected: ModernMetadataAppearance) {
            val catalog = writable(catalogJson(presetRecord(fields))).catalog
            assertEquals(expected, catalog.state.selectedPreset.configuration.appearance.metadata)
            val reloaded = writable(DefaultPlayerPresetCodec.encode(catalog).toString()).catalog
            assertEquals(catalog, reloaded)
        }
        check("{}", defaults)
        for (size in ModernMetadataSize.entries)
            check("""{"metadataSize":"${size.storageValue}"}""", defaults.copy(size = size))
        for (weight in ModernTitleWeight.entries)
            check("""{"titleWeight":"${weight.storageValue}"}""", defaults.copy(titleWeight = weight))
        for (emphasis in ModernSecondaryMetadataEmphasis.entries)
            check("""{"secondaryMetadataEmphasis":"${emphasis.storageValue}"}""", defaults.copy(secondaryEmphasis = emphasis))
        for (spacing in ModernMetadataSpacing.entries)
            check("""{"metadataSpacing":"${spacing.storageValue}"}""", defaults.copy(spacing = spacing))
        check("""{"metadataSize":"large","titleWeight":"regular","secondaryMetadataEmphasis":"prominent","metadataSpacing":"spacious","showStatusBar":false}""",
            ModernMetadataAppearance(ModernMetadataSize.LARGE, ModernTitleWeight.REGULAR,
                ModernSecondaryMetadataEmphasis.PROMINENT, ModernMetadataSpacing.SPACIOUS))
        for (field in listOf("metadataSize", "titleWeight", "secondaryMetadataEmphasis", "metadataSpacing")) {
            for (unsupported in listOf("\"future\"", "null", "17")) {
                assertEquals(DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY,
                    readOnly(catalogJson(presetRecord("""{"$field":$unsupported}"""))).reason)
            }
        }
    }

    @Test fun artworkAndGradientDefaultsAndExplicitFieldsRoundTripInFormatOne() {
        val older = writable(catalogJson(presetRecord("{}"))).catalog.state.selectedPreset.configuration.appearance
        assertEquals(ModernArtworkAppearance(), older.artwork)
        assertEquals(ModernCustomGradientAppearance(), older.background.gradient)
        for (direction in ModernGradientDirection.entries) {
            val start = 0xFF123456L
            val end = 0xFFABCDEFL
            val border = 0xFFF0F0F0L
            val fields = """
                {"backgroundStyle":"custom_gradient","gradientStartColorArgb":$start,"gradientEndColorArgb":$end,
                 "gradientDirection":"${direction.storageValue}","artworkCornerRounding":"generous",
                 "artworkBorderThickness":"thick","artworkBorderColorMode":"custom","artworkBorderColorArgb":$border,
                 "showStatusBar":false,"metadataSize":"large"}
            """.trimIndent()
            val catalog = writable(catalogJson(presetRecord(fields))).catalog
            val decoded = catalog.state.selectedPreset.configuration.appearance
            assertEquals(ModernBackgroundStyle.CUSTOM_GRADIENT, decoded.background.style)
            assertEquals(ModernCustomGradientAppearance(start, end, direction), decoded.background.gradient)
            assertEquals(older.artwork.copy(
                cornerRounding = ModernArtworkCornerRounding.GENEROUS,
                borderThickness = ModernArtworkBorderThickness.THICK,
                borderColorMode = ModernArtworkBorderColorMode.CUSTOM,
                borderColorArgb = border
            ), decoded.artwork)
            assertFalse(decoded.showStatusBar)
            assertEquals(ModernMetadataSize.LARGE, decoded.metadata.size)
            assertEquals(catalog, writable(DefaultPlayerPresetCodec.encode(catalog).toString()).catalog)
        }
        fun check(field: String, value: String, read: (ModernArtworkAppearance) -> String) {
            val catalog = writable(catalogJson(presetRecord("""{"$field":"$value"}"""))).catalog
            assertEquals(value, read(catalog.state.selectedPreset.configuration.appearance.artwork))
            assertEquals(catalog, writable(DefaultPlayerPresetCodec.encode(catalog).toString()).catalog)
        }
        for (rounding in ModernArtworkCornerRounding.entries)
            check("artworkCornerRounding", rounding.storageValue) { it.cornerRounding.storageValue }
        for (thickness in ModernArtworkBorderThickness.entries)
            check("artworkBorderThickness", thickness.storageValue) { it.borderThickness.storageValue }
        for (mode in ModernArtworkBorderColorMode.entries)
            check("artworkBorderColorMode", mode.storageValue) { it.borderColorMode.storageValue }
    }

    @Test fun futureArtworkAndGradientValuesCannotBeRewrittenByOrdinaryOperations() {
        for (fields in listOf(
            """{"artworkCornerRounding":"future"}""",
            """{"artworkBorderThickness":"future"}""",
            """{"artworkBorderColorMode":"future"}""",
            """{"artworkBorderColorArgb":-1}""",
            """{"gradientDirection":"future"}""",
            """{"gradientStartColorArgb":16777215}""",
            """{"gradientEndColorArgb":"#FF123456"}""",
            """{"backgroundStyle":"custom_gradient","futureGradientSettings":{}}"""
        )) {
            val result = readOnly(catalogJson(presetRecord(fields)))
            assertEquals(fields, DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY, result.reason)
        }
    }

    @Test fun immersiveArtworkFieldsRoundTripWithDefaultsAndFutureValueProtection() {
        val inherited = writable(catalogJson(presetRecord("{}"))).catalog.state.selectedPreset.configuration.appearance.artwork
        assertEquals(ModernPlayerAppearance.Default.artwork, inherited)
        val fields = """{"artworkPresentation":"immersive","immersiveArtworkCoverage":"extended","immersiveArtworkFade":"long",
            "artworkShape":"square","artworkBorderThickness":"thick","artworkBorderColorArgb":4279312947}"""
        val current = writable(catalogJson(presetRecord(fields))).catalog
        val canonical = DefaultPlayerPresetCodec.encode(current).toString()
        assertTrue(canonical.contains(""""artworkPresentation":"immersive""""))
        assertTrue(canonical.contains(""""immersiveArtworkCoverage":"extended""""))
        assertTrue(canonical.contains(""""immersiveArtworkFade":"long""""))
        assertEquals(current, writable(canonical).catalog)
        for (key in listOf("artworkPresentation", "immersiveArtworkCoverage", "immersiveArtworkFade")) {
            val future = readOnly(catalogJson(presetRecord("""{"$key":"future"}""")))
            assertEquals(key, DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY, future.reason)
        }
    }

    @Test fun transportFieldsAndStylesRoundTripWithCompatibleDefaultsAndUnknownValueProtection() {
        fun check(field: String, values: List<String>, fallback: String, read: (ModernPlayerAppearance) -> String) {
            assertEquals(fallback, read(writable(catalogJson(presetRecord("{}"))).catalog.state.selectedPreset.configuration.appearance))
            for (value in values) {
                val catalog = writable(catalogJson(presetRecord("""{"$field":"$value"}"""))).catalog
                assertEquals(value, read(catalog.state.selectedPreset.configuration.appearance))
                assertEquals(catalog, writable(DefaultPlayerPresetCodec.encode(catalog).toString()).catalog)
            }
            val future = readOnly(catalogJson(presetRecord("""{"$field":"unsupported_future_value"}""")))
            assertEquals(field, DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY, future.reason)
        }
        check("playPauseEmphasis", ModernPlayPauseEmphasis.entries.map { it.storageValue }, "standard") { it.controls.emphasis.storageValue }
        check("controlDistribution", ModernControlDistribution.entries.map { it.storageValue }, "standard") { it.controls.distribution.storageValue }
        check("durationDisplay", ModernDurationDisplay.entries.map { it.storageValue }, "total") { it.seekbar.durationDisplay.storageValue }
        check("timingSize", ModernTimingSize.entries.map { it.storageValue }, "standard") { it.seekbar.timingSize.storageValue }
        check("timingPlacement", ModernTimingPlacement.entries.map { it.storageValue }, "below") { it.seekbar.timingPlacement.storageValue }
        check("seekbarStyle", listOf("stepped_rail", "dot_trail", "waveform_horizon"), "waveform_preview") { it.seekbar.style.storageValue }
        check("controlStyle", listOf("keycaps", "capsule"), "glass") { it.controls.style.storageValue }
    }

    @Test fun fifthBuiltInAndPlacementDecodeWithoutDroppingExistingReservedNames() {
        val older = presetRecord("""{"artworkPresentation":"immersive"}""").replace("夜 🌊", "Immersive")
        val legacy = writable(catalogJson(older)).catalog.state.selectedPreset.configuration.appearance.artwork
        assertEquals("below_artwork", legacy.immersiveTrackDetailsPlacement.storageValue)
        val selected = """{"kind":"builtin","id":"immersive"}"""
        val record = older.replace(""""artworkPresentation":"immersive"""",
            """"artworkPresentation":"immersive","immersiveTrackDetailsPlacement":"over_fade"""")
        val catalog = writable(catalogJson(record, selected)).catalog
        assertEquals(BuiltIn(DefaultPlayerBuiltInPreset.IMMERSIVE), catalog.state.selectedIdentity)
        val custom = catalog.state.customPresets.single()
        assertEquals(User("default"), custom.identity)
        assertEquals("Immersive", custom.name)
        assertEquals("over_fade", custom.configuration.appearance.artwork.immersiveTrackDetailsPlacement.storageValue)
        assertEquals(catalog, writable(DefaultPlayerPresetCodec.encode(catalog).toString()).catalog)
        assertEquals(DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY,
            readOnly(catalogJson(record.replace("over_fade", "future_placement"), selected)).reason)
        assertEquals(DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY,
            readOnly(catalogJson(record, selected.replace("immersive", "future_builtin"))).reason)
    }

    @Test fun lossyRecoveryRetainsAnInterpretationButRejectsCanonicalRewrite() {
        val duplicateName = record.replace("\"default\"", "\"another\"")
        val inputs = listOf(
            catalogJson("$record,$record"),
            catalogJson("$record,$duplicateName"),
            catalogJson("$record,17"),
            catalogJson("$record,${record.replace("\"default\"", "\" invalid\"")}"),
            catalogJson(record.replace("\"segmented\"", "\"future_style\"")),
            catalogJson(record.replace("\"schemaVersion\":1", "\"schemaVersion\":8")),
            catalogJson(record.replace("\"progress\"", "\"future_section\"")),
            catalogJson(record.replace("\"total_time\"", "\"future_element\"")),
            catalogJson(record.replace("\"solidColorArgb\"", "\"unknownField\"")),
            catalogJson(selected = """{"kind":"future","id":"default"}""")
        )
        inputs.forEach { source ->
            val blocked = readOnly(source)
            assertEquals(DefaultPlayerPresetStorage.Reason.LOSSY_RECOVERY, blocked.reason)
            assertEquals(User("default"), requireNotNull(blocked.safeState).customPresets.single().identity)
        }
    }

    private fun writable(raw: String) = DefaultPlayerPresetCodec.decode(raw) as DefaultPlayerPresetStorage.Writable
    private fun readOnly(raw: String) = DefaultPlayerPresetCodec.decode(raw) as DefaultPlayerPresetStorage.ReadOnly

    private fun catalogJson(
        records: String = record,
        selected: String = """{"kind":"custom","id":"default"}"""
    ) = """{"formatVersion":1,"customPresets":[$records],"selected":$selected}"""

    private val appearance = """
        {"seekbarStyle":"segmented","waveformSize":"tall","waveformDensity":"sparse","seekbarColorMode":"app_accent",
         "backgroundStyle":"solid_color","blurStrength":"high","dimmingStrength":"low","solidColorArgb":4279383126,
         "artworkShape":"extra_rounded","artworkSize":"large","artworkFit":"show_full","artworkShadow":"strong",
         "controlStyle":"tonal","controlSize":"large","controlAccent":"album_derived","layoutDensity":"relaxed",
         "metadataAlignment":"center","showAudioQualityBadge":false}
    """.trimIndent()

    private val record = presetRecord(appearance)

    private fun presetRecord(appearanceJson: String) = """
        {"id":"default","name":"夜 🌊","appearance":$appearanceJson,"layout":{
          "schemaVersion":1,"sections":[{"sectionId":"progress","regionId":"content"},
          {"sectionId":"metadata","regionId":"content"},{"sectionId":"artwork","regionId":"artwork_trailing"},
          {"sectionId":"utility_actions","regionId":"content"},{"sectionId":"playback_controls","regionId":"content"}],
          "hiddenElementIds":["artwork","title","artist","total_time"]}}
    """.trimIndent()
}
