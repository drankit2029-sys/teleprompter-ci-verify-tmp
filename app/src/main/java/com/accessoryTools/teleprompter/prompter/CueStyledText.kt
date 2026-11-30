package com.accessoryTools.teleprompter.prompter

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.accessoryTools.teleprompter.data.Cue
import com.accessoryTools.teleprompter.data.CueType

/**
 * Converts cue markers into styled text for the prompter stage.
 *
 * Marker tokens are removed, note/bold/heading payloads get [SpanStyle]s, and
 * the result is wrapped with [WordWrap.wrapWithMapping] so the styles survive
 * inserted line breaks. All of this runs inside a Compose `remember`, i.e. only
 * when the script, settings or available width change — never in the draw loop.
 */
object CueStyledText {
    private val NOTE_ALPHA = 0.32f
    private val HEADING_SCALE = 1.22f

    data class Result(
        val text: AnnotatedString,
        /** Number of visible characters after marker removal. */
        val visibleLength: Int,
    )

    fun build(
        script: String,
        cues: List<Cue>,
        textColor: Color,
        baseFontSizeSp: Float,
        notesHidden: Boolean,
        maxWidthPx: Float,
        measure: (CharSequence) -> Float,
    ): Result {
        if (script.isEmpty()) {
            return Result(AnnotatedString(""), 0)
        }
        val hidden = BooleanArray(script.length)
        val styles = arrayOfNulls<SpanStyle>(script.length)

        val noteStyle = SpanStyle(color = textColor.copy(alpha = NOTE_ALPHA))
        val headingStyle =
            SpanStyle(
                fontWeight = FontWeight.Bold,
                fontSize = (baseFontSizeSp * HEADING_SCALE).sp,
            )
        val boldStyle = SpanStyle(fontWeight = FontWeight.Bold)

        cues.forEach { cue ->
            when (cue.type) {
                CueType.PAUSE -> {
                    hide(hidden, cue.offset, cue.markerEndOffset)
                }

                CueType.NOTE -> {
                    hide(hidden, cue.offset, cue.markerEndOffset)
                    val from = cue.markerEndOffset.coerceAtMost(script.length)
                    val to = cue.endOffset.coerceAtMost(script.length)
                    if (notesHidden) {
                        hide(hidden, from, to)
                    } else {
                        style(styles, from, to, noteStyle)
                    }
                }

                CueType.HEADING -> {
                    hide(hidden, cue.offset, cue.markerEndOffset)
                    style(
                        styles,
                        cue.markerEndOffset.coerceAtMost(script.length),
                        cue.endOffset.coerceAtMost(script.length),
                        headingStyle,
                    )
                }

                CueType.BOLD -> {
                    hide(hidden, cue.offset, cue.markerEndOffset)
                    hide(hidden, (cue.endOffset - 2).coerceAtLeast(cue.markerEndOffset), cue.endOffset)
                    style(
                        styles,
                        cue.markerEndOffset.coerceAtMost(script.length),
                        (cue.endOffset - 2).coerceAtMost(script.length),
                        boldStyle,
                    )
                }
            }
        }

        val display = StringBuilder(script.length)
        val displayStyles = mutableListOf<Triple<Int, Int, SpanStyle>>()
        var currentStyle: SpanStyle? = null
        var currentStart = 0
        for (index in script.indices) {
            if (hidden[index]) {
                if (currentStyle != null) {
                    displayStyles += Triple(currentStart, display.length, currentStyle)
                    currentStyle = null
                }
                continue
            }
            val nextStyle = styles[index]
            if (nextStyle != currentStyle) {
                if (currentStyle != null) {
                    displayStyles += Triple(currentStart, display.length, currentStyle)
                }
                currentStyle = nextStyle
                currentStart = display.length
            }
            display.append(script[index])
        }
        if (currentStyle != null) {
            displayStyles += Triple(currentStart, display.length, currentStyle)
        }

        val displayText = display.toString()
        val wrapped = WordWrap.wrapWithMapping(displayText, maxWidthPx, measure)
        // One pass over the wrapped text, then one pass per (usually short) style
        // range — never a nested scan of the whole document per cue.
        val minWrapped = IntArray(displayText.length + 1) { Int.MAX_VALUE }
        val maxWrapped = IntArray(displayText.length + 1) { -1 }
        wrapped.sourceOf.forEachIndexed { outputIndex, source ->
            if (source in 0 until displayText.length) {
                if (outputIndex < minWrapped[source]) minWrapped[source] = outputIndex
                if (outputIndex > maxWrapped[source]) maxWrapped[source] = outputIndex
            }
        }
        val annotated =
            buildAnnotatedString {
                append(wrapped.text)
                displayStyles.forEach { (from, to, style) ->
                    var min = Int.MAX_VALUE
                    var max = -1
                    for (source in from until to) {
                        if (minWrapped[source] < min) min = minWrapped[source]
                        if (maxWrapped[source] > max) max = maxWrapped[source]
                    }
                    if (min <= max) {
                        addStyle(style, min, max + 1)
                    }
                }
            }
        return Result(annotated, displayText.length)
    }

    private fun hide(
        hidden: BooleanArray,
        from: Int,
        to: Int,
    ) {
        for (index in from.coerceAtLeast(0) until to.coerceAtMost(hidden.size)) {
            hidden[index] = true
        }
    }

    private fun style(
        styles: Array<SpanStyle?>,
        from: Int,
        to: Int,
        style: SpanStyle,
    ) {
        for (index in from.coerceAtLeast(0) until to.coerceAtMost(styles.size)) {
            styles[index] = style
        }
    }
}
