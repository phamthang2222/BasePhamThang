package com.phamthang.launcher

import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.logic.AppLibraryReducer
import com.phamthang.launcher.domain.model.library.BUILT_IN_FOLDER_CATEGORIES
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.library.FolderNameValidation
import com.phamthang.launcher.domain.model.library.MAX_FOLDER_NAME_LENGTH
import com.phamthang.launcher.domain.model.library.customFolderRef
import com.phamthang.launcher.domain.model.library.isCustomFolderRef
import com.phamthang.launcher.domain.model.library.parseCustomFolderId
import com.phamthang.launcher.domain.model.library.LibraryCategory
import com.phamthang.launcher.domain.logic.LibraryGrouper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLibraryTest {

    private data class FakeApp(val key: String, val category: Int, val installTime: Long = 0L)

    @Test
    fun constantsAndRefHelpers_workAsExpected() {
        assertEquals(24, MAX_FOLDER_NAME_LENGTH)
        assertEquals("custom:abc", customFolderRef("abc"))
        assertTrue(isCustomFolderRef("custom:abc"))
        assertFalse(isCustomFolderRef("custom:"))
        assertFalse(isCustomFolderRef("GAMES"))
        assertEquals("abc", parseCustomFolderId("custom:abc"))
        assertNull(parseCustomFolderId("custom:"))
        assertNull(parseCustomFolderId("custom:   "))
        assertNull(parseCustomFolderId("SOCIAL"))
    }

    @Test
    fun builtInFolderCategories_excludesSuggestionsAndRecent() {
        assertFalse(LibraryCategory.SUGGESTIONS in BUILT_IN_FOLDER_CATEGORIES)
        assertFalse(LibraryCategory.RECENT in BUILT_IN_FOLDER_CATEGORIES)
        assertEquals(
            listOf(
                LibraryCategory.SOCIAL,
                LibraryCategory.PRODUCTIVITY,
                LibraryCategory.IMAGE,
                LibraryCategory.VIDEO,
                LibraryCategory.AUDIO,
                LibraryCategory.GAMES,
                LibraryCategory.NEWS,
                LibraryCategory.MAPS,
                LibraryCategory.ACCESSIBILITY,
                LibraryCategory.OTHER,
            ),
            BUILT_IN_FOLDER_CATEGORIES,
        )
    }

    @Test
    fun folderNameValidation_checksBlankLengthAndDuplicates() {
        val existing = listOf(CustomLibraryFolder(id = "f1", name = "Work"))
        val reserved = setOf("Games", "Social")

        assertTrue(FolderNameValidation.validate("   ", existing, reserved).isFailure)
        assertTrue(FolderNameValidation.validate("A".repeat(MAX_FOLDER_NAME_LENGTH + 1), existing, reserved).isFailure)
        assertEquals(
            "A".repeat(MAX_FOLDER_NAME_LENGTH),
            FolderNameValidation.validate("A".repeat(MAX_FOLDER_NAME_LENGTH), existing, reserved).getOrThrow(),
        )
        assertEquals(
            "Finance",
            FolderNameValidation.validate("  Finance  ", existing, reserved).getOrThrow(),
        )
        assertTrue(FolderNameValidation.validate("work", existing, reserved).isFailure)
        assertTrue(FolderNameValidation.validate("GAMES", existing, reserved).isFailure)
        assertEquals(
            "WORK",
            FolderNameValidation.validate("WORK", existing, reserved, excludingFolderId = "f1").getOrThrow(),
        )
    }

    @Test
    fun createAndRenameFolder_enforcesValidationAndUpdatesHasChanges() {
        val empty = AppLibraryConfig()
        assertFalse(empty.hasChanges)

        val (afterCreate, folder) = AppLibraryReducer.createFolder(
            config = empty,
            id = "id1",
            name = "  Travel  ",
            reservedNames = setOf("Social"),
        ).getOrThrow()
        assertTrue(afterCreate.hasChanges)
        assertEquals(CustomLibraryFolder(id = "id1", name = "Travel"), folder)

        assertTrue(AppLibraryReducer.createFolder(afterCreate, "id2", "travel").isFailure)
        assertTrue(AppLibraryReducer.createFolder(afterCreate, "id2", "social", setOf("Social")).isFailure)

        val afterCaseRename = AppLibraryReducer.renameFolder(afterCreate, "id1", "TRAVEL").getOrThrow()
        assertEquals("TRAVEL", afterCaseRename.customFolders.single().name)

        val (withTwo, _) = AppLibraryReducer.createFolder(afterCaseRename, "id2", "Tools").getOrThrow()
        assertTrue(AppLibraryReducer.renameFolder(withTwo, "id2", "travel").isFailure)
        assertTrue(AppLibraryReducer.renameFolder(withTwo, "missing", "New").isFailure)
    }

    @Test
    fun deleteFolder_removesFolderAndClearsOnlyItsOverrides() {
        val config = AppLibraryConfig(
            customFolders = listOf(
                CustomLibraryFolder("f1", "Work"),
                CustomLibraryFolder("f2", "Play"),
            ),
            appFolderOverrides = mapOf(
                "app1" to customFolderRef("f1"),
                "app2" to customFolderRef("f1"),
                "app3" to customFolderRef("f2"),
                "app4" to LibraryCategory.GAMES.name,
            ),
        )

        val afterDelete = AppLibraryReducer.deleteFolder(config, "f1")
        assertEquals(listOf(CustomLibraryFolder("f2", "Play")), afterDelete.customFolders)
        assertEquals(
            mapOf(
                "app3" to customFolderRef("f2"),
                "app4" to LibraryCategory.GAMES.name,
            ),
            afterDelete.appFolderOverrides,
        )
    }

    @Test
    fun setAppFolder_assignsClearsAndRejectsInvalidRefs() {
        val config = AppLibraryConfig(customFolders = listOf(CustomLibraryFolder("f1", "Work")))

        val withCustom = AppLibraryReducer.setAppFolder(config, "a", customFolderRef("f1")).getOrThrow()
        assertEquals(customFolderRef("f1"), withCustom.appFolderOverrides["a"])

        val withBuiltIn = AppLibraryReducer.setAppFolder(withCustom, "b", LibraryCategory.GAMES.name).getOrThrow()
        assertEquals(LibraryCategory.GAMES.name, withBuiltIn.appFolderOverrides["b"])

        val cleared = AppLibraryReducer.setAppFolder(withBuiltIn, "a", null).getOrThrow()
        assertNull(cleared.appFolderOverrides["a"])
        assertEquals(LibraryCategory.GAMES.name, cleared.appFolderOverrides["b"])

        assertTrue(AppLibraryReducer.setAppFolder(config, "a", customFolderRef("missing")).isFailure)
        assertTrue(AppLibraryReducer.setAppFolder(config, "a", LibraryCategory.SUGGESTIONS.name).isFailure)
        assertTrue(AppLibraryReducer.setAppFolder(config, "a", LibraryCategory.RECENT.name).isFailure)
    }

    @Test
    fun setFolderApps_updatesTargetMembershipWithoutDisturbingOtherFolders() {
        val config = AppLibraryConfig(
            customFolders = listOf(
                CustomLibraryFolder("f1", "Work"),
                CustomLibraryFolder("f2", "Travel"),
            ),
            appFolderOverrides = mapOf(
                "keep" to customFolderRef("f1"),
                "remove" to customFolderRef("f1"),
                "other" to customFolderRef("f2"),
            ),
        )

        val updated = AppLibraryReducer.setFolderApps(
            config = config,
            folderRef = customFolderRef("f1"),
            appKeys = setOf("keep", "added"),
            allAppKeys = setOf("keep", "remove", "added", "other"),
        ).getOrThrow()

        assertEquals(
            mapOf(
                "keep" to customFolderRef("f1"),
                "added" to customFolderRef("f1"),
                "other" to customFolderRef("f2"),
            ),
            updated.appFolderOverrides,
        )
    }

    @Test
    fun libraryGrouper_placesCustomFoldersAfterRecent_andHandlesOverrides() {
        val apps = listOf(
            FakeApp("socialApp", category = 4, installTime = 10L),
            FakeApp("gameApp", category = 0, installTime = 20L),
            FakeApp("otherApp", category = -1, installTime = 0L),
            FakeApp("movedToGames", category = 4, installTime = 0L),
        )
        val folders = listOf(
            CustomLibraryFolder("empty", "Empty"),
            CustomLibraryFolder("work", "Work"),
        )
        val overrides = mapOf(
            "socialApp" to customFolderRef("work"),
            "movedToGames" to LibraryCategory.GAMES.name,
            "otherApp" to customFolderRef("deleted"),
        )

        val groups = LibraryGrouper.group(
            apps = apps,
            keyOf = { it.key },
            categoryOf = { it.category },
            installTimeOf = { it.installTime },
            launchCounts = mapOf("socialApp" to 5),
            customFolders = folders,
            appFolderOverrides = overrides,
        )

        assertEquals(
            listOf(
                LibraryCategory.SUGGESTIONS.name,
                LibraryCategory.RECENT.name,
                "custom:work",
                LibraryCategory.GAMES.name,
                LibraryCategory.OTHER.name,
            ),
            groups.map { it.customFolderId?.let(::customFolderRef) ?: it.category.name },
        )

        val workGroup = groups.first { it.customFolderId == "work" }
        assertEquals(LibraryCategory.OTHER, workGroup.category)
        assertEquals("Work", workGroup.customTitle)
        assertEquals(listOf("socialApp"), workGroup.apps.map { it.key })

        assertEquals(listOf("socialApp"), groups.first { it.category == LibraryCategory.SUGGESTIONS }.apps.map { it.key })
        assertEquals(listOf("gameApp", "socialApp"), groups.first { it.category == LibraryCategory.RECENT }.apps.map { it.key })
        assertEquals(listOf("gameApp", "movedToGames"), groups.first { it.category == LibraryCategory.GAMES }.apps.map { it.key })
        assertEquals(listOf("otherApp"), groups.first { it.category == LibraryCategory.OTHER && it.customFolderId == null }.apps.map { it.key })
    }

    @Test
    fun libraryGrouper_ignoresVirtualCategoryOverrides() {
        val apps = listOf(FakeApp("chat", category = 4))
        val groups = LibraryGrouper.group(
            apps = apps,
            keyOf = { it.key },
            categoryOf = { it.category },
            installTimeOf = { it.installTime },
            launchCounts = emptyMap(),
            appFolderOverrides = mapOf("chat" to LibraryCategory.SUGGESTIONS.name),
        )
        assertEquals(listOf(LibraryCategory.SOCIAL), groups.map { it.category })
    }
}
