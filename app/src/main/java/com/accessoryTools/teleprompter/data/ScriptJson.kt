package com.accessoryTools.teleprompter.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * v3 added `folder`/`tags`; v4 added `bookmarks` (including the optional verbatim
 * `anchor` snippet); v5 adds the named display preset and the v2.1 look options
 * (focus line, outline, scrim, letter spacing). Older files remain readable.
 */
internal const val SCRIPT_FORMAT_VERSION = 5

private val SCRIPT_ID_PATTERN = Regex("^[A-Za-z0-9._-]{1,64}$")

internal fun scriptToJson(script: Script): String {
    val json =
        JSONObject()
            .put("version", SCRIPT_FORMAT_VERSION)
            .put("id", script.id)
            .put("title", script.title)
            .put("content", script.content)
            .put("createdAt", script.createdAt)
            .put("updatedAt", script.updatedAt)
            .put("favorite", script.favorite)
            .put("lastPosition", script.lastPosition.toDouble())
            .put("lastOpenedAt", script.lastOpenedAt)
            .put("words", script.words)
            .put("characters", script.characters)
    // JSONObject.put(key, null) removes the key; JSONObject.NULL keeps the field.
    json.put("folder", sanitizeFolder(script.folder) ?: JSONObject.NULL)
    json.put(
        "tags",
        JSONArray().apply {
            sanitizeTags(script.tags).forEach { tag -> put(tag) }
        },
    )
    json.put(
        "bookmarks",
        JSONArray().apply {
            script.bookmarks.take(MAX_BOOKMARKS_PER_SCRIPT).forEach { bookmark ->
                put(
                    JSONObject()
                        .put("id", bookmark.id)
                        .put("label", sanitizeBookmarkLabel(bookmark.label))
                        .put("offset", bookmark.offset.coerceIn(0, script.content.length))
                        .put("progress", bookmarkProgress(bookmark.offset, script.content.length).toDouble())
                        .put("anchor", bookmark.anchor.take(MAX_BOOKMARK_ANCHOR_LENGTH))
                        .put("anchorEndOffset", bookmark.anchorEndOffset.coerceIn(0, MAX_BOOKMARK_ANCHOR_LENGTH)),
                )
            }
        },
    )
    script.stage?.let { stage -> json.put("stage", stageToJson(stage)) }
    return json.toString()
}

internal fun scriptFromJson(text: String): Script = jsonToScript(JSONObject(text))

internal fun jsonToScript(json: JSONObject): Script {
    val content = json.optString("content").orEmpty()
    return Script(
        id =
            (json.opt("id") as? String)
                ?.takeIf { SCRIPT_ID_PATTERN.matches(it) }
                ?: java.util.UUID.randomUUID().toString(),
        title = json.optString("title").ifBlank { "Untitled script" },
        content = content,
        createdAt = json.optLong("createdAt"),
        updatedAt = json.optLong("updatedAt"),
        favorite = json.optBoolean("favorite"),
        stage = json.optJSONObject("stage")?.let(::jsonToStageSettings),
        lastPosition =
            (json.optDouble("lastPosition", 0.0).takeIf { it.isFinite() } ?: 0.0)
                .toFloat()
                .coerceIn(0f, 1f),
        lastOpenedAt = json.optLong("lastOpenedAt"),
        words = json.optInt("words", wordCount(content)),
        characters = json.optInt("characters", content.length),
        folder = jsonToFolder(json),
        tags = jsonToTags(json),
        bookmarks = jsonToBookmarks(json, content.length),
    )
}

/**
 * Accepts a string folder, JSON null, or any malformed value (ignored). Never throws
 * because of a single bad field.
 */
private fun jsonToFolder(json: JSONObject): String? =
    runCatching { (json.opt("folder") as? String)?.let(::sanitizeFolder) }.getOrNull()

/**
 * Accepts a JSON array of strings. A single string is kept as one tag; any other
 * shape (number, object, nested arrays, JSON null, missing field) yields no tags.
 */
private fun jsonToTags(json: JSONObject): List<String> =
    runCatching {
        when (val raw = json.opt("tags")) {
            is JSONArray ->
                sanitizeTags(
                    (0 until raw.length()).mapNotNull { index -> raw.opt(index) as? String },
                )

            is String -> sanitizeTag(raw)?.let(::listOf).orEmpty()
            null -> emptyList()
            else -> emptyList()
        }
    }.getOrDefault(emptyList())

/**
 * Accepts an array of bookmark objects. A single bad entry (wrong type, NaN,
 * missing offset) never prevents the script from loading: malformed entries are
 * dropped, and a valid `progress` fraction is used when `offset` is absent.
 */
private fun jsonToBookmarks(
    json: JSONObject,
    charCount: Int,
): List<Bookmark> =
    runCatching {
        val raw = json.opt("bookmarks") as? JSONArray ?: return emptyList()
        val seen = HashSet<String>()
        (0 until raw.length()).mapNotNull { index ->
            val entry = raw.opt(index) as? JSONObject ?: return@mapNotNull null
            val rawId = (entry.opt("id") as? String)?.trim().orEmpty()
            val id =
                if (rawId.isNotEmpty() && SCRIPT_ID_PATTERN.matches(rawId) && seen.add(rawId)) {
                    rawId
                } else {
                    java.util.UUID.randomUUID().toString()
                }
            val progress = entry.optDouble("progress", Double.NaN).takeIf { it.isFinite() }?.toFloat()
            val offset =
                when (val rawOffset = entry.opt("offset")) {
                    is Int -> rawOffset
                    is Number -> rawOffset.toInt()
                    null ->
                        progress
                            ?.coerceIn(0f, 1f)
                            ?.let { (it * charCount).toInt() }
                            ?: 0

                    else ->
                        progress
                            ?.coerceIn(0f, 1f)
                            ?.let { (it * charCount).toInt() }
                            ?: 0
                }.coerceIn(0, charCount.coerceAtLeast(0))
            Bookmark(
                id = id,
                label = sanitizeBookmarkLabel(entry.optString("label")),
                offset = offset,
                progress = progress?.coerceIn(0f, 1f) ?: bookmarkProgress(offset, charCount),
                // Older v3/v4 files have no anchor; an empty anchor keeps them loadable.
                anchor = (entry.opt("anchor") as? String).orEmpty().take(MAX_BOOKMARK_ANCHOR_LENGTH),
                anchorEndOffset = entry.optInt("anchorEndOffset", 0).coerceIn(0, MAX_BOOKMARK_ANCHOR_LENGTH),
            )
        }.take(MAX_BOOKMARKS_PER_SCRIPT)
    }.getOrDefault(emptyList())

internal fun stageToJson(stage: StageSettings): JSONObject =
    JSONObject()
        .put("speedWpm", stage.speedWpm.toDouble())
        .put("fontSizeSp", stage.fontSizeSp.toDouble())
        .put("focusFraction", stage.focusFraction.toDouble())
        .put("edgeAlpha", stage.edgeAlpha.toDouble())
        .put("marginDp", stage.marginDp.toDouble())
        .put("lineSpacing", stage.lineSpacing.toDouble())
        .put("font", stage.font.name)
        .put("weight", stage.weight.name)
        .put("alignment", stage.alignment.name)
        .put("textColor", stage.textColor.name)
        .put("background", stage.background.name)
        .put("mirrorHorizontal", stage.mirrorHorizontal)
        .put("mirrorVertical", stage.mirrorVertical)
        .put("countdownSeconds", stage.countdownSeconds)
        .put("loop", stage.loop)
        .put("keepAwake", stage.keepAwake)
        .put("panelTranslucent", stage.panelTranslucent)
        .put("customTextArgb", stage.customTextArgb)
        .put("customBackgroundArgb", stage.customBackgroundArgb)
        .put("notesHidden", stage.notesHidden)
        .put("displayPreset", stage.displayPreset?.key ?: JSONObject.NULL)
        .put("focusLine", stage.focusLine)
        .put("textOutline", stage.textOutline)
        .put("readingScrim", stage.readingScrim)
        .put("letterSpacingEm", stage.letterSpacingEm.toDouble())
        .apply {
            stage.customFontFile?.let { put("customFontFile", it) }
        }

internal fun jsonToStageSettings(json: JSONObject): StageSettings =
    StageSettings(
        speedWpm = json.optDouble("speedWpm", 140.0).toFloat(),
        fontSizeSp = json.optDouble("fontSizeSp", 46.0).toFloat(),
        focusFraction = json.optDouble("focusFraction", 0.3).toFloat(),
        edgeAlpha = json.optDouble("edgeAlpha", 0.28).toFloat(),
        marginDp = json.optDouble("marginDp", 28.0).toFloat(),
        lineSpacing = json.optDouble("lineSpacing", 1.34).toFloat(),
        font = enumValue(json.optString("font"), StageFont.SANS),
        weight = enumValue(json.optString("weight"), StageWeight.MEDIUM),
        alignment = enumValue(json.optString("alignment"), StageAlignment.CENTER),
        textColor = enumValue(json.optString("textColor"), StageTextColor.WARM_WHITE),
        background = enumValue(json.optString("background"), StageBackground.BLACK),
        mirrorHorizontal = json.optBoolean("mirrorHorizontal"),
        mirrorVertical = json.optBoolean("mirrorVertical"),
        countdownSeconds = json.optInt("countdownSeconds", 3),
        loop = json.optBoolean("loop"),
        keepAwake = json.optBoolean("keepAwake", true),
        panelTranslucent = json.optBoolean("panelTranslucent", false),
        customTextArgb = json.optInt("customTextArgb", 0xFFF7F4EC.toInt()),
        customBackgroundArgb = json.optInt("customBackgroundArgb", 0xFF000000.toInt()),
        customFontFile = json.optString("customFontFile").takeIf { it.isNotBlank() },
        notesHidden = json.optBoolean("notesHidden", false),
        displayPreset = (json.opt("displayPreset") as? String)?.let(DisplayPreset::fromKey),
        focusLine = json.optBoolean("focusLine", false),
        textOutline = json.optBoolean("textOutline", false),
        readingScrim = json.optBoolean("readingScrim", true),
        letterSpacingEm =
            json
                .optDouble("letterSpacingEm", 0.0)
                .takeIf { it.isFinite() }
                ?.toFloat() ?: 0f,
    ).sanitized()

private inline fun <reified T : Enum<T>> enumValue(
    value: String,
    fallback: T,
): T = enumValues<T>().firstOrNull { it.name == value } ?: fallback
