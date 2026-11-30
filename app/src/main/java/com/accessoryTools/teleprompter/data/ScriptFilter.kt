package com.accessoryTools.teleprompter.data

/** Folders currently used by at least one script, sorted by name. */
fun foldersIn(scripts: List<Script>): List<String> =
    scripts
        .mapNotNull { script -> sanitizeFolder(script.folder) }
        .distinctBy { it.lowercase() }
        .sortedWith(String.CASE_INSENSITIVE_ORDER)

/** Tags currently used by at least one script, sorted by name. */
fun tagsIn(scripts: List<Script>): List<String> =
    scripts
        .asSequence()
        .flatMap { it.tags.asSequence() }
        .mapNotNull { tag -> sanitizeTag(tag) }
        .distinctBy { tag -> tag.lowercase() }
        .sortedWith(String.CASE_INSENSITIVE_ORDER)
        .toList()

/**
 * One filtering pipeline for the library. Folder and tag filters combine with
 * favorites, search, the recent-scripts view and the persisted sort order;
 * a null folder/tag means "all".
 */
fun filterScripts(
    scripts: List<Script>,
    query: String = "",
    favoritesOnly: Boolean = false,
    folder: String? = null,
    tag: String? = null,
    sort: LibrarySort = LibrarySort.UPDATED,
    /**
     * "Recent scripts" view: only scripts that have actually been opened or
     * presented (`lastOpenedAt > 0`). Combines with every other filter.
     */
    recentOnly: Boolean = false,
): List<Script> {
    val normalizedQuery = query.trim()
    val normalizedFolder = sanitizeFolder(folder)
    val normalizedTag = sanitizeTag(tag)
    return scripts
        .asSequence()
        .filter { script -> !favoritesOnly || script.favorite }
        .filter { script -> !recentOnly || script.lastOpenedAt > 0L }
        .filter { script ->
            normalizedFolder == null || script.folder?.equals(normalizedFolder, ignoreCase = true) == true
        }
        .filter { script ->
            normalizedTag == null || script.tags.any { it.equals(normalizedTag, ignoreCase = true) }
        }
        .filter { script ->
            normalizedQuery.isEmpty() ||
                script.title.contains(normalizedQuery, ignoreCase = true) ||
                script.content.contains(normalizedQuery, ignoreCase = true)
        }
        .sortedWith(
            when (sort) {
                LibrarySort.UPDATED -> compareByDescending { it.updatedAt }
                LibrarySort.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                LibrarySort.CREATED -> compareByDescending { it.createdAt }
                LibrarySort.RECENT -> compareByDescending { it.lastOpenedAt }
            },
        ).toList()
}
