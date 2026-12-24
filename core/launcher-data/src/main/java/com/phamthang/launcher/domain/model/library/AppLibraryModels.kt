package com.phamthang.launcher.domain.model.library


const val MAX_FOLDER_NAME_LENGTH = 24
const val CUSTOM_FOLDER_PREFIX = "custom:"

/** Built-in App Library categories that users can assign apps to (excludes virtual groups). */
val BUILT_IN_FOLDER_CATEGORIES: List<LibraryCategory> =
    LibraryCategory.entries.filter { it != LibraryCategory.SUGGESTIONS && it != LibraryCategory.RECENT }

private val BUILT_IN_FOLDER_CATEGORY_NAMES: Set<String> =
    BUILT_IN_FOLDER_CATEGORIES.mapTo(mutableSetOf()) { it.name }

fun customFolderRef(folderId: String): String = "$CUSTOM_FOLDER_PREFIX$folderId"

fun isCustomFolderRef(ref: String): Boolean =
    ref.startsWith(CUSTOM_FOLDER_PREFIX) && ref.length > CUSTOM_FOLDER_PREFIX.length

fun parseCustomFolderId(ref: String): String? =
    ref.removePrefix(CUSTOM_FOLDER_PREFIX)
        .takeIf { isCustomFolderRef(ref) && it.isNotBlank() }

data class CustomLibraryFolder(
    val id: String,
    val name: String,
)

data class AppLibraryConfig(
    val customFolders: List<CustomLibraryFolder> = emptyList(),
    val appFolderOverrides: Map<String, String> = emptyMap(),
) {
    val hasChanges: Boolean
        get() = customFolders.isNotEmpty() || appFolderOverrides.isNotEmpty()
}

/** Pure JVM validation helpers for App Library custom folder names and references. */
object FolderNameValidation {

    fun validate(
        rawName: String,
        existingFolders: List<CustomLibraryFolder>,
        reservedNames: Set<String> = emptySet(),
        excludingFolderId: String? = null,
    ): Result<String> {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Folder name cannot be blank"))
        }
        if (trimmed.length > MAX_FOLDER_NAME_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Folder name must be at most $MAX_FOLDER_NAME_LENGTH characters"),
            )
        }
        val duplicateCustom = existingFolders.any { folder ->
            folder.id != excludingFolderId && folder.name.equals(trimmed, ignoreCase = true)
        }
        val duplicateReserved = reservedNames.any { reserved ->
            reserved.trim().equals(trimmed, ignoreCase = true)
        }
        if (duplicateCustom || duplicateReserved) {
            return Result.failure(IllegalArgumentException("Folder name already exists"))
        }
        return Result.success(trimmed)
    }

    fun isValidFolderRef(ref: String, customFolders: List<CustomLibraryFolder>): Boolean {
        val customId = parseCustomFolderId(ref)
        if (customId != null) {
            return customFolders.any { it.id == customId }
        }
        return ref in BUILT_IN_FOLDER_CATEGORY_NAMES
    }

    fun builtInCategoryOf(ref: String): LibraryCategory? =
        if (ref in BUILT_IN_FOLDER_CATEGORY_NAMES) LibraryCategory.valueOf(ref) else null
}
