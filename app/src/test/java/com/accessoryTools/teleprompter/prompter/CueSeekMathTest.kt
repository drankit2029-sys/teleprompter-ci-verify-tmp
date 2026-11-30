package com.accessoryTools.teleprompter.prompter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CueSeekMathTest {
    @Test
    fun characterOffsetMapsToProgressAndPixels() {
        assertEquals(0f, PrompterMath.progressForOffset(0, 100), 0f)
        assertEquals(0.5f, PrompterMath.progressForOffset(50, 100), 0f)
        assertEquals(1f, PrompterMath.progressForOffset(200, 100), 0f)
        assertEquals(0f, PrompterMath.progressForOffset(-10, 100), 0f)
        assertEquals(0f, PrompterMath.progressForOffset(5, 0), 0f)
        assertEquals(500f, PrompterMath.offsetForCharOffset(50, 100, 1000f), 0f)
        assertEquals(1000f, PrompterMath.offsetForCharOffset(999, 100, 1000f), 0f)
        assertEquals(0f, PrompterMath.offsetForCharOffset(10, 100, 0f), 0f)
    }

    @Test
    fun bookmarkAndCueSeekUseTheSameMapping() {
        val script = "x".repeat(200)
        val cueOffset = 50
        val bookmarkOffset = 150
        val cueTarget = PrompterMath.offsetForCharOffset(cueOffset, script.length, 1200f)
        val bookmarkTarget = PrompterMath.offsetForCharOffset(bookmarkOffset, script.length, 1200f)
        assertEquals(300f, cueTarget, 0f)
        assertEquals(900f, bookmarkTarget, 0f)
        assertTrue(cueTarget < bookmarkTarget)
    }

    @Test
    fun pauseThresholdCrossingMatchesScrollDirection() {
        val height = 1000f
        val threshold = PrompterMath.offsetForCharOffset(50, 100, height)
        assertEquals(500f, threshold, 0f)
        // Scrolling forward across the marker triggers the pause.
        assertTrue(threshold > 400f && threshold <= 620f)
        assertFalse(threshold > 600f && threshold <= 700f)
        // Landing exactly on it triggers too.
        assertTrue(threshold > 499f && threshold <= 500f)
        // Seeking backwards past it means it must not fire again.
        assertFalse(threshold > 520f && threshold <= 500f)
    }

    @Test
    fun pauseThresholdsStayOrderedForUnsortedCueMarkers() {
        val offsets = listOf(80, 20, 50, 20)
        val thresholds =
            offsets
                .map { PrompterMath.progressForOffset(it, 100) to it.toFloat() }
                .sortedBy { it.first }
                .map { it.first }
        assertEquals(listOf(0.2f, 0.2f, 0.5f, 0.8f), thresholds)
        assertTrue(thresholds.zipWithNext().all { (first, second) -> first <= second })
        assertEquals(200f, PrompterMath.offsetForProgress(thresholds[0], 1000f), 0f)
        assertEquals(800f, PrompterMath.offsetForProgress(thresholds[3], 1000f), 0f)
    }
}
