package com.accessoryTools.teleprompter.data

/**
 * Geometry for generated PDFs, in PostScript points (1 pt = 1/72 inch).
 * A4 is 595x842 pt; margins keep text away from the printable edge on narrow
 * pages as well as on wide ones.
 */
data class PdfPageLayoutConfig(
    val pageWidthPt: Float = 595f,
    val pageHeightPt: Float = 842f,
    val marginPt: Float = 54f,
    val titleSizePt: Float = 18f,
    val bodySizePt: Float = 12f,
    val bodyLineHeightPt: Float = 17f,
    val footerSizePt: Float = 9f,
    val titleGapPt: Float = 10f,
) {
    val contentWidthPt: Float get() = pageWidthPt - marginPt * 2f
}

data class PdfPage(
    val number: Int,
    val lines: List<String>,
    val titleLines: List<String> = emptyList(),
)

data class PdfLayout(
    val pages: List<PdfPage>,
    val wrappedLineCount: Int,
)

/**
 * Pure layout math shared by the JVM tests and [PdfExporter]. The caller
 * supplies a measurement lambda so tests stay JVM-only while the app measures
 * with a real Android `Paint`.
 */
object PdfPagination {
    /**
     * Greedy word wrap. Existing newlines are preserved as blank lines; words
     * longer than the available width are broken by character so nothing is
     * clipped on narrow pages.
     */
    fun wrapText(
        text: String,
        maxWidth: Float,
        measure: (String) -> Float,
    ): List<String> {
        val result = mutableListOf<String>()
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        if (normalized.isBlank()) return result
        for (paragraph in normalized.split('\n')) {
            if (paragraph.isEmpty()) {
                result.add("")
                continue
            }
            var current = ""
            for (word in paragraph.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (measure(candidate) <= maxWidth) {
                    current = candidate
                    continue
                }
                if (current.isNotEmpty()) {
                    result.add(current)
                    current = ""
                }
                if (measure(word) <= maxWidth) {
                    current = word
                    continue
                }
                var chunk = ""
                for (character in word) {
                    val extended = chunk + character
                    if (chunk.isNotEmpty() && measure(extended) > maxWidth) {
                        result.add(chunk)
                        chunk = ""
                    }
                    chunk += character
                }
                current = chunk
            }
            if (current.isNotEmpty()) result.add(current)
        }
        return result
    }

    /** Number of body lines that fit on a page, given lines reserved for the title. */
    fun bodyLinesPerPage(
        config: PdfPageLayoutConfig,
        titleLineCount: Int,
    ): Int {
        val top = config.marginPt
        val bottom = config.pageHeightPt - config.marginPt
        val footerReserve = config.footerSizePt + config.marginPt / 2f
        val titleReserve =
            if (titleLineCount == 0) {
                0f
            } else {
                titleLineCount * (config.titleSizePt + 4f) + config.titleGapPt
            }
        val available = bottom - top - footerReserve - titleReserve
        return maxOf(1, Math.floor(available.toDouble() / config.bodyLineHeightPt).toInt())
    }

    /** Builds the complete paginated layout, including the title-only first page. */
    fun layout(
        title: String,
        content: String,
        config: PdfPageLayoutConfig,
        measureTitle: (String) -> Float,
        measureBody: (String) -> Float,
    ): PdfLayout {
        val singleLineTitle = title.replace('\n', ' ').trim().ifBlank { "Untitled script" }
        val titleLines =
            wrapText(singleLineTitle, config.contentWidthPt, measureTitle)
                .take(2)
                .map { it.trim() }
                .ifEmpty { listOf(singleLineTitle) }
        val lines = wrapText(content, config.contentWidthPt, measureBody)
        val firstCapacity = bodyLinesPerPage(config, titleLines.size)
        val laterCapacity = bodyLinesPerPage(config, titleLineCount = 0)

        val pages = mutableListOf<PdfPage>()
        var index = 0
        while (index < lines.size || pages.isEmpty()) {
            val capacity = if (pages.isEmpty()) firstCapacity else laterCapacity
            val slice = lines.drop(index).take(capacity)
            pages.add(
                PdfPage(
                    number = pages.size + 1,
                    lines = slice,
                    titleLines = if (pages.isEmpty()) titleLines else emptyList(),
                ),
            )
            if (slice.isEmpty()) break
            index += slice.size
        }
        return PdfLayout(pages = pages, wrappedLineCount = lines.size)
    }
}
