package com.accessoryTools.teleprompter.ui

import com.accessoryTools.teleprompter.data.StageBackground
import com.accessoryTools.teleprompter.data.StageTextColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-function checks for the v2 accessibility helpers (no Android runtime needed). */
class A11yHelpersTest {
    @Test
    fun touchTargetsAreNeverBelow48dp() {
        assertEquals(48, a11yTouchTarget(24))
        assertEquals(48, a11yTouchTarget(0))
        assertEquals(48, a11yTouchTarget(-10))
        assertEquals(56, a11yTouchTarget(56))
    }

    @Test
    fun fontScaleCombinesAndClamps() {
        assertEquals(1f, a11yFontScale(1f, false), 0.0001f)
        assertEquals(1.3f, a11yFontScale(1.3f, false), 0.0001f)
        assertEquals(2f, a11yFontScale(2f, false), 0.0001f)
        assertEquals(1.625f, a11yFontScale(1.3f, true), 0.0001f)
        assertEquals(2.5f, a11yFontScale(2f, true), 0.0001f)
        assertEquals(1.25f, a11yFontScale(0f, true), 0.0001f)
        assertEquals(1.25f, a11yFontScale(Float.NaN, true), 0.0001f)
    }

    @Test
    fun wcagContrastMatchesKnownPairs() {
        assertEquals(21.0, contrastRatio(0xFFFFFFFF.toInt(), 0xFF000000.toInt()), 0.01)
        assertEquals(1.0, contrastRatio(0xFF000000.toInt(), 0xFF000000.toInt()), 0.01)
        assertTrue(meetsWcagAa(0xFF000000.toInt(), 0xFFFFFFFF.toInt()))
        assertFalse(meetsWcagAa(0xFF777777.toInt(), 0xFFFFFFFF.toInt()))
        assertTrue(meetsWcagAa(0xFF767676.toInt(), 0xFFFFFFFF.toInt(), largeText = true))
    }

    @Test
    fun unsafePresetPairsAreFlagged() {
        assertNull(presetContrastWarning(StageTextColor.WARM_WHITE, StageBackground.BLACK))
        assertNull(presetContrastWarning(StageTextColor.INK, StageBackground.PAPER))
        assertEquals(
            A11y.LOW_CONTRAST_WARNING,
            presetContrastWarning(StageTextColor.WARM_WHITE, StageBackground.PAPER),
        )
        assertEquals(
            A11y.LOW_CONTRAST_WARNING,
            presetContrastWarning(StageTextColor.INK, StageBackground.BLACK),
        )
        assertNull(presetContrastWarning(StageTextColor.CUSTOM, StageBackground.BLACK))
    }

    @Test
    fun labelsAreStableAndDescriptive() {
        assertEquals("Play", a11yLabel("Play"))
        assertEquals("Delete, script, button", a11yLabel("Delete", "script", "button"))
        assertEquals("Pause, cue", a11yLabel(" Pause ", null, " cue "))
        assertEquals("", a11yLabel("  "))
    }

    @Test
    fun caretScrollDeltaKeepsBufferAboveKeyboardOnlyWhenNeeded() {
        val buffer = 64f
        // Caret well above the visible IME: no extra scroll.
        assertEquals(0, caretClearanceScrollDelta(100f, 400f, buffer))
        // Exactly at the buffer boundary: still no scroll.
        assertEquals(0, caretClearanceScrollDelta(336f, 400f, buffer))
        // Ten px into the buffer: scroll exactly ten px.
        assertEquals(10, caretClearanceScrollDelta(346f, 400f, buffer))
        // Caret at the container bottom: scroll the full buffer.
        assertEquals(64, caretClearanceScrollDelta(400f, 400f, buffer))
        // Keyboard hidden: padding and extra scroll are both removed.
        assertEquals(0, caretClearanceScrollDelta(400f, 400f, 0f))
        assertEquals(0, caretClearanceScrollDelta(Float.NaN, 400f, buffer))
    }

    @Test
    fun caretScrollDeltaGrowsWithLargerFontScale() {
        val containerBottom = 800f
        val buffer = 64f
        val caretAt1x = 780f // caret bottom at 1.0x font scale
        val delta1x = caretClearanceScrollDelta(caretAt1x, containerBottom, buffer)
        // At 1.3x the same caret line is taller, so its bottom sits 25px lower.
        val delta13x = caretClearanceScrollDelta(caretAt1x + 25f, containerBottom, buffer)
        assertEquals(44, delta1x)
        assertEquals(69, delta13x)
        assertTrue(delta13x > delta1x)
        // The delta is derived from live geometry, never a hardcoded IME offset.
        assertEquals(0, caretClearanceScrollDelta(caretAt1x - 100f, containerBottom, buffer))
    }

    @Test
    fun libraryCardAndFabControlsAlwaysCarryAnAccessibleName() {
        // LibraryScreen uses these labels for the bottom-right FAB (visible on
        // tablets at 1.0x/1.3x) and the card overflow "More actions" control.
        val fab = a11yLabel("New script")
        val overflow = a11yLabel("More actions", "Cue Seed")
        assertEquals("New script", fab)
        assertEquals("More actions, Cue Seed", overflow)
        assertTrue(fab.isNotBlank())
        assertTrue(overflow.isNotBlank())
        assertEquals(a11yLabel("More actions"), a11yLabel(" More actions "))
    }
}
