package com.accessoryTools.teleprompter.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.text.BidiFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

/**
 * Generates a real PDF with the platform `PdfDocument` and `Canvas.drawText`;
 * no third-party dependency is needed for export.
 *
 * Font limitation: Android's `Paint` uses system font fallback, so most
 * Unicode text renders, but complex-script shaping (Arabic joining,
 * ligatures) is not performed by `drawText`. RTL-dominant lines are wrapped
 * with `BidiFormatter` for sensible visual order; very rare glyphs may fall
 * back to a missing-glyph box.
 *
 * Round-trip limitation: `drawText` produces Type3 subset-font glyphs whose
 * mappings the bounded in-app extractor cannot decode. To keep the app's own
 * PDFs re-importable, a bounded `%TeleprompterText:1:` comment is appended
 * after `%%EOF` (see [PdfTextMarker]). It changes no page object or xref
 * offset, so external viewers render the file exactly as before.
 */
object PdfExporter {
    private val config =
        PdfPageLayoutConfig(
            pageWidthPt = 595f,
            pageHeightPt = 842f,
            marginPt = 54f,
            titleSizePt = 18f,
            bodySizePt = 12f,
            bodyLineHeightPt = 17f,
            footerSizePt = 9f,
            titleGapPt = 10f,
        )

    suspend fun write(
        context: Context,
        uri: Uri,
        title: String,
        content: String,
    ) = withContext(Dispatchers.IO) {
        val stream =
            context.contentResolver.openOutputStream(uri)
                ?: error("Could not open the selected file for writing.")
        stream.use { writeTo(it, title, content) }
    }

    fun writeToFile(
        file: File,
        title: String,
        content: String,
    ) {
        file.parentFile?.mkdirs()
        file.outputStream().use { writeTo(it, title, content) }
    }

    private fun writeTo(
        stream: OutputStream,
        title: String,
        content: String,
    ) {
        val bodyPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = config.bodySizePt
                color = Color.BLACK
            }
        val titlePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = config.titleSizePt
                color = Color.BLACK
                typeface = Typeface.DEFAULT_BOLD
            }
        val footerPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = config.footerSizePt
                color = Color.DKGRAY
            }
        val layout =
            PdfPagination.layout(
                title = title,
                content = content,
                config = config,
                measureTitle = { titlePaint.measureText(visual(it)) },
                measureBody = { bodyPaint.measureText(visual(it)) },
            )
        val document = PdfDocument()
        try {
            layout.pages.forEach { page ->
                val pageInfo =
                    PdfDocument.PageInfo
                        .Builder(config.pageWidthPt.toInt(), config.pageHeightPt.toInt(), page.number)
                        .create()
                val pdfPage = document.startPage(pageInfo)
                drawPage(pdfPage.canvas, page, title, layout.pages.size, bodyPaint, titlePaint, footerPaint)
                document.finishPage(pdfPage)
            }
            document.writeTo(stream)
            // Trailing comment: appending after %%EOF leaves every xref offset
            // and page object untouched, so external viewers are unaffected.
            stream.write(PdfTextMarker.markerLine(content))
            stream.flush()
        } finally {
            document.close()
        }
    }

    private fun drawPage(
        canvas: Canvas,
        page: PdfPage,
        title: String,
        pageCount: Int,
        bodyPaint: Paint,
        titlePaint: Paint,
        footerPaint: Paint,
    ) {
        canvas.drawColor(Color.WHITE)
        var baseline = config.marginPt + config.titleSizePt
        page.titleLines.forEach { line ->
            val drawn = clip(visual(line), config.contentWidthPt, titlePaint)
            canvas.drawText(drawn, config.marginPt, baseline, titlePaint)
            baseline += config.titleSizePt + 4f
        }
        baseline += config.titleGapPt

        page.lines.forEach { line ->
            val drawn = clip(visual(line), config.contentWidthPt, bodyPaint)
            canvas.drawText(drawn, config.marginPt, baseline, bodyPaint)
            baseline += config.bodyLineHeightPt
        }

        val rightLabel = "Page ${page.number} of $pageCount"
        val rightWidth = footerPaint.measureText(rightLabel)
        val leftTitle = title.replace('\n', ' ').ifBlank { "Untitled script" }
        val left = clip(leftTitle, config.contentWidthPt - rightWidth - 12f, footerPaint)
        val footerBaseline = config.pageHeightPt - config.marginPt / 2f
        canvas.drawText(left, config.marginPt, footerBaseline, footerPaint)
        canvas.drawText(
            rightLabel,
            config.pageWidthPt - config.marginPt - rightWidth,
            footerBaseline,
            footerPaint,
        )
    }

    /** RTL-dominant lines are put in visual order; LTR lines are left untouched. */
    private fun visual(line: String): String {
        val firstStrong = line.firstOrNull { character ->
            val direction = Character.getDirectionality(character)
            direction == Character.DIRECTIONALITY_LEFT_TO_RIGHT ||
                direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
                direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC ||
                direction == Character.DIRECTIONALITY_ARABIC_NUMBER
        } ?: return line
        val direction = Character.getDirectionality(firstStrong)
        val rtl =
            direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
                direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
        return if (rtl) BidiFormatter.getInstance().unicodeWrap(line) else line
    }

    /** Last-resort guard so a line can never run past the printable width. */
    private fun clip(
        text: String,
        maxWidth: Float,
        paint: Paint,
    ): String {
        if (paint.measureText(text) <= maxWidth) return text
        val count = paint.breakText(text, true, maxWidth, null)
        return if (count <= 0) "" else text.take(count)
    }
}
