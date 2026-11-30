package com.accessoryTools.teleprompter.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Anchor-based bookmark reconciliation and backwards-compatible JSON loading. */
class BookmarkAnchorTest {
    private val content = "Opening line\nVERBATIM ANCHOR TEXT\nClosing line\n"

    private fun bookmarkAt(
        text: String,
        offset: Int,
        id: String = "bm-1",
    ): Bookmark =
        Bookmark(
            id = id,
            label = "Mark",
            offset = offset,
            progress = bookmarkProgress(offset, text.length),
            anchor = bookmarkAnchor(text, offset),
            anchorEndOffset = bookmarkAnchorEndOffset(text, offset),
        )

    @Test
    fun bookmarkCapturesUpToFortyCharactersAroundOffset() {
        val long = "0123456789".repeat(8)
        val anchor = bookmarkAnchor(long, 27)
        assertEquals(MAX_BOOKMARK_ANCHOR_LENGTH, anchor.length)
        assertEquals(long.substring(7, 47), anchor)
        assertEquals(20, bookmarkAnchorEndOffset(long, 27))
        assertEquals("abc", bookmarkAnchor("abc", 99))
        // Even a bookmark at the very end gets a usable (trailing) anchor.
        assertEquals(20, bookmarkAnchorEndOffset(long, long.length))
        assertEquals(long.takeLast(MAX_BOOKMARK_ANCHOR_LENGTH / 2), bookmarkAnchor(long, long.length))
    }

    @Test
    fun deletingAnchorTextRemovesBookmark() {
        val offset = content.indexOf("VERBATIM")
        val bookmark = bookmarkAt(content, offset)
        assertTrue(bookmark.anchor.isNotEmpty())
        // The surrounding text is still present; only the anchored snippet is deleted.
        val edited = content.replace("VERBATIM ANCHOR TEXT", "")
        val result = reconcileBookmarks(edited, listOf(bookmark))
        assertTrue("Deleted anchor must drop the bookmark", result.isEmpty())
    }

    @Test
    fun endOfTextBookmarkIsAnchoredAndRemovedWhenTailIsDeleted() {
        val bookmark = bookmarkAt(content, content.length)
        assertTrue("End bookmark must have an anchor", bookmark.anchor.isNotEmpty())
        assertEquals(20, bookmark.anchorEndOffset)
        assertTrue(reconcileBookmarks(content, listOf(bookmark)).isNotEmpty())
        val shortened = content.dropLast(30)
        assertTrue("Deleting the anchored tail must drop the bookmark", reconcileBookmarks(shortened, listOf(bookmark)).isEmpty())
    }

    @Test
    fun textMovedEarlierUpdatesOffsetToNewIndex() {
        val oldOffset = content.indexOf("VERBATIM")
        val bookmark = bookmarkAt(content, oldOffset)
        val prefix = "Introduced heading\n"
        val moved = prefix + content
        val result = reconcileBookmarks(moved, listOf(bookmark))
        assertEquals(1, result.size)
        assertEquals(oldOffset + prefix.length, result[0].offset)
        assertEquals("VERBATIM ANCHOR TEXT", moved.substring(result[0].offset, result[0].offset + 20))
        assertEquals(bookmark.anchor, result[0].anchor)
        assertEquals(bookmarkProgress(result[0].offset, moved.length), result[0].progress, 0.0001f)
    }

    @Test
    fun nearestDuplicateWinsAndOutOfRangeAnchorsAreDropped() {
        val duplicated = "ANCHOR here\n...\nANCHOR here\nend"
        val bookmark = Bookmark(id = "bm", label = "Mark", offset = duplicated.lastIndexOf("ANCHOR"), anchor = "ANCHOR here")
        val result = reconcileBookmarks(duplicated, listOf(bookmark))
        assertEquals(duplicated.lastIndexOf("ANCHOR"), result.single().offset)
        assertTrue(reconcileBookmarks("no match", listOf(bookmark)).isEmpty())
    }

    @Test
    fun legacyBookmarksWithoutAnchorSurviveAndClamp() {
        val legacy = Bookmark(id = "legacy", label = "Old", offset = 500)
        val result = reconcileBookmarks("short", listOf(legacy))
        assertEquals(1, result.size)
        assertEquals(5, result[0].offset)
        assertEquals("", result[0].anchor)
    }

    @Test
    fun v3AndV4JsonWithoutAnchorStillLoads() {
        for (version in 3..4) {
            val json =
                JSONObject()
                    .put("version", version)
                    .put("id", "script-1")
                    .put("title", "Old")
                    .put("content", content)
                    .put(
                        "bookmarks",
                        JSONArray().put(
                            JSONObject()
                                .put("id", "legacy")
                                .put("label", "Old mark")
                                .put("offset", 13),
                        ),
                    )
            val script = scriptFromJson(json.toString())
            assertEquals(1, script.bookmarks.size)
            assertEquals("legacy", script.bookmarks[0].id)
            assertEquals(13, script.bookmarks[0].offset)
            assertEquals("", script.bookmarks[0].anchor)
        }
    }

    @Test
    fun anchorRoundTripsThroughJsonAndIsCapped() {
        val script =
            Script(
                id = "script-1",
                title = "Anchor demo",
                content = content,
                createdAt = 1L,
                updatedAt = 2L,
                bookmarks = listOf(bookmarkAt(content, content.indexOf("VERBATIM"))),
            )
        val restored = scriptFromJson(scriptToJson(script))
        assertEquals(script.bookmarks[0].anchor, restored.bookmarks[0].anchor)
        assertEquals(script.bookmarks[0].anchorEndOffset, restored.bookmarks[0].anchorEndOffset)
        assertEquals(script.bookmarks[0].offset, restored.bookmarks[0].offset)
        assertTrue(restored.bookmarks[0].anchor.length <= MAX_BOOKMARK_ANCHOR_LENGTH)

        val overlong = script.copy(bookmarks = listOf(bookmarkAt(content, 0).copy(anchor = "z".repeat(200))))
        assertEquals(MAX_BOOKMARK_ANCHOR_LENGTH, JSONObject(scriptToJson(overlong)).getJSONArray("bookmarks").getJSONObject(0).getString("anchor").length)
    }
}
