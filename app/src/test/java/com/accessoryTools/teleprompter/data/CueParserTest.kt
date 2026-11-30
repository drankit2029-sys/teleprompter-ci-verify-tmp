package com.accessoryTools.teleprompter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CueParserTest {
    private val mixed =
        "# Intro\nAlpha [pause] beta **bold** gamma [note] dim text\n[PAUSE 3] end"

    @Test
    fun parsesAllCueTypesWithExactOffsets() {
        val cues = parseCues(mixed)
        assertEquals(5, cues.size)

        val heading = cues[0]
        assertEquals(CueType.HEADING, heading.type)
        assertEquals(0, heading.offset)
        assertEquals(2, heading.markerEndOffset)
        assertEquals(7, heading.endOffset)
        assertEquals("Intro", heading.label)

        val pause = cues[1]
        assertEquals(CueType.PAUSE, pause.type)
        assertEquals(14, pause.offset)
        assertEquals(21, pause.markerEndOffset)
        assertEquals(21, pause.endOffset)
        assertEquals(DEFAULT_PAUSE_SECONDS, pause.effectivePauseSeconds, 0f)

        val bold = cues[2]
        assertEquals(CueType.BOLD, bold.type)
        assertEquals(27, bold.offset)
        assertEquals(29, bold.markerEndOffset)
        assertEquals(35, bold.endOffset)
        assertEquals("bold", bold.label)

        val note = cues[3]
        assertEquals(CueType.NOTE, note.type)
        assertEquals(42, note.offset)
        assertEquals(48, note.markerEndOffset)
        assertEquals(57, note.endOffset)
        assertEquals("dim text", note.label)

        val timed = cues[4]
        assertEquals(CueType.PAUSE, timed.type)
        assertEquals(58, timed.offset)
        assertEquals(67, timed.markerEndOffset)
        assertEquals(67, timed.endOffset)
        assertEquals(3f, timed.durationSeconds, 0f)
        assertEquals("Pause 3s", timed.displayLabel)
    }

    @Test
    fun malformedMarkersAreIgnoredSafely() {
        val bad =
            listOf(
                "[PAUSE 0]",
                "[PAUSE 61]",
                "[PAUSE 3.5]",
                "[PAUSE abc]",
                "[pause extra]",
                "[note",
                "[unknown]",
                "**unclosed",
                "#not a heading",
                "mid #line heading",
                "[PAUSE 3\n]",
                "** **",
            ).joinToString("\n")
        assertTrue("bad=$bad", parseCues(bad).isEmpty())
    }

    @Test
    fun pauseBoundsAreInclusive() {
        assertEquals(1f, parseCues("[pause]")[0].effectivePauseSeconds, 0f)
        assertEquals(1f, parseCues("[PAUSE 1]")[0].effectivePauseSeconds, 0f)
        assertEquals(60f, parseCues("[PAUSE 60]")[0].effectivePauseSeconds, 0f)
        assertTrue(parseCues("[PAUSE 61]").isEmpty())
        assertTrue(parseCues("[PAUSE 000]").isEmpty())
    }

    @Test
    fun notesAndHeadingsStopAtLineEndAndTrimTrailingSpace() {
        val cues = parseCues("[note] lower voice   \n#  Second line   \nplain")
        assertEquals(2, cues.size)
        assertEquals("lower voice", cues[0].label)
        assertEquals(18, cues[0].endOffset)
        assertEquals(CueType.HEADING, cues[1].type)
        assertEquals("Second line", cues[1].label)
        assertEquals(25, cues[1].markerEndOffset)
        assertEquals(36, cues[1].endOffset)
    }

    @Test
    fun nestedBoldInsideHeadingAndNoteIsStillDetected() {
        val cues = parseCues("# Topic **bold**\n[note] say **this** now")
        assertEquals(CueType.HEADING, cues[0].type)
        assertEquals(CueType.BOLD, cues[1].type)
        assertEquals("bold", cues[1].label)
        assertEquals(CueType.NOTE, cues[2].type)
        assertEquals(CueType.BOLD, cues[3].type)
        assertEquals("this", cues[3].label)
    }

    @Test
    fun caseInsensitiveTokensAndEmptyInputAreSafe() {
        assertEquals(1, parseCues("[PAUSE]").size)
        assertEquals(CueType.PAUSE, parseCues("[PaUsE 2]")[0].type)
        assertEquals(CueType.NOTE, parseCues("[NOTE] x")[0].type)
        assertTrue(parseCues("").isEmpty())
        assertTrue(parseCues("plain text\r\nmore").isEmpty())
    }

    @Test
    fun summaryCountsCueTypesAndPauseSeconds() {
        val summary = CueSummary.of(parseCues(mixed))
        assertEquals(2, summary.pauses)
        assertEquals(1, summary.notes)
        assertEquals(1, summary.headings)
        assertEquals(1, summary.bolds)
        assertEquals(5, summary.total)
        assertEquals(4, summary.pauseSeconds)
    }
}
