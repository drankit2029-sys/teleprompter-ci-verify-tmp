package com.accessoryTools.teleprompter.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ScriptFilterTest {
    private fun script(
        id: String,
        title: String,
        folder: String? = null,
        tags: List<String> = emptyList(),
        favorite: Boolean = false,
        updatedAt: Long = 0L,
        createdAt: Long = 0L,
        lastOpenedAt: Long = 0L,
        content: String = "body",
    ) = Script(
        id = id,
        title = title,
        content = content,
        createdAt = createdAt,
        updatedAt = updatedAt,
        lastOpenedAt = lastOpenedAt,
        favorite = favorite,
        folder = folder,
        tags = tags,
    )

    private val scripts =
        listOf(
            script(
                "a",
                "Alpha",
                folder = "Work",
                tags = listOf("draft", "interview"),
                favorite = true,
                updatedAt = 30L,
                createdAt = 10L,
            ),
            script("b", "Beta", folder = "Work", tags = listOf("final"), updatedAt = 20L, createdAt = 5L),
            script(
                "c",
                "Gamma",
                folder = "Home",
                tags = listOf("draft"),
                favorite = true,
                updatedAt = 10L,
                createdAt = 30L,
            ),
            script("d", "Delta", updatedAt = 5L, createdAt = 20L),
        )

    @Test
    fun folderAndTagFiltersAreCaseInsensitiveAndCombine() {
        assertEquals(listOf("a"), filterScripts(scripts, folder = "work", tag = "DRAFT").map { it.id })
        assertEquals(
            listOf("a"),
            filterScripts(
                scripts,
                query = "alpha",
                favoritesOnly = true,
                folder = "Work",
                tag = "draft",
                sort = LibrarySort.TITLE,
            ).map { it.id },
        )
    }

    @Test
    fun filtersComposeWithFavoritesSearchAndSort() {
        assertEquals(listOf("a", "c"), filterScripts(scripts, tag = "draft").map { it.id })
        assertEquals(listOf("a", "b"), filterScripts(scripts, folder = "Work", sort = LibrarySort.TITLE).map { it.id })
        assertEquals(listOf("a", "c"), filterScripts(scripts, favoritesOnly = true).map { it.id })
        assertEquals(listOf("b", "d"), filterScripts(scripts, query = "e", sort = LibrarySort.TITLE).map { it.id })
        assertEquals(
            listOf("c", "d", "a", "b"),
            filterScripts(scripts, sort = LibrarySort.CREATED).map { it.id },
        )
    }

    @Test
    fun recentViewKeepsOnlyOpenedScriptsAndSortsByLastOpened() {
        val withHistory =
            listOf(
                script("a", "Alpha", updatedAt = 30L, lastOpenedAt = 100L),
                script("b", "Beta", updatedAt = 20L, lastOpenedAt = 300L),
                script("c", "Gamma", updatedAt = 10L, lastOpenedAt = 0L),
                script("d", "Delta", updatedAt = 5L, lastOpenedAt = 200L),
            )
        assertEquals(
            listOf("b", "d", "a"),
            filterScripts(withHistory, sort = LibrarySort.RECENT, recentOnly = true).map { it.id },
        )
        assertEquals(
            listOf("b", "d", "a", "c"),
            filterScripts(withHistory, sort = LibrarySort.RECENT).map { it.id },
        )
    }

    @Test
    fun recentViewComposesWithOtherFilters() {
        val withHistory =
            listOf(
                script("a", "Alpha", folder = "Work", favorite = true, lastOpenedAt = 100L),
                script("b", "Beta", folder = "Work", lastOpenedAt = 300L),
                script("c", "Gamma", folder = "Home", favorite = true, lastOpenedAt = 0L),
            )
        assertEquals(
            listOf("b", "a"),
            filterScripts(withHistory, recentOnly = true, folder = "work", sort = LibrarySort.RECENT).map { it.id },
        )
        assertEquals(
            listOf("a"),
            filterScripts(withHistory, recentOnly = true, favoritesOnly = true, sort = LibrarySort.RECENT).map { it.id },
        )
        assertTrue(filterScripts(withHistory, recentOnly = true, query = "missing").isEmpty())
    }

    @Test
    fun noMatchesProducesEmptyListAndBadFiltersAreIgnored() {
        assertTrue(filterScripts(scripts, folder = "Missing").isEmpty())
        assertTrue(filterScripts(scripts, tag = "missing").isEmpty())
        assertEquals(scripts.map { it.id }, filterScripts(scripts, folder = "  ", tag = "").map { it.id })
    }

    @Test
    fun foldersAndTagsAreDistinctSortedAndSanitized() {
        val extra =
            scripts +
                script("e", "Epsilon", folder = "work", tags = listOf("Draft", "  ")) +
                script("f", "Zeta", folder = "  ", tags = emptyList())
        assertEquals(listOf("Home", "Work"), foldersIn(extra))
        assertEquals(listOf("draft", "final", "interview"), tagsIn(extra))
    }

    private fun assertTrue(value: Boolean) {
        org.junit.Assert.assertTrue(value)
    }
}
