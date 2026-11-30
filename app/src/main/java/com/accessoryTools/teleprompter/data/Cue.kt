package com.accessoryTools.teleprompter.data

/** Every cue marker the editor/stage recognise. */
enum class CueType {
    PAUSE,
    NOTE,
    HEADING,
    BOLD,
}

/**
 * A detected cue marker. Offsets are exact indices into the *original* script
 * text (before any word wrapping or marker removal):
 *
 * - [offset]                 marker start (`[`, `#` or the first `*`).
 * - [markerEndOffset]        first index after the marker token itself.
 * - [endOffset]              first index after the cue's payload. For a pause
 *                            this equals [markerEndOffset]; for notes,
 *                            headings and bold it includes the styled text.
 *
 * [label] carries the note/heading/bold text (or a short pause description),
 * [durationSeconds] is used only for timed pauses.
 */
data class Cue(
    val type: CueType,
    val offset: Int,
    val markerEndOffset: Int,
    val endOffset: Int,
    val durationSeconds: Float = 0f,
    val label: String = "",
) {
    val displayLabel: String
        get() =
            when (type) {
                CueType.PAUSE ->
                    if (durationSeconds > 0f) {
                        "Pause ${durationSeconds.toInt()}s"
                    } else {
                        "Pause"
                    }

                CueType.NOTE -> label.ifBlank { "Note" }
                CueType.HEADING -> label.ifBlank { "Heading" }
                CueType.BOLD -> label.ifBlank { "Bold" }
            }

    /** `[pause]` has no number and uses the short default; `[PAUSE n]` carries n. */
    val effectivePauseSeconds: Float
        get() =
            when {
                type != CueType.PAUSE -> 0f
                durationSeconds > 0f -> durationSeconds
                else -> DEFAULT_PAUSE_SECONDS
            }
}

const val DEFAULT_PAUSE_SECONDS: Float = 1f
private const val MAX_PAUSE_SECONDS = 60
private const val MAX_HEADING_MARKERS = 6

/**
 * Scans [content] left-to-right for cue markers. Malformed markers (bad pause
 * numbers, unclosed `**`, a `#` that is not at line start, unknown bracket
 * tokens) are ignored and never throw. Returned cues are ordered by [offset].
 */
fun parseCues(content: String): List<Cue> {
    if (content.isEmpty()) {
        return emptyList()
    }
    val cues = mutableListOf<Cue>()
    var index = 0
    while (index < content.length) {
        val char = content[index]
        when {
            char == '[' -> {
                val parsed = parseBracketCue(content, index)
                if (parsed != null) {
                    cues += parsed.cue
                    index = parsed.nextIndex
                    continue
                }
            }

            char == '*' && index + 1 < content.length && content[index + 1] == '*' -> {
                val close = content.indexOf("**", index + 2)
                if (close >= 0 && close > index + 2 && content.indexOf('\n', index + 2).let { it < 0 || it > close }) {
                    val inner = content.substring(index + 2, close).trim()
                    if (inner.isNotEmpty()) {
                        cues +=
                            Cue(
                                type = CueType.BOLD,
                                offset = index,
                                markerEndOffset = index + 2,
                                endOffset = close + 2,
                                label = inner,
                            )
                        index = close + 2
                        continue
                    }
                }
            }

            char == '#' && (index == 0 || content[index - 1] == '\n') -> {
                var markerEnd = index
                while (markerEnd < content.length && content[markerEnd] == '#' &&
                    markerEnd - index < MAX_HEADING_MARKERS
                ) {
                    markerEnd++
                }
                if (markerEnd > index && markerEnd < content.length && content[markerEnd].isWhitespace() &&
                    content[markerEnd] != '\n' && content[markerEnd] != '\r'
                ) {
                    while (markerEnd < content.length &&
                        (content[markerEnd] == ' ' || content[markerEnd] == '\t')
                    ) {
                        markerEnd++
                    }
                    val lineEnd = lineEnd(content, markerEnd)
                    val text = content.substring(markerEnd, lineEnd).trim()
                    if (text.isNotEmpty()) {
                        cues +=
                            Cue(
                                type = CueType.HEADING,
                                offset = index,
                                markerEndOffset = markerEnd,
                                endOffset = lineEnd,
                                label = text,
                            )
                        index = markerEnd
                        continue
                    }
                }
            }
        }
        index++
    }
    return cues.sortedBy { it.offset }
}

private data class BracketParse(
    val cue: Cue,
    val nextIndex: Int,
)

private fun parseBracketCue(
    content: String,
    start: Int,
): BracketParse? {
    val end = content.indexOf(']', start + 1)
    if (end < 0 || end - start > 16) {
        return null
    }
    // A stray ']' on a different line is not a marker.
    if (content.indexOf('\n', start + 1).let { it in (start + 1) until end }) {
        return null
    }
    val token = content.substring(start + 1, end)
    val next = end + 1
    return when {
        token.equals("pause", ignoreCase = true) ->
            BracketParse(
                Cue(CueType.PAUSE, start, next, next, label = "Pause"),
                next,
            )

        token.equals("note", ignoreCase = true) -> {
            val lineEnd = lineEnd(content, next)
            val text = content.substring(next, lineEnd).trim()
            BracketParse(
                Cue(CueType.NOTE, start, next, lineEnd, label = text),
                next,
            )
        }

        else -> parseTimedPause(content, token, start, next)
    }
}

private fun parseTimedPause(
    content: String,
    token: String,
    start: Int,
    next: Int,
): BracketParse? {
    val parts = token.split(Regex("\\s+"))
    if (parts.size != 2 || !parts[0].equals("pause", ignoreCase = true)) {
        return null
    }
    if (parts[1].length !in 1..3 || !parts[1].all { it in '0'..'9' }) {
        return null
    }
    val seconds = parts[1].toIntOrNull() ?: return null
    if (seconds < 1 || seconds > MAX_PAUSE_SECONDS) {
        return null
    }
    // Never read past the marker when computing a pause's range.
    return BracketParse(
        Cue(
            type = CueType.PAUSE,
            offset = start,
            markerEndOffset = next,
            endOffset = next,
            durationSeconds = seconds.toFloat(),
            label = "Pause $seconds" + "s",
        ),
        next,
    )
}

/** End of the line that contains [from], excluding CR/LF and trailing spaces. */
private fun lineEnd(
    content: String,
    from: Int,
): Int {
    var end = from
    while (end < content.length && content[end] != '\n' && content[end] != '\r') {
        end++
    }
    while (end > from && content[end - 1].isWhitespace()) {
        end--
    }
    return end
}

/** Small summary used by the editor's live cue-marker card. */
data class CueSummary(
    val pauses: Int = 0,
    val notes: Int = 0,
    val headings: Int = 0,
    val bolds: Int = 0,
    val pauseSeconds: Int = 0,
) {
    val total: Int get() = pauses + notes + headings + bolds

    companion object {
        fun of(cues: List<Cue>): CueSummary =
            CueSummary(
                pauses = cues.count { it.type == CueType.PAUSE },
                notes = cues.count { it.type == CueType.NOTE },
                headings = cues.count { it.type == CueType.HEADING },
                bolds = cues.count { it.type == CueType.BOLD },
                pauseSeconds = cues.sumOf { it.effectivePauseSeconds.toInt() },
            )
    }
}
