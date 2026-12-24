package com.phamthang.launcher

import com.phamthang.launcher.domain.model.library.LibraryCategory
import com.phamthang.launcher.domain.model.library.LibraryGroup
import com.phamthang.launcher.domain.logic.LibraryGrouper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryGrouperTest {

    private data class FakeApp(val key: String, val category: Int, val installTime: Long = 0L)

    private fun group(
        apps: List<FakeApp>,
        counts: Map<String, Int> = emptyMap(),
        fallback: List<String> = emptyList(),
    ): List<LibraryGroup<FakeApp>> = LibraryGrouper.group(
        apps = apps,
        keyOf = { it.key },
        categoryOf = { it.category },
        installTimeOf = { it.installTime },
        launchCounts = counts,
        fallbackSuggestionKeys = fallback,
    )

    private fun List<LibraryGroup<FakeApp>>.keysOf(category: LibraryCategory): List<String>? =
        firstOrNull { it.category == category }?.apps?.map { it.key }

    @Test
    fun emptyApps_noGroups() {
        assertTrue(group(emptyList()).isEmpty())
    }

    @Test
    fun categories_followFixedOrder_andOtherIsLast() {
        val apps = listOf(
            FakeApp("unknown", category = -1),
            FakeApp("game", category = 0),
            FakeApp("social", category = 4),
            FakeApp("work", category = 7),
        )
        val categories = group(apps).map { it.category }
        assertEquals(
            listOf(LibraryCategory.SOCIAL, LibraryCategory.PRODUCTIVITY, LibraryCategory.GAMES, LibraryCategory.OTHER),
            categories,
        )
    }

    @Test
    fun appsInCategory_keepInputOrder() {
        val apps = listOf(FakeApp("b", 4), FakeApp("a", 4), FakeApp("c", 4))
        assertEquals(listOf("b", "a", "c"), group(apps).keysOf(LibraryCategory.SOCIAL))
    }

    @Test
    fun suggestions_sortedByLaunchCount_thenFallback_withoutDuplicates() {
        val apps = listOf(FakeApp("a", 4), FakeApp("b", 4), FakeApp("c", 4), FakeApp("d", 4))
        val result = group(apps, counts = mapOf("a" to 1, "c" to 5, "zz" to 9), fallback = listOf("c", "d", "missing"))
        assertEquals(listOf("c", "a", "d"), result.keysOf(LibraryCategory.SUGGESTIONS))
        assertEquals(LibraryCategory.SUGGESTIONS, result.first().category)
    }

    @Test
    fun suggestions_areLimited() {
        val apps = (1..20).map { FakeApp("app$it", 4) }
        val counts = apps.associate { it.key to 1 }
        assertEquals(LibraryGrouper.SPECIAL_GROUP_LIMIT, group(apps, counts).keysOf(LibraryCategory.SUGGESTIONS)?.size)
    }

    @Test
    fun noUsageAndNoFallback_noSuggestionBox() {
        val result = group(listOf(FakeApp("a", 4)))
        assertEquals(null, result.keysOf(LibraryCategory.SUGGESTIONS))
    }

    @Test
    fun recent_newestFirst_skipsUnknownInstallTime() {
        val apps = listOf(
            FakeApp("old", 4, installTime = 100L),
            FakeApp("unknown", 4, installTime = 0L),
            FakeApp("newest", 4, installTime = 300L),
            FakeApp("mid", 4, installTime = 200L),
        )
        assertEquals(listOf("newest", "mid", "old"), group(apps).keysOf(LibraryCategory.RECENT))
    }

    @Test
    fun appStaysInItsCategory_evenWhenSuggested() {
        val apps = listOf(FakeApp("a", 4, installTime = 1L))
        val result = group(apps, counts = mapOf("a" to 3))
        assertEquals(listOf("a"), result.keysOf(LibraryCategory.SUGGESTIONS))
        assertEquals(listOf("a"), result.keysOf(LibraryCategory.RECENT))
        assertEquals(listOf("a"), result.keysOf(LibraryCategory.SOCIAL))
    }
}
