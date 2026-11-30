package com.accessoryTools.teleprompter.data

import kotlin.math.roundToInt

data class Script(
    val id: String,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
    val favorite: Boolean = false,
    val stage: StageSettings? = null,
    val lastPosition: Float = 0f,
    val lastOpenedAt: Long = 0L,
    val words: Int = wordCount(content),
    val characters: Int = content.length,
    // v3 fields. Defaults keep every existing v1/v2 .tpscript file readable.
    val folder: String? = null,
    val tags: List<String> = emptyList(),
    // v4 field: named jump points into the script. v1/v2/v3 files load empty.
    val bookmarks: List<Bookmark> = emptyList(),
)

/**
 * A named position in a script. [offset] is an exact character offset into
 * [Script.content]; [progress] is the fraction (0..1) written alongside it for
 * human-readable backups. Reads prefer the offset and fall back to progress.
 *
 * [anchor] is a short verbatim snippet captured at creation (up to
 * [MAX_BOOKMARK_ANCHOR_LENGTH] chars). Offsets alone go stale when text is
 * edited above a bookmark, so repository writes reconcile the bookmark against
 * this snippet. Empty anchors are legacy v3/v4 bookmarks and are kept as-is.
 */
data class Bookmark(
    val id: String,
    val label: String,
    val offset: Int,
    val progress: Float = 0f,
    val anchor: String = "",
    /** Distance from the start of [anchor] to the bookmark offset (0 for legacy files). */
    val anchorEndOffset: Int = 0,
)

const val MAX_BOOKMARK_LABEL_LENGTH = 60
const val MAX_BOOKMARKS_PER_SCRIPT = 200
const val MAX_BOOKMARK_ANCHOR_LENGTH = 40

private const val MAX_BOOKMARK_ANCHOR_BEFORE = MAX_BOOKMARK_ANCHOR_LENGTH / 2

private fun bookmarkAnchorStart(
    content: String,
    offset: Int,
): Int = (offset.coerceIn(0, content.length) - MAX_BOOKMARK_ANCHOR_BEFORE).coerceIn(0, content.length)

/**
 * Verbatim context around [offset] (up to [MAX_BOOKMARK_ANCHOR_LENGTH] chars,
 * half before / half after). A window rather than a pure forward slice also
 * anchors bookmarks placed at the very end of the script.
 */
fun bookmarkAnchor(
    content: String,
    offset: Int,
): String {
    val start = bookmarkAnchorStart(content, offset)
    val end = (start + MAX_BOOKMARK_ANCHOR_LENGTH).coerceAtMost(content.length)
    return content.substring(start, end)
}

/** Where the bookmark sits inside its anchor window. */
fun bookmarkAnchorEndOffset(
    content: String,
    offset: Int,
): Int = offset.coerceIn(0, content.length) - bookmarkAnchorStart(content, offset)

/**
 * Re-locates bookmarks in newly edited [content]. A bookmark whose anchor is
 * still present is kept with its offset updated to the matching snippet; one
 * whose anchor was deleted is dropped. Legacy bookmarks with no anchor (older
 * v3/v4 files) cannot be verified, so they survive with a clamped offset.
 */
fun reconcileBookmarks(
    content: String,
    bookmarks: List<Bookmark>,
): List<Bookmark> =
    bookmarks.mapNotNull { bookmark ->
        val anchor = bookmark.anchor.take(MAX_BOOKMARK_ANCHOR_LENGTH)
        if (anchor.isEmpty()) {
            val safeOffset = bookmark.offset.coerceIn(0, content.length)
            bookmark.copy(
                offset = safeOffset,
                progress = bookmarkProgress(safeOffset, content.length),
            )
        } else {
            val index = matchingAnchorIndex(content, anchor, bookmark.offset)
            if (index < 0) {
                null
            } else {
                val restored = (index + bookmark.anchorEndOffset.coerceIn(0, anchor.length)).coerceIn(0, content.length)
                bookmark.copy(
                    offset = restored,
                    progress = bookmarkProgress(restored, content.length),
                )
            }
        }
    }

/** Index of the anchor occurrence nearest the previous offset (insertions above shift it). */
private fun matchingAnchorIndex(
    content: String,
    anchor: String,
    previousOffset: Int,
): Int {
    if (anchor.length > content.length) {
        return -1
    }
    var from = 0
    var best = -1
    var bestDistance = Int.MAX_VALUE
    while (from <= content.length - anchor.length) {
        val found = content.indexOf(anchor, from)
        if (found < 0) {
            break
        }
        val distance = kotlin.math.abs(found - previousOffset)
        if (distance < bestDistance) {
            best = found
            bestDistance = distance
        }
        from = found + 1
    }
    return best
}

/** Bookmark labels are single-line, printable and never blank. */
fun sanitizeBookmarkLabel(value: String?): String =
    value
        .orEmpty()
        .map { if (it.isISOControl()) ' ' else it }
        .joinToString("")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(MAX_BOOKMARK_LABEL_LENGTH)
        .trim()
        .ifBlank { "Bookmark" }

fun bookmarkProgress(
    offset: Int,
    charCount: Int,
): Float =
    if (charCount > 0) {
        offset.coerceIn(0, charCount).toFloat() / charCount.toFloat()
    } else {
        0f
    }

private const val MAX_FOLDER_LENGTH = 80
private const val MAX_TAG_LENGTH = 48
private const val MAX_TAGS = 12

/** Folder names are single-line labels; blank or malformed values mean "no folder". */
fun sanitizeFolder(value: String?): String? =
    value
        .orEmpty()
        .map { if (it.isISOControl() || it == ',') ' ' else it }
        .joinToString("")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(MAX_FOLDER_LENGTH)
        .trim()
        .ifBlank { null }

/** Tags are short, printable, comma-free labels; blank/malformed values are dropped. */
fun sanitizeTag(value: String?): String? =
    value
        .orEmpty()
        .map { if (it.isISOControl() || it == ',') ' ' else it }
        .joinToString("")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(MAX_TAG_LENGTH)
        .trim()
        .ifBlank { null }

/** Deduplicates case-insensitively, drops bad values and caps the number of tags. */
fun sanitizeTags(values: Collection<String>?): List<String> {
    val seen = HashSet<String>()
    return values
        .orEmpty()
        .mapNotNull(::sanitizeTag)
        .filter { seen.add(it.lowercase()) }
        .take(MAX_TAGS)
}

fun wordCount(text: String): Int {
    val trimmed = text.trim()
    return if (trimmed.isEmpty()) {
        0
    } else {
        trimmed.split(WhitespaceRegex).size
    }
}

fun readingSeconds(
    words: Int,
    wpm: Float,
): Int = ((words / wpm.coerceAtLeast(1f)) * 60f).roundToInt().coerceAtLeast(1)

fun formatDuration(seconds: Int): String {
    val minutes = seconds / 60
    val remainder = seconds % 60
    return when {
        minutes >= 60 -> {
            val hours = minutes / 60
            val rest = minutes % 60
            "${hours}h ${rest}m"
        }

        minutes > 0 -> {
            "${minutes}m ${remainder}s"
        }

        else -> {
            "${remainder}s"
        }
    }
}

fun titleFromContent(
    text: String,
    fallback: String,
): String {
    val firstLine =
        text
            .lineSequence()
            .map { it.trim().trimStart('#').trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
    return firstLine.take(60).ifBlank { fallback }
}

fun normalizeScriptText(text: String): String =
    text
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .removePrefix("\uFEFF")
        .trim()

private val WhitespaceRegex = Regex("\\s+")
