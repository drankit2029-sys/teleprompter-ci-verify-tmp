package com.accessoryTools.teleprompter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

/** JVM coverage for the bounded PDF export→import metadata marker. */
class PdfTextMarkerTest {
    @Test
    fun `marker round trips unicode text including newlines`() {
        val original = "Line one\nSecond line — café 中文 😀\nThird line"
        val pdf = pdfWithMarker(original)
        assertEquals(original, PdfTextMarker.find(pdf))
        assertEquals(original, PdfText.extract(pdf))
    }

    @Test
    fun `marker is appended as a trailing comment and stays bounded`() {
        val line = PdfTextMarker.markerLine("hello")
        val text = line.toString(StandardCharsets.US_ASCII)
        assertTrue(text.startsWith("\n${PdfTextMarker.PREFIX}"))
        assertTrue(text.endsWith("\n"))
        assertTrue(text.count { it == '\n' } == 2)
    }

    @Test
    fun `overlong payload is truncated on a code point boundary`() {
        val original = ("abcd😀".repeat(30_000) + "tail")
        val marker = PdfTextMarker.markerLine(original)
        val decoded = PdfTextMarker.find(marker)
        assertTrue(decoded != null)
        val limited = decoded!!
        assertTrue("decoded text must be a prefix", original.startsWith(limited))
        assertTrue("decoded text must be non-empty", limited.isNotEmpty())
        assertFalse("no partial UTF-8 sequence", limited.contains('\uFFFD'))
        assertTrue(
            "UTF-8 payload must stay within the cap",
            limited.toByteArray(StandardCharsets.UTF_8).size <= PdfTextMarker.MAX_TEXT_BYTES,
        )
        val payload = marker.toString(StandardCharsets.US_ASCII).trim().removePrefix(PdfTextMarker.PREFIX)
        assertTrue(payload.length <= PdfTextMarker.MAX_ENCODED_CHARS)
        assertTrue(limited.length < original.length)
    }

    @Test
    fun `malformed markers are ignored`() {
        val good = PdfTextMarker.encode("readable text")
        assertNull(PdfTextMarker.find(pdfBytes("${PdfTextMarker.PREFIX}not!base64")))
        assertNull(PdfTextMarker.find(pdfBytes(PdfTextMarker.PREFIX)))
        assertNull(PdfTextMarker.find(pdfBytes("prefix ${PdfTextMarker.PREFIX}$good")))
        val badUtf8 = Base64.getEncoder().encodeToString(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))
        assertNull(PdfTextMarker.find(pdfBytes("${PdfTextMarker.PREFIX}$badUtf8")))
        val oversized = Base64.getEncoder().encodeToString(ByteArray(PdfTextMarker.MAX_TEXT_BYTES + 1) { 'a'.code.toByte() })
        assertNull(PdfTextMarker.find(pdfBytes("${PdfTextMarker.PREFIX}$oversized")))
    }

    @Test
    fun `malformed marker falls back to normal stream extraction`() {
        val content = "BT /F1 12 Tf 72 720 Td (Hello, PDF!) Tj ET"
        val stream = "<< /Length ${content.length} >>\nstream\n$content\nendstream"
        val pdf = pdfBytes(stream) + "${PdfTextMarker.PREFIX}not!base64\n".toByteArray(StandardCharsets.US_ASCII)
        assertEquals("Hello, PDF!", PdfText.extract(pdf))
    }

    private fun pdfWithMarker(text: String): ByteArray =
        pdfBytes("<< /Length 4 >>\nstream\nBT () Tj ET\nendstream") + PdfTextMarker.markerLine(text)

    private fun pdfBytes(body: String): ByteArray =
        ("%PDF-1.4\n1 0 obj\n$body\nendobj\ntrailer\n<</Root 1 0 R>>\n%%EOF\n")
            .toByteArray(StandardCharsets.ISO_8859_1)
}
