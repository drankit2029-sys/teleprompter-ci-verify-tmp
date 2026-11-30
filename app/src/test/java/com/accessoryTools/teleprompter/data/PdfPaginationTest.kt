package com.accessoryTools.teleprompter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfPaginationTest {
    private val config = PdfPageLayoutConfig()

    @Test
    fun `wrap preserves paragraphs and breaks long words`() {
        val lines =
            PdfPagination.wrapText(
                text = "aaa bbb ccc\n\nddd",
                maxWidth = 10f,
                measure = { it.length.toFloat() },
            )
        assertEquals(listOf("aaa bbb", "ccc", "", "ddd"), lines)
        assertEquals(
            listOf("abcd", "efgh", "ij"),
            PdfPagination.wrapText("abcdefghij", 4f) { it.length.toFloat() },
        )
    }

    @Test
    fun `wrap keeps every line within the printable width`() {
        val text = "Supercalifragilisticexpialidocious antidisestablishmentarianism short words"
        val maxWidth = config.contentWidthPt
        val lines = PdfPagination.wrapText(text, maxWidth) { it.length * 6f }
        assertTrue(lines.isNotEmpty())
        lines.forEach { assertTrue(it.length * 6f <= maxWidth) }
    }

    @Test
    fun `capacity leaves room for title and footer`() {
        val withTitle = PdfPagination.bodyLinesPerPage(config, titleLineCount = 2)
        val withoutTitle = PdfPagination.bodyLinesPerPage(config, titleLineCount = 0)
        assertTrue(withTitle > 0)
        assertTrue(withoutTitle > withTitle)
    }

    @Test
    fun `long scripts paginate without dropping or duplicating lines`() {
        val content = List(2_000) { "word" }.joinToString(" ")
        val layout =
            PdfPagination.layout(
                title = "A very long title",
                content = content,
                config = config,
                measureTitle = { it.length * 10f },
                measureBody = { it.length * 6f },
            )
        assertTrue(layout.pages.size > 1)
        assertEquals(layout.wrappedLineCount, layout.pages.sumOf { it.lines.size })
        layout.pages.forEachIndexed { index, page ->
            assertEquals(index + 1, page.number)
            val capacity =
                PdfPagination.bodyLinesPerPage(
                    config,
                    if (index == 0) layout.pages.first().titleLines.size else 0,
                )
            assertTrue(page.lines.size <= capacity)
        }
        assertTrue(layout.pages.first().titleLines.isNotEmpty())
        assertTrue(layout.pages.drop(1).all { it.titleLines.isEmpty() })
    }

    @Test
    fun `empty script still produces a titled first page`() {
        val layout =
            PdfPagination.layout(
                title = "Empty script",
                content = "",
                config = config,
                measureTitle = { it.length * 6f },
                measureBody = { it.length * 6f },
            )
        assertEquals(1, layout.pages.size)
        assertEquals(listOf("Empty script"), layout.pages.first().titleLines)
        assertEquals(0, layout.wrappedLineCount)
    }

    @Test
    fun `narrow pages wrap more aggressively`() {
        val narrow = config.copy(pageWidthPt = 320f, marginPt = 24f)
        val content = List(120) { "line" }.joinToString(" ")
        val wideLines = PdfPagination.wrapText(content, config.contentWidthPt) { it.length * 6f }
        val narrowLines = PdfPagination.wrapText(content, narrow.contentWidthPt) { it.length * 6f }
        assertTrue(narrowLines.size > wideLines.size)
        narrowLines.forEach { assertTrue(it.length * 6f <= narrow.contentWidthPt) }
    }
}
