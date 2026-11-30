package com.accessoryTools.teleprompter.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptBookmarkJsonTest {
    private fun baseScript() =
        Script(
            id = "script-1",
            title = "Cue demo",
            content = "0123456789".repeat(10),
            createdAt = 1L,
            updatedAt = 2L,
        )

    @Test
    fun roundTripKeepsBookmarksAndVersion() {
        val script =
            baseScript().copy(
                bookmarks =
                    listOf(
                        Bookmark(id = "bm-1", label = "Intro", offset = 12, progress = 0.12f),
                        Bookmark(id = "bm-2", label = "Second verse", offset = 75, progress = 0.75f),
                    ),
            )
        val json = JSONObject(scriptToJson(script))
        assertEquals(SCRIPT_FORMAT_VERSION, json.getInt("version"))
        val array = json.getJSONArray("bookmarks")
        assertEquals(2, array.length())
        assertEquals("bm-1", array.getJSONObject(0).getString("id"))
        assertEquals(12, array.getJSONObject(0).getInt("offset"))
        assertEquals(0.12, array.getJSONObject(0).getDouble("progress"), 0.0001)

        val restored = scriptFromJson(json.toString())
        assertEquals(2, restored.bookmarks.size)
        assertEquals("bm-1", restored.bookmarks[0].id)
        assertEquals("Intro", restored.bookmarks[0].label)
        assertEquals(12, restored.bookmarks[0].offset)
        assertEquals("Second verse", restored.bookmarks[1].label)
        assertEquals(75, restored.bookmarks[1].offset)
        assertEquals(0.75f, restored.bookmarks[1].progress, 0.0001f)
        assertEquals(script.content, restored.content)
    }

    @Test
    fun v2AndV3FilesWithoutBookmarksLoadEmpty() {
        for (version in 2..3) {
            val json =
                JSONObject()
                    .put("version", version)
                    .put("id", "script-1")
                    .put("title", "Old")
                    .put("content", "Hello world")
                    .put("folder", "Work")
                    .put("tags", JSONArray().put("draft"))
            val script = scriptFromJson(json.toString())
            assertTrue(script.bookmarks.isEmpty())
            assertEquals("Work", script.folder)
            assertEquals(listOf("draft"), script.tags)
        }
    }

    @Test
    fun malformedBookmarkEntriesAreTolerated() {
        val json =
            JSONObject()
                .put("version", 4)
                .put("id", "script-1")
                .put("content", "0123456789".repeat(10))
                .put(
                    "bookmarks",
                    JSONArray()
                        .put(42) // wrong type
                        .put(JSONObject.NULL)
                        .put(JSONObject().put("id", "good").put("label", "  Okay\nnow ").put("offset", 500))
                        .put(JSONObject().put("id", "good").put("label", "duplicate id").put("offset", 20))
                        .put(JSONObject().put("id", "bad-file").put("label", "path").put("offset", -10))
                        .put(JSONObject().put("id", "fraction").put("label", "From progress").put("progress", 0.25))
                        .put(JSONObject().put("id", "nan").put("offset", "NaN")),
                )
        val bookmarks = scriptFromJson(json.toString()).bookmarks
        assertEquals(5, bookmarks.size)
        assertEquals("good", bookmarks[0].id)
        assertEquals("Okay now", bookmarks[0].label)
        assertEquals(100, bookmarks[0].offset)
        assertEquals("duplicate id", bookmarks[1].label)
        assertEquals(20, bookmarks[1].offset)
        assertEquals("bad-file", bookmarks[2].id)
        assertEquals(0, bookmarks[2].offset)
        assertEquals("From progress", bookmarks[3].label)
        assertEquals(25, bookmarks[3].offset)
        assertEquals("nan", bookmarks[4].id)
        assertEquals(0, bookmarks[4].offset)
        assertTrue(bookmarks.all { it.id.matches(Regex("^[A-Za-z0-9._-]{1,64}$")) })
    }

    @Test
    fun wrongBookmarkArrayShapeNeverThrows() {
        val script =
            scriptFromJson(
                JSONObject()
                    .put("content", "abc")
                    .put("bookmarks", JSONObject().put("oops", true))
                    .toString(),
            )
        assertTrue(script.bookmarks.isEmpty())
    }

    @Test
    fun labelsAndProgressAreSanitized() {
        assertEquals("Bookmark", sanitizeBookmarkLabel("   "))
        assertEquals("A B", sanitizeBookmarkLabel("  A\nB  "))
        assertEquals(60, sanitizeBookmarkLabel("x".repeat(200)).length)
        assertEquals(0f, bookmarkProgress(5, 0), 0f)
        assertEquals(0.25f, bookmarkProgress(25, 100), 0f)
        assertEquals(1f, bookmarkProgress(500, 100), 0f)
        assertEquals(0f, bookmarkProgress(-5, 100), 0f)
    }

    @Test
    fun bookmarkCapIsAppliedOnWrite() {
        val bookmarks = (1..250).map { Bookmark(id = "bm$it", label = "B$it", offset = it) }
        val json = JSONObject(scriptToJson(baseScript().copy(bookmarks = bookmarks)))
        assertEquals(MAX_BOOKMARKS_PER_SCRIPT, json.getJSONArray("bookmarks").length())
        assertEquals(MAX_BOOKMARKS_PER_SCRIPT, scriptFromJson(json.toString()).bookmarks.size)
    }
}
