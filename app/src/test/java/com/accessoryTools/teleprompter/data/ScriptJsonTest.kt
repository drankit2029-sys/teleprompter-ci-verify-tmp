package com.accessoryTools.teleprompter.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptJsonTest {
    private fun baseScript() =
        Script(
            id = "script-1",
            title = "Opening",
            content = "Hello world",
            createdAt = 1L,
            updatedAt = 2L,
        )

    @Test
    fun v2FileWithoutNewFieldsLoadsWithSafeDefaults() {
        val v2 =
            JSONObject()
                .put("version", 2)
                .put("id", "script-1")
                .put("title", "Opening")
                .put("content", "Hello world")
                .put("createdAt", 1L)
                .put("updatedAt", 2L)
                .put("words", 2)
                .put("characters", 11)
                .put(
                    "stage",
                    JSONObject()
                        .put("speedWpm", 160)
                        .put("font", "SERIF"),
                ).toString()
        val script = scriptFromJson(v2)
        assertNull(script.folder)
        assertTrue(script.tags.isEmpty())
        assertEquals("Opening", script.title)
        assertEquals(StageFont.SERIF, script.stage?.font)
        assertEquals(160f, script.stage?.speedWpm)
    }

    @Test
    fun v3RoundTripKeepsFolderTagsAndVersion() {
        val script =
            baseScript().copy(
                folder = "Work",
                tags = listOf("draft", "interview"),
                stage = StageSettings(speedWpm = 180f, background = StageBackground.NAVY),
            )
        val json = JSONObject(scriptToJson(script))
        assertEquals(SCRIPT_FORMAT_VERSION, json.getInt("version"))
        assertEquals("Work", json.getString("folder"))
        assertEquals("draft", json.getJSONArray("tags").getString(0))
        val restored = scriptFromJson(json.toString())
        assertEquals(script.folder, restored.folder)
        assertEquals(script.tags, restored.tags)
        assertEquals(script.stage?.speedWpm, restored.stage?.speedWpm)
        assertEquals(script.stage?.background, restored.stage?.background)
        assertEquals(script.content, restored.content)
    }

    @Test
    fun nullFolderIsWrittenAsJsonNullAndReadBack() {
        val json = JSONObject(scriptToJson(baseScript()))
        assertTrue(json.has("folder"))
        assertEquals(JSONObject.NULL, json.get("folder"))
        assertEquals(0, json.getJSONArray("tags").length())
        assertNull(scriptFromJson(json.toString()).folder)
        assertTrue(scriptFromJson(json.toString()).tags.isEmpty())
    }

    @Test
    fun malformedFolderAndTagsAreTolerated() {
        val badTypes =
            JSONObject()
                .put("version", 3)
                .put("id", "script-2")
                .put("content", "Hi")
                .put("folder", 123)
                .put("tags", JSONObject().put("oops", true))
        val script = scriptFromJson(badTypes.toString())
        assertNull(script.folder)
        assertTrue(script.tags.isEmpty())
        assertEquals("Untitled script", script.title)

        val mixed =
            JSONObject()
                .put("version", 3)
                .put("id", "script-3")
                .put("content", "Hi")
                .put("folder", "  Work\nFolder  ")
                .put(
                    "tags",
                    JSONArray()
                        .put(42)
                        .put(JSONObject.NULL)
                        .put("  draft  ")
                        .put("draft")
                        .put("bad\ntag")
                        .put(""),
                )
        val cleaned = scriptFromJson(mixed.toString())
        assertEquals("Work Folder", cleaned.folder)
        assertEquals(listOf("draft", "bad tag"), cleaned.tags)
    }

    @Test
    fun missingIdGetsFreshIdInsteadOfThrowing() {
        val json = JSONObject().put("version", 2).put("content", "Hi")
        val script = scriptFromJson(json.toString())
        assertTrue(script.id.isNotBlank())
        assertFalse(script.id.contains('/'))
    }

    @Test
    fun sanitizersTrimCapAndDeduplicate() {
        assertNull(sanitizeFolder("   "))
        assertNull(sanitizeTag(null))
        assertEquals("News Desk", sanitizeFolder("News,\nDesk   "))
        assertEquals(80, sanitizeFolder("a".repeat(200))?.length)
        assertEquals("b".repeat(48), sanitizeTag("b".repeat(200)))
        assertEquals(listOf("one", "two three"), sanitizeTags(listOf(" one ", "ONE", "two\nthree", "", "   ")))
        assertEquals((1..12).map { "tag$it" }, sanitizeTags((1..20).map { "tag$it" }))
    }
}
