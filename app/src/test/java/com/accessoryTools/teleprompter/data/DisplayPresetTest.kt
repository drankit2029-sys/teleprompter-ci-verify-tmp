package com.accessoryTools.teleprompter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayPresetTest {
    @Test
    fun everyPresetHasADistinctReadableLook() {
        val looks = DisplayPreset.entries.map { it.look() }
        assertEquals(DisplayPreset.entries.size, looks.distinct().size)
        looks.forEach { look ->
            assertTrue(isReadableTextColorOn(look.textColor, look.background))
            assertTrue(look.focusFraction in StageSettings.MIN_FOCUS..StageSettings.MAX_FOCUS)
            assertTrue(look.fontSizeSp in StageSettings.MIN_FONT_SP..StageSettings.MAX_FONT_SP)
        }
    }

    @Test
    fun applyingPresetRecordsItAndIsClampedLikeOtherStageSettings() {
        val applied = StageSettings().applyDisplayPreset(DisplayPreset.OUTDOOR)
        assertEquals(DisplayPreset.OUTDOOR, applied.displayPreset)
        assertEquals(StageTextColor.WHITE, applied.textColor)
        assertEquals(StageBackground.BLACK, applied.background)
        assertTrue(applied.textOutline)
        assertTrue(applied.readingScrim)
        assertEquals(StageSettings().applyDisplayPreset(DisplayPreset.PRESENTATION).background, StageBackground.PAPER)
    }

    @Test
    fun keysRoundTripAndUnknownKeysAreIgnored() {
        DisplayPreset.entries.forEach { assertEquals(it, DisplayPreset.fromKey(it.key)) }
        assertEquals(null, DisplayPreset.fromKey("nope"))
        assertEquals(null, DisplayPreset.fromKey(null))
    }

    @Test
    fun presetSurvivesScriptJsonRoundTrip() {
        val script =
            Script(
                id = "preset-script",
                title = "Preset",
                content = "Hello world",
                createdAt = 1L,
                updatedAt = 2L,
                stage = StageSettings().applyDisplayPreset(DisplayPreset.BEAM_SPLITTER),
            )
        val restored = scriptFromJson(scriptToJson(script))
        assertEquals(DisplayPreset.BEAM_SPLITTER, restored.stage?.displayPreset)
        assertTrue(restored.stage?.mirrorHorizontal == true)
        assertFalse(restored.stage?.textOutline == true)
    }

    @Test
    fun v4StageJsonWithoutNewFieldsLoadsWithSafeDefaults() {
        val old =
            org.json.JSONObject()
                .put("fontSizeSp", 46.0)
                .put("focusFraction", 0.3)
                .put("notesHidden", false)
        val stage = jsonToStageSettings(old)
        assertEquals(null, stage.displayPreset)
        assertFalse(stage.focusLine)
        assertFalse(stage.textOutline)
        assertTrue(stage.readingScrim)
        assertEquals(0f, stage.letterSpacingEm, 0.0001f)
    }
}
