package com.accessoryTools.teleprompter.data

import java.util.Base64
import java.nio.charset.StandardCharsets

/**
 * Bounded round-trip metadata for PDFs exported by this app.
 *
 * Android's `PdfDocument` draws text with `Canvas.drawText`, which embeds Type3
 * subset fonts. Their glyph mappings are not decoded by the bounded in-app
 * [PdfText] extractor, so a plain re-import of an exported PDF yields one
 * character per line. To make the app's own PDFs readable again without
 * changing a single page object (and therefore without invalidating the xref
 * offsets), [PdfExporter] appends a trailing PDF comment after `%%EOF`:
 *
 * ```
 * %TeleprompterText:1:<base64 of the original UTF-8 script text>
 * ```
 *
 * The comment is ignored by external PDF viewers and by normal PDF text
 * extraction, but [PdfText] prefers it when present. The payload is capped at
 * [MAX_TEXT_BYTES] of UTF-8 text (cut on code-point boundaries), so an export
 * never embeds an unbounded amount of data. A malformed or over-long marker is
 * simply ignored and the PDF falls back to ordinary text extraction.
 *
 * This class contains no Android types so it can be exercised by JVM tests.
 */
object PdfTextMarker {
    const val PREFIX = "%TeleprompterText:1:"

    /** Maximum UTF-8 payload embedded in the marker comment. */
    const val MAX_TEXT_BYTES = 64 * 1024

    /** Encoded payload length never exceeds this (base64 expands by 4/3). */
    internal const val MAX_ENCODED_CHARS = ((MAX_TEXT_BYTES + 2) / 3) * 4

    private val prefixBytes = PREFIX.toByteArray(StandardCharsets.US_ASCII)

    /** Encodes [text] as the value of the marker (no prefix, no newline). */
    fun encode(text: String): String {
        val limited = truncateByUtf8Bytes(text)
        return Base64.getEncoder().encodeToString(limited.toByteArray(StandardCharsets.UTF_8))
    }

    /** Full trailing comment line, including the leading newline and terminator. */
    fun markerLine(text: String): ByteArray =
        ("\n" + PREFIX + encode(text) + "\n").toByteArray(StandardCharsets.US_ASCII)

    /**
     * Returns the marker text, or null when there is no marker or the marker is
     * malformed. Only a comment that starts a line is considered, and only the
     * first valid marker is used.
     */
    fun find(bytes: ByteArray): String? {
        var from = 0
        while (true) {
            val at = indexOf(bytes, prefixBytes, from) ?: return null
            val lineStart = at == 0 || bytes[at - 1] == '\n'.code.toByte() || bytes[at - 1] == '\r'.code.toByte()
            if (lineStart) {
                val payloadStart = at + prefixBytes.size
                var end = payloadStart
                while (end < bytes.size && bytes[end] != '\n'.code.toByte() && bytes[end] != '\r'.code.toByte()) {
                    end++
                }
                val length = end - payloadStart
                if (length in 1..MAX_ENCODED_CHARS) {
                    val payload = String(bytes, payloadStart, length, StandardCharsets.ISO_8859_1)
                    if (payload.all { it.isBase64() }) {
                        val decoded = runCatching { Base64.getDecoder().decode(payload) }.getOrNull()
                        if (decoded != null && decoded.isNotEmpty() && decoded.size <= MAX_TEXT_BYTES) {
                            val text = String(decoded, StandardCharsets.UTF_8)
                            // Re-encoding rejects invalid UTF-8 that would have
                            // been replaced with U+FFFD by the decoder.
                            if (text.isNotBlank() && text.toByteArray(StandardCharsets.UTF_8).contentEquals(decoded)) {
                                return text
                            }
                        }
                    }
                }
            }
            from = at + 1
        }
    }

    /** Truncates on code-point boundaries so the payload is always valid UTF-8. */
    private fun truncateByUtf8Bytes(text: String): String {
        val output = StringBuilder()
        var used = 0
        val codePoints = text.codePoints().iterator()
        while (codePoints.hasNext()) {
            val codePoint = codePoints.nextInt()
            val width =
                when {
                    codePoint < 0x80 -> 1
                    codePoint < 0x800 -> 2
                    codePoint < 0x10000 -> 3
                    else -> 4
                }
            if (used + width > MAX_TEXT_BYTES) break
            used += width
            output.appendCodePoint(codePoint)
        }
        return output.toString()
    }

    private fun Char.isBase64(): Boolean =
        this in 'A'..'Z' || this in 'a'..'z' || this in '0'..'9' || this == '+' || this == '/' || this == '='

    private fun indexOf(
        bytes: ByteArray,
        pattern: ByteArray,
        from: Int,
    ): Int? {
        var index = maxOf(0, from)
        val last = bytes.size - pattern.size
        while (index <= last) {
            if (bytes[index] == pattern[0]) {
                var matched = true
                for (offset in 1 until pattern.size) {
                    if (bytes[index + offset] != pattern[offset]) {
                        matched = false
                        break
                    }
                }
                if (matched) return index
            }
            index++
        }
        return null
    }
}
