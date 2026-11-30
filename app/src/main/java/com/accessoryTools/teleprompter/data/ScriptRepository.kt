package com.accessoryTools.teleprompter.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.update
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ScriptRepository(
    context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver
    private val scriptsDir = File(appContext.filesDir, "scripts")
    private val trashDir = File(appContext.filesDir, "trash")

    private val _scripts = MutableStateFlow<List<Script>>(emptyList())
    val scripts: StateFlow<List<Script>> = _scripts.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    init {
        scope.launch {
            scriptsDir.mkdirs()
            trashDir.mkdirs()
            purgeTrash()
            _scripts.value = listScripts()
            _loading.value = false
        }
    }

    /** Trash holds full scripts deleted by the user; purge files older than 30 days. */
    private fun purgeTrash(maxAgeMs: Long = 30L * 24L * 60L * 60L * 1000L) {
        val cutoff = System.currentTimeMillis() - maxAgeMs
        trashDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
    }

    fun refresh() {
        scope.launch {
            _scripts.value = listScripts()
            _loading.value = false
        }
    }

    suspend fun listScripts(): List<Script> =
        withContext(Dispatchers.IO) {
            scriptsDir
                .listFiles { file -> file.isFile && file.extension == SCRIPT_EXTENSION }
                .orEmpty()
                .mapNotNull { file -> runCatching { readScript(file) }.getOrNull() }
                .sortedByDescending { script -> script.updatedAt }
        }

    suspend fun getScript(id: String): Script? =
        withContext(Dispatchers.IO) {
            val file = scriptFile(id)
            if (file.isFile) runCatching { readScript(file) }.getOrNull() else null
        }

    suspend fun createScript(
        title: String,
        content: String,
    ): Script =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val script =
                Script(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle(title),
                    content = content,
                    createdAt = now,
                    updatedAt = now,
                )
            writeScript(script)
        }

    suspend fun saveScript(script: Script): Script =
        withContext(Dispatchers.IO) {
            val updated =
                script.copy(
                    title = cleanTitle(script.title),
                    updatedAt = System.currentTimeMillis(),
                    words = wordCount(script.content),
                    characters = script.content.length,
                )
            writeScript(updated)
        }

    suspend fun updateScript(
        id: String,
        title: String,
        content: String,
    ): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            val updated =
                existing.copy(
                    title = cleanTitle(title),
                    content = content,
                    updatedAt = System.currentTimeMillis(),
                    words = wordCount(content),
                    characters = content.length,
                )
            writeScript(updated)
        }

    suspend fun setFavorite(
        id: String,
        favorite: Boolean,
    ): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            val updated = existing.copy(favorite = favorite, updatedAt = System.currentTimeMillis())
            writeScript(updated)
        }

    /** Moves a script to a folder; a blank/null folder clears the assignment. */
    suspend fun setFolder(
        id: String,
        folder: String?,
    ): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            val clean = sanitizeFolder(folder)
            if (existing.folder == clean) {
                return@withContext existing
            }
            val updated = existing.copy(folder = clean, updatedAt = System.currentTimeMillis())
            writeScript(updated)
        }

    suspend fun addTag(
        id: String,
        tag: String,
    ): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            val clean = sanitizeTag(tag) ?: return@withContext existing
            if (existing.tags.any { it.equals(clean, ignoreCase = true) }) {
                return@withContext existing
            }
            val updated =
                existing.copy(
                    tags = sanitizeTags(existing.tags + clean),
                    updatedAt = System.currentTimeMillis(),
                )
            writeScript(updated)
        }

    suspend fun removeTag(
        id: String,
        tag: String,
    ): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            val clean = sanitizeTag(tag) ?: return@withContext existing
            val kept = existing.tags.filterNot { it.equals(clean, ignoreCase = true) }
            if (kept.size == existing.tags.size) {
                return@withContext existing
            }
            val updated = existing.copy(tags = kept, updatedAt = System.currentTimeMillis())
            writeScript(updated)
        }

    /** Adds a named jump point at a character offset; the write stays atomic. */
    suspend fun addBookmark(
        id: String,
        label: String,
        offset: Int,
    ): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            if (existing.bookmarks.size >= MAX_BOOKMARKS_PER_SCRIPT) {
                return@withContext existing
            }
            val cleanOffset = offset.coerceIn(0, existing.content.length)
            val bookmark =
                Bookmark(
                    id = UUID.randomUUID().toString(),
                    label = sanitizeBookmarkLabel(label),
                    offset = cleanOffset,
                    progress = bookmarkProgress(cleanOffset, existing.content.length),
                    anchor = bookmarkAnchor(existing.content, cleanOffset),
                    anchorEndOffset = bookmarkAnchorEndOffset(existing.content, cleanOffset),
                )
            val updated =
                existing.copy(
                    bookmarks = existing.bookmarks + bookmark,
                    updatedAt = System.currentTimeMillis(),
                )
            writeScript(updated)
        }

    suspend fun removeBookmark(
        id: String,
        bookmarkId: String,
    ): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            val kept = existing.bookmarks.filterNot { it.id == bookmarkId }
            if (kept.size == existing.bookmarks.size) {
                return@withContext existing
            }
            val updated = existing.copy(bookmarks = kept, updatedAt = System.currentTimeMillis())
            writeScript(updated)
        }

    suspend fun updateBookmarkLabel(
        id: String,
        bookmarkId: String,
        label: String,
    ): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            val clean = sanitizeBookmarkLabel(label)
            if (existing.bookmarks.firstOrNull { it.id == bookmarkId }?.label == clean) {
                return@withContext existing
            }
            val updated =
                existing.copy(
                    bookmarks =
                        existing.bookmarks.map { bookmark ->
                            if (bookmark.id == bookmarkId) bookmark.copy(label = clean) else bookmark
                        },
                    updatedAt = System.currentTimeMillis(),
                )
            writeScript(updated)
        }

    suspend fun listFolders(): List<String> =
        withContext(Dispatchers.IO) {
            foldersIn(listScriptsOnIo())
        }

    suspend fun listTags(): List<String> =
        withContext(Dispatchers.IO) {
            tagsIn(listScriptsOnIo())
        }

    /** Filtering is shared with the UI so folder/tag, search, favorites and sort compose. */
    suspend fun queryScripts(
        query: String = "",
        favoritesOnly: Boolean = false,
        folder: String? = null,
        tag: String? = null,
        sort: LibrarySort = LibrarySort.UPDATED,
    ): List<Script> =
        withContext(Dispatchers.IO) {
            filterScripts(listScriptsOnIo(), query, favoritesOnly, folder, tag, sort)
        }

    suspend fun markOpened(id: String): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            val updated = existing.copy(lastOpenedAt = System.currentTimeMillis())
            writeScript(updated)
        }

    suspend fun saveProgress(
        id: String,
        progress: Float,
    ) {
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext
            val clamped = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
            val updated =
                existing.copy(
                    lastPosition = clamped,
                    lastOpenedAt = System.currentTimeMillis(),
                )
            writeScript(updated)
        }
    }

    suspend fun updateStageSettings(
        id: String,
        stage: StageSettings,
    ): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            val sanitized = stage.sanitized()
            if (existing.stage == sanitized) {
                return@withContext existing
            }
            val updated = existing.copy(stage = sanitized)
            writeScript(updated)
        }

    suspend fun duplicateScript(id: String): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            val now = System.currentTimeMillis()
            val copy =
                existing.copy(
                    id = UUID.randomUUID().toString(),
                    title = "${existing.title} copy",
                    createdAt = now,
                    updatedAt = now,
                    favorite = false,
                    lastPosition = 0f,
                    lastOpenedAt = 0L,
                    // Folders, tags and bookmarks travel with the copy.
                    folder = existing.folder,
                    tags = existing.tags,
                    bookmarks = existing.bookmarks,
                )
            writeScript(copy)
        }

    suspend fun deleteScript(id: String): Script? =
        withContext(Dispatchers.IO) {
            val existing = getScriptOnIo(id) ?: return@withContext null
            val file = scriptFile(id)
            val target = File(trashDir, file.name)
            if (file.isFile) {
                Files.move(
                    file.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            _scripts.value = listScriptsOnIo()
            _loading.value = false
            existing
        }

    suspend fun restoreScript(id: String): Script? =
        withContext(Dispatchers.IO) {
            val trashed = File(trashDir, "$id.$SCRIPT_EXTENSION")
            if (!trashed.isFile) return@withContext null
            val restored = runCatching { readScript(trashed) }.getOrNull() ?: return@withContext null
            val target = scriptFile(id)
            Files.move(
                trashed.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
            writeScript(restored.copy(updatedAt = System.currentTimeMillis()))
        }

    suspend fun seedDemoOnce(
        title: String,
        content: String,
    ) {
        withContext(Dispatchers.IO) {
            val marker = File(appContext.filesDir, SEED_MARKER)
            if (marker.exists()) {
                return@withContext
            }
            if (listScripts().isEmpty()) {
                createScript(title, content)
            }
            runCatching { marker.createNewFile() }
        }
    }

    suspend fun writeBackup(uri: Uri): Int =
        withContext(Dispatchers.IO) {
            val scripts = listScripts()
            contentResolver.openOutputStream(uri)?.use { stream ->
                writeBackup(stream, scripts)
            } ?: error("Could not open the selected backup file for writing.")
            scripts.size
        }

    suspend fun restoreBackup(uri: Uri): Int =
        withContext(Dispatchers.IO) {
            val stream =
                contentResolver.openInputStream(uri)
                    ?: error("Could not open the selected backup file.")
            stream.use { readBackup(it) }
        }

    private fun writeBackup(
        output: OutputStream,
        scripts: List<Script>,
    ) {
        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            scripts.forEach { script ->
                val entry = ZipEntry("scripts/${script.id}.$SCRIPT_EXTENSION")
                zip.putNextEntry(entry)
                zip.write(scriptToJson(script).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }

    private fun readBackup(input: InputStream): Int {
        var restored = 0
        var uncompressed = 0L
        val existing = listScriptsOnIo().toMutableList()
        val usedTitles = existing.mapTo(mutableSetOf()) { it.title }
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            var entry = zip.nextEntry
            var entries = 0
            while (entry != null) {
                entries += 1
                if (entries > MAX_BACKUP_ENTRIES) {
                    error("Backup contains too many entries.")
                }
                if (!entry.isDirectory && entry.name.endsWith(".$SCRIPT_EXTENSION")) {
                    val bytes = zip.readLimited(MAX_SCRIPT_BYTES)
                    uncompressed += bytes.size
                    if (uncompressed > MAX_BACKUP_BYTES) {
                        error("Backup is too large.")
                    }
                    val script =
                        runCatching {
                            scriptFromJson(bytes.toString(Charsets.UTF_8))
                        }.getOrNull()
                    if (script != null) {
                        val existingById = existing.firstOrNull { it.id == script.id }
                        // Only skip entries identical to the one we already have on disk —
                        // legitimately identical drafts from the backup keep distinct ids.
                        val exactCopy = existingById != null && existingById.content == script.content
                        if (!exactCopy) {
                            val targetId = if (existingById != null) UUID.randomUUID().toString() else script.id
                            val targetTitle =
                                if (existingById != null) {
                                    restoredTitle(script.title, usedTitles)
                                } else {
                                    script.title
                                }
                            val restoredScript =
                                script.copy(
                                    id = targetId,
                                    title = targetTitle,
                                    updatedAt = System.currentTimeMillis(),
                                )
                            val written = runCatching { writeScript(restoredScript); true }.getOrDefault(false)
                            if (written) {
                                existing += restoredScript
                                usedTitles += restoredScript.title
                                restored += 1
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return restored
    }

    /**
     * Single write funnel: every save/update reconciles bookmarks against the
     * exact content being persisted, so a deleted anchor drops its bookmark and
     * text inserted above a bookmark shifts its offset. Returns the script that
     * was actually written (with reconciled bookmarks) for callers to hand back.
     */
    private fun writeScript(script: Script): Script {
        val written = script.copy(bookmarks = reconcileBookmarks(script.content, script.bookmarks))
        scriptsDir.mkdirs()
        val target = scriptFile(script.id)
        val temp = File(scriptsDir, "${script.id}.${UUID.randomUUID()}.tmp")
        FileOutputStream(temp).use { stream ->
            stream.write(scriptToJson(written).toByteArray(Charsets.UTF_8))
            stream.fd.sync()
        }
        runCatching {
            Files.move(
                temp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        }.onFailure {
            Files.move(
                temp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
        _scripts.update { base ->
            (base.filterNot { it.id == written.id } + written)
                .sortedByDescending { it.updatedAt }
        }
        _loading.value = false
        return written
    }

    private fun getScriptOnIo(id: String): Script? {
        val file = scriptFile(id)
        return if (file.isFile) runCatching { readScript(file) }.getOrNull() else null
    }

    private fun listScriptsOnIo(): List<Script> =
        scriptsDir
            .listFiles { file -> file.isFile && file.extension == SCRIPT_EXTENSION }
            .orEmpty()
            .mapNotNull { file -> runCatching { readScript(file) }.getOrNull() }
            .sortedByDescending { script -> script.updatedAt }

    private fun readScript(file: File): Script = scriptFromJson(file.readText(Charsets.UTF_8))

    private fun scriptFile(id: String): File {
        // Never trust an id verbatim for a filesystem path (backup ids are attacker-controlled).
        val safe = if (ID_PATTERN.matches(id)) id else sha256(id)
        return File(scriptsDir, "$safe.$SCRIPT_EXTENSION")
    }

    private fun sha256(input: String): String =
        java.security.MessageDigest
            .getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }

    private fun cleanTitle(title: String): String = title.trim().take(MAX_TITLE_LENGTH).ifBlank { "Untitled script" }

    private fun restoredTitle(
        baseTitle: String,
        usedTitles: Set<String>,
    ): String {
        val base =
            cleanTitle(baseTitle)
                .take(MAX_TITLE_LENGTH - " (restored 100)".length)
                .trim()
                .ifBlank { "Untitled script" }
        val single = "$base (restored)"
        if (single !in usedTitles) {
            return single
        }
        var index = 2
        while (true) {
            val candidate = "$base (restored $index)"
            if (candidate !in usedTitles) {
                return candidate
            }
            index += 1
        }
    }

    private fun ZipInputStream.readLimited(limit: Int): ByteArray {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        val output = java.io.ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read < 0) {
                break
            }
            total += read
            if (total > limit) {
                error("Backup entry is too large.")
            }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    companion object {
        private const val SCRIPT_EXTENSION = "tpscript"
        private const val SEED_MARKER = ".teleprompter-seeded"
        private const val MAX_TITLE_LENGTH = 120
        private const val MAX_SCRIPT_BYTES = 5 * 1024 * 1024
        private const val MAX_BACKUP_BYTES = 50L * 1024 * 1024
        private const val MAX_BACKUP_ENTRIES = 2_000
        private const val MAX_BOOKMARKS_PER_SCRIPT = 200

        /** Safe script ids: uuid-like or simple dotted names; never path separators or "..". */
        private val ID_PATTERN = Regex("^[A-Za-z0-9._-]{1,64}$")
    }
}
