package com.accessoryTools.teleprompter.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.zip.Deflater

class PdfTextTest {
    private fun messageOf(block: () -> Unit): String =
        try {
            block()
            fail("Expected ScriptImportException")
            ""
        } catch (error: ScriptImportException) {
            error.message.orEmpty()
        }

    @Test
    fun `empty input is rejected with a friendly message`() {
        val message = messageOf { PdfText.extract(ByteArray(0)) }
        assertEquals("This file is not a valid PDF.", message)
    }

    @Test
    fun `malformed header is rejected`() {
        val bytes = "%PDF-x.4\n1 0 obj << >> endobj\n%%EOF\n".toByteArray(Charsets.ISO_8859_1)
        val message = messageOf { PdfText.extract(bytes) }
        assertEquals("This file is not a valid PDF.", message)
    }

    @Test
    fun `oversized pdf respects the shared import cap`() {
        val size = ScriptImporter.MAX_IMPORT_BYTES + 1
        val bytes = ByteArray(size) { if (it < 8) "%PDF-1.4"[it].code.toByte() else 0 }
        val message = messageOf { PdfText.extract(bytes) }
        assertEquals("The selected file is too large to import.", message)
    }

    @Test
    fun `password protected pdf gets a password message`() {
        val bytes = pdfDocument("<< /Type /Catalog >>", "trailer\n<</Encrypt 3 0 R /Root 1 0 R>>\n%%EOF\n")
        val message = messageOf { PdfText.extract(bytes) }
        assertTrue(message.contains("password-protected"))
    }

    @Test
    fun `pdf without text streams reports the scanned-pdf message`() {
        val bytes = pdfDocument("<< /Type /Catalog >>")
        val message = messageOf { PdfText.extract(bytes) }
        assertEquals(PdfText.NO_TEXT_MESSAGE, message)
    }

    @Test
    fun `image only pdf reports the scanned-pdf message`() {
        val image =
            "<< /Type /XObject /Subtype /Image /Width 2 /Height 2 /Filter /DCTDecode >>\n" +
                "stream\n" +
                "binary-image-data-with-BT-text-inside\n" +
                "endstream"
        val message = messageOf { PdfText.extract(pdfDocument("<< /Type /Catalog >>", image)) }
        assertEquals(PdfText.NO_TEXT_MESSAGE, message)
    }

    @Test
    fun `extracts text from an uncompressed content stream`() {
        val stream = contentStream("BT /F1 12 Tf 72 720 Td (Hello, PDF!) Tj ET")
        val text = PdfText.extract(pdfDocument("<< /Type /Catalog >>", stream))
        assertEquals("Hello, PDF!", text)
    }

    @Test
    fun `extracts TJ arrays, octal escapes and UTF16BE strings`() {
        val utf16 = "\uFEFFHello \u00FCber".toByteArray(Charsets.UTF_16BE)
        val content =
            "BT [(Line one) -120 ( with escapes\\(x\\))] TJ " +
                "<${utf16.joinToString("") { "%02X".format(it.toInt() and 0xFF) }}> Tj ET"
        val text = PdfText.extract(pdfDocument("<< /Type /Catalog >>", contentStream(content)))
        assertTrue(text.contains("Line one with escapes(x)"))
        assertTrue(text.contains("Hello \u00FCber"))
    }

    @Test
    fun `extracts text from a FlateDecode stream`() {
        val content = "BT /F1 12 Tf 72 720 Td (Flate works) Tj 0 -16 Td (Second line) Tj ET"
        val compressed = deflate(content.toByteArray(Charsets.ISO_8859_1))
        val stream =
            "<< /Length ${compressed.size} /Filter /FlateDecode >>\nstream\n" +
                compressed.toString(Charsets.ISO_8859_1) +
                "\nendstream"
        val text = PdfText.extract(pdfDocument("<< /Type /Catalog >>", stream))
        assertEquals("Flate works\nSecond line", text)
    }

    @Test
    fun `broken flate stream falls back to the no-text message`() {
        val stream =
            "<< /Length 8 /Filter /FlateDecode >>\nstream\n" +
                "not-deflate-data\nendstream"
        val message = messageOf { PdfText.extract(pdfDocument("<< /Type /Catalog >>", stream)) }
        assertEquals(PdfText.NO_TEXT_MESSAGE, message)
    }

    private fun contentStream(content: String): String =
        "<< /Length ${content.length} >>\nstream\n$content\nendstream"

    private fun deflate(bytes: ByteArray): ByteArray =
        Deflater().let { compressor ->
            compressor.setInput(bytes)
            compressor.finish()
            val output = ByteArray(bytes.size + 256)
            val written = compressor.deflate(output)
            compressor.end()
            output.copyOf(written)
        }

    /** Minimal but structurally valid single-page PDF for the parser tests. */
    private fun pdfDocument(
        catalog: String,
        vararg otherObjects: String,
    ): ByteArray {
        val builder = StringBuilder("%PDF-1.4\n")
        val objects = listOf(catalog) + otherObjects.toList()
        objects.forEachIndexed { index, body ->
            builder.append("${index + 1} 0 obj\n").append(body).append("\nendobj\n")
        }
        if (otherObjects.isEmpty() || !otherObjects.last().contains("trailer")) {
            builder.append("trailer\n<</Root 1 0 R>>\n")
        }
        builder.append("%%EOF\n")
        return builder.toString().toByteArray(Charsets.ISO_8859_1)
    }
}
