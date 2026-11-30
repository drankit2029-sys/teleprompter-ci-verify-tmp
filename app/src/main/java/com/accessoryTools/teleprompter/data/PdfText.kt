package com.accessoryTools.teleprompter.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.InflaterInputStream

/**
 * Bounded, dependency-free text extraction for text-based PDFs.
 *
 * This deliberately avoids a PDF library: `com.tom-roush:pdfbox-android` does
 * resolve on Maven, but its AAR (3.25 MB) also pulls ~11 MB of BouncyCastle
 * jars, which is not a reasonable footprint for this app. Instead we read the
 * common case directly: uncompressed and `/FlateDecode` (optionally
 * ASCII85/ASCIIHex wrapped) content streams, and the PDF text-showing
 * operators `Tj`, `TJ`, `'`, `"`, `T*`, `Td`, `TD`, `Tm` and `ET`.
 *
 * PDFs exported by this app carry a bounded `%TeleprompterText:1:` comment
 * after `%%EOF` (see [PdfTextMarker]). When present, that original script text
 * is preferred over the content streams so an export→import round trip is
 * exact even though `Canvas.drawText` emits Type3 subset-font glyphs.
 *
 * Limitations (documented in `docs/V2_FEATURE_STATUS.md`): CID/Type0 fonts
 * that rely on a `/ToUnicode` CMap, non-Flate compression filters, object
 * streams and encrypted documents are not decoded. Such files either produce
 * no text (friendly "no readable text" message) or mojibake. Scanned/image-only
 * PDFs contain no text operators and report the same friendly message.
 *
 * The class contains no Android types so it can be exercised by JVM tests.
 */
object PdfText {
    const val NO_TEXT_MESSAGE = "This PDF has no readable text; scanned PDFs are not supported."
    private const val TIMEOUT_MESSAGE = "This PDF took too long to read. Try a smaller or simpler file."
    private const val HEADER_SCAN_BYTES = 1_024
    private const val ENCRYPT_SCAN_BYTES = 256 * 1_024
    private const val MAX_STREAMS = 4_000
    private const val MAX_RAW_STREAM_BYTES = 8 * 1024 * 1024
    private const val MAX_DECODED_TOTAL_BYTES = 20 * 1024 * 1024
    private const val MAX_TEXT_CHARS = 2_000_000
    private const val TIME_BUDGET_NANOS = 8_000_000_000L

    private val winAnsiHigh =
        charArrayOf(
            '\u20AC', '\u0081', '\u201A', '\u0192', '\u201E', '\u2026', '\u2020', '\u2021',
            '\u02C6', '\u2030', '\u0160', '\u2039', '\u0152', '\u008D', '\u017D', '\u008F',
            '\u0090', '\u2018', '\u2019', '\u201C', '\u201D', '\u2022', '\u2013', '\u2014',
            '\u02DC', '\u2122', '\u0161', '\u203A', '\u0153', '\u009D', '\u017E', '\u0178',
        )

    /** Extracts text, or throws [ScriptImportException] with a friendly message. */
    fun extract(bytes: ByteArray): String {
        val started = System.nanoTime()
        if (bytes.size > ScriptImporter.MAX_IMPORT_BYTES) {
            throw ScriptImportException("The selected file is too large to import.")
        }
        if (!hasPdfHeader(bytes)) {
            throw ScriptImportException("This file is not a valid PDF.")
        }
        if (isEncrypted(bytes)) {
            throw ScriptImportException("This PDF is password-protected. Enter its password before importing.")
        }
        // Our own exports carry a bounded UTF-8 copy of the original text;
        // prefer it to the un-decodable Type3 glyph streams.
        PdfTextMarker.find(bytes)?.let { return it }

        val output = StringBuilder()
        var decodedTotal = 0
        var streams = 0
        var position = 0
        while (position < bytes.size - 6) {
            checkDeadline(started)
            val streamAt = indexOfBytes(bytes, STREAM, position)
            if (streamAt < 0) {
                break
            }
            var dataStart = streamAt + STREAM.size
            if (dataStart < bytes.size && bytes[dataStart] == '\r'.code.toByte()) dataStart++
            if (dataStart < bytes.size && bytes[dataStart] == '\n'.code.toByte()) dataStart++
            val endAt = indexOfBytes(bytes, END_STREAM, dataStart)
            if (endAt < 0) {
                break
            }
            var dataEnd = endAt
            while (dataEnd > dataStart) {
                val last = bytes[dataEnd - 1]
                if (last != '\n'.code.toByte() && last != '\r'.code.toByte()) break
                dataEnd--
            }
            position = endAt + END_STREAM.size

            val length = dataEnd - dataStart
            if (length <= 0 || length > MAX_RAW_STREAM_BYTES) {
                continue
            }
            val dictionary = dictionaryBefore(bytes, streamAt)
            if (skipStream(dictionary)) {
                continue
            }
            val decoded =
                decodeStream(
                    bytes = bytes,
                    from = dataStart,
                    until = dataEnd,
                    dictionary = dictionary,
                    started = started,
                ) ?: continue
            decodedTotal += decoded.length
            if (decodedTotal > MAX_DECODED_TOTAL_BYTES) {
                throw ScriptImportException("The selected file is too large to import.")
            }
            if (!decoded.contains("BT") && !decoded.contains("Tj")) {
                continue
            }
            streams++
            if (streams > MAX_STREAMS) {
                throw ScriptImportException("The selected file is too large to import.")
            }
            extractContentStream(decoded, output, started)
            if (output.length > MAX_TEXT_CHARS) {
                throw ScriptImportException("The selected file is too large to import.")
            }
        }

        val text = collapse(output.toString())
        if (text.isBlank()) {
            throw ScriptImportException(NO_TEXT_MESSAGE)
        }
        return text
    }

    private fun hasPdfHeader(bytes: ByteArray): Boolean {
        val limit = minOf(bytes.size, HEADER_SCAN_BYTES)
        for (index in 0..limit - 6) {
            if (matches(bytes, index, PDF_HEADER)) {
                val version = bytes.getOrNull(index + 5)?.toInt()?.and(0xFF)
                if (version != null && version in '1'.code..'2'.code) {
                    return true
                }
            }
        }
        return false
    }

    /** `/Encrypt` lives in the trailer, so only the tail (plus the head) is scanned. */
    private fun isEncrypted(bytes: ByteArray): Boolean {
        val start = maxOf(0, bytes.size - ENCRYPT_SCAN_BYTES)
        return indexOfBytes(bytes, ENCRYPT, start) >= 0
    }

    private fun dictionaryBefore(
        bytes: ByteArray,
        streamAt: Int,
    ): String {
        val searchFrom = maxOf(0, streamAt - 4_096)
        val objAt = lastIndexOfBytes(bytes, OBJ, searchFrom, streamAt)
        val from = if (objAt >= 0) objAt + OBJ.size else searchFrom
        return String(bytes, from, streamAt - from, Charsets.ISO_8859_1)
    }

    private fun skipStream(dictionary: String): Boolean =
        when {
            dictionary.contains("/Subtype") && dictionary.contains("/Image") -> true
            dictionary.contains("/DCTDecode") -> true
            dictionary.contains("/JPXDecode") -> true
            dictionary.contains("/CCITTFaxDecode") -> true
            dictionary.contains("/LZWDecode") -> true
            else -> false
        }

    private fun decodeStream(
        bytes: ByteArray,
        from: Int,
        until: Int,
        dictionary: String,
        started: Long,
    ): String? {
        val source = bytes.copyOfRange(from, until)
        val filtered =
            when {
                dictionary.contains("/FlateDecode") -> {
                    val pre =
                        when {
                            dictionary.contains("/ASCII85Decode") -> ascii85(source)
                            dictionary.contains("/ASCIIHexDecode") -> asciiHex(source)
                            else -> source
                        }
                    inflate(pre, started) ?: return null
                }

                dictionary.contains("/ASCII85Decode") -> ascii85(source)
                dictionary.contains("/ASCIIHexDecode") -> asciiHex(source)
                dictionary.contains("/Filter") -> return null
                else -> source
            }
        return String(filtered, Charsets.ISO_8859_1)
    }

    private fun inflate(
        source: ByteArray,
        started: Long,
    ): ByteArray? =
        runCatching {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1_024)
            InflaterInputStream(ByteArrayInputStream(source)).use { input: InputStream ->
                while (true) {
                    checkDeadline(started)
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    if (output.size() > MAX_RAW_STREAM_BYTES) return null
                }
            }
            output.toByteArray()
        }.getOrNull()

    private fun ascii85(source: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        var group = 0
        var count = 0
        var index = 0
        while (index < source.size) {
            val byte = source[index++].toInt() and 0xFF
            val ch = byte.toChar()
            if (ch.isWhitespace()) continue
            if (ch == '~') break
            if (ch == 'z' && count == 0) {
                repeat(4) { output.write(0) }
                continue
            }
            if (ch !in '!'..'u') continue
            group = group * 85 + (ch.code - '!'.code)
            count++
            if (count == 5) {
                writeGroup(output, group, 4)
                group = 0
                count = 0
            }
        }
        if (count > 1) {
            repeat(5 - count) { group = group * 85 + 84 }
            writeGroup(output, group, count - 1)
        }
        return output.toByteArray()
    }

    private fun writeGroup(
        output: ByteArrayOutputStream,
        value: Int,
        bytes: Int,
    ) {
        var remaining = value.toLong() and 0xFFFFFFFFL
        val temp = ByteArray(4)
        for (i in 3 downTo 0) {
            temp[i] = (remaining and 0xFF).toByte()
            remaining = remaining shr 8
        }
        output.write(temp, 0, bytes)
    }

    private fun asciiHex(source: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        var high = -1
        for (byte in source) {
            val digit = hexValue(byte.toInt() and 0xFF)
            if (digit < 0) {
                if (byte == '>'.code.toByte()) break
                continue
            }
            if (high < 0) {
                high = digit
            } else {
                output.write((high shl 4) or digit)
                high = -1
            }
        }
        if (high >= 0) output.write(high shl 4)
        return output.toByteArray()
    }

    /**
     * Walks a decoded content stream and picks up text-showing operators.
     * Text operands are written to [out]; kerning numbers inside `TJ` arrays
     * are ignored. Vertical positioning operators start a new line.
     */
    private fun extractContentStream(
        content: String,
        out: StringBuilder,
        started: Long,
    ) {
        val pending = StringBuilder()
        var index = 0
        val length = content.length
        while (index < length) {
            if (index and 0x3FF == 0) checkDeadline(started)
            when (val ch = content[index]) {
                '(' -> {
                    val (text, next) = readLiteral(content, index)
                    pending.append(text)
                    index = next
                }

                '<' -> {
                    if (index + 1 < length && content[index + 1] == '<') {
                        index += 2
                    } else {
                        val (text, next) = readHexString(content, index)
                        pending.append(text)
                        index = next
                    }
                }

                '\'' -> {
                    newLine(out, pending)
                    index++
                }

                '"' -> {
                    newLine(out, pending)
                    index++
                }

                else -> {
                    when {
                        ch == '[' || ch == ']' || ch == '/' || ch == '%' -> index++
                        ch.isDigit() || ch == '+' || ch == '-' || ch == '.' -> {
                            index++
                            while (index < length) {
                                val c = content[index]
                                if (c.isDigit() || c == '.' || c == '+' || c == '-' || c == 'e' || c == 'E') {
                                    index++
                                } else {
                                    break
                                }
                            }
                        }

                        ch.isLetter() -> {
                            val start = index
                            while (index < length && (content[index].isLetter() || content[index] == '*')) {
                                index++
                            }
                            when (content.substring(start, index)) {
                                "Tj", "TJ" -> flush(out, pending)
                                "T*" -> {
                                    flush(out, pending)
                                    out.append('\n')
                                }

                                "Td", "TD", "Tm", "ET" -> newLine(out, pending)
                            }
                        }

                        else -> index++
                    }
                }
            }
        }
        flush(out, pending)
    }

    private fun flush(
        out: StringBuilder,
        pending: StringBuilder,
    ) {
        if (pending.isNotEmpty()) {
            out.append(pending)
            pending.setLength(0)
        }
    }

    private fun newLine(
        out: StringBuilder,
        pending: StringBuilder,
    ) {
        flush(out, pending)
        out.append('\n')
    }

    private fun readLiteral(
        source: String,
        start: Int,
    ): Pair<String, Int> {
        val bytes = ByteArrayOutputStream()
        var depth = 1
        var index = start + 1
        while (index < source.length) {
            val ch = source[index]
            when {
                ch == '\\' -> {
                    index++
                    if (index >= source.length) break
                    when (val escaped = source[index]) {
                        'n' -> bytes.write('\n'.code)
                        'r' -> bytes.write('\r'.code)
                        't' -> bytes.write('\t'.code)
                        'b' -> bytes.write(8)
                        'f' -> bytes.write(12)
                        '\n' -> Unit
                        '\r' -> {
                            if (index + 1 < source.length && source[index + 1] == '\n') index++
                        }

                        in '0'..'7' -> {
                            var value = escaped - '0'
                            var digits = 1
                            while (digits < 3 && index + 1 < source.length && source[index + 1] in '0'..'7') {
                                index++
                                value = value * 8 + (source[index] - '0')
                                digits++
                            }
                            bytes.write(value and 0xFF)
                        }

                        else -> bytes.write(escaped.code and 0xFF)
                    }
                    index++
                }

                ch == '(' -> {
                    depth++
                    bytes.write('('.code)
                    index++
                }

                ch == ')' -> {
                    index++
                    depth--
                    if (depth == 0) break
                    bytes.write(')'.code)
                }

                else -> {
                    bytes.write(ch.code and 0xFF)
                    index++
                }
            }
        }
        return decodeStringBytes(bytes.toByteArray()) to index
    }

    private fun readHexString(
        source: String,
        start: Int,
    ): Pair<String, Int> {
        val bytes = ByteArrayOutputStream()
        var high = -1
        var index = start + 1
        while (index < source.length) {
            val digit = hexValue(source[index].code)
            index++
            if (digit >= 0) {
                if (high < 0) {
                    high = digit
                } else {
                    bytes.write((high shl 4) or digit)
                    high = -1
                }
            } else if (source[index - 1] == '>') {
                break
            }
        }
        if (high >= 0) bytes.write(high shl 4)
        return decodeStringBytes(bytes.toByteArray()) to index
    }

    private fun decodeStringBytes(bytes: ByteArray): String =
        when {
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)

            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)

            else -> {
                val result = StringBuilder(bytes.size)
                for (byte in bytes) {
                    val value = byte.toInt() and 0xFF
                    result.append(if (value in 0x80..0x9F) winAnsiHigh[value - 0x80] else value.toChar())
                }
                result.toString()
            }
        }

    private fun collapse(raw: String): String =
        raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lineSequence()
            .map { it.trimEnd() }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

    private fun checkDeadline(started: Long) {
        if (System.nanoTime() - started > TIME_BUDGET_NANOS) {
            throw ScriptImportException(TIMEOUT_MESSAGE)
        }
    }

    private fun hexValue(value: Int): Int =
        when (value) {
            in '0'.code..'9'.code -> value - '0'.code
            in 'a'.code..'f'.code -> value - 'a'.code + 10
            in 'A'.code..'F'.code -> value - 'A'.code + 10
            else -> -1
        }

    private fun matches(
        bytes: ByteArray,
        at: Int,
        pattern: ByteArray,
    ): Boolean {
        if (at + pattern.size > bytes.size) return false
        for (index in pattern.indices) {
            if (bytes[at + index] != pattern[index]) return false
        }
        return true
    }

    private fun indexOfBytes(
        bytes: ByteArray,
        pattern: ByteArray,
        from: Int,
    ): Int {
        var index = maxOf(0, from)
        val last = bytes.size - pattern.size
        while (index <= last) {
            if (matches(bytes, index, pattern)) return index
            index++
        }
        return -1
    }

    private fun lastIndexOfBytes(
        bytes: ByteArray,
        pattern: ByteArray,
        from: Int,
        to: Int,
    ): Int {
        var index = minOf(to, bytes.size - pattern.size)
        while (index >= from) {
            if (matches(bytes, index, pattern)) return index
            index--
        }
        return -1
    }

    private val STREAM = "stream".toByteArray(Charsets.US_ASCII)
    private val END_STREAM = "endstream".toByteArray(Charsets.US_ASCII)
    private val OBJ = "obj".toByteArray(Charsets.US_ASCII)
    private val PDF_HEADER = "%PDF-".toByteArray(Charsets.US_ASCII)
    private val ENCRYPT = "/Encrypt".toByteArray(Charsets.US_ASCII)
}
