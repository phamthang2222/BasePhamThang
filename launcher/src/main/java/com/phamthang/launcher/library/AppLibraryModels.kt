package com.phamthang.launcher.library

import com.phamthang.launcher.model.LibraryCategory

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

/** Pure JVM state transitions for [AppLibraryConfig]. */
object AppLibraryReducer {

    fun createFolder(
        config: AppLibraryConfig,
        id: String,
        name: String,
        reservedNames: Set<String> = emptySet(),
    ): Result<Pair<AppLibraryConfig, CustomLibraryFolder>> {
        if (id.isBlank()) {
            return Result.failure(IllegalArgumentException("Folder id cannot be blank"))
        }
        val validName = FolderNameValidation.validate(
            rawName = name,
            existingFolders = config.customFolders,
            reservedNames = reservedNames,
        ).getOrElse { return Result.failure(it) }
        val folder = CustomLibraryFolder(id = id, name = validName)
        return Result.success(config.copy(customFolders = config.customFolders + folder) to folder)
    }

    fun renameFolder(
        config: AppLibraryConfig,
        folderId: String,
        newName: String,
        reservedNames: Set<String> = emptySet(),
    ): Result<AppLibraryConfig> {
        val exists = config.customFolders.any { it.id == folderId }
        if (!exists) {
            return Result.failure(NoSuchElementException("Folder not found: $folderId"))
        }
        val validName = FolderNameValidation.validate(
            rawName = newName,
            existingFolders = config.customFolders,
            reservedNames = reservedNames,
            excludingFolderId = folderId,
        ).getOrElse { return Result.failure(it) }
        val updatedFolders = config.customFolders.map { folder ->
            if (folder.id == folderId) folder.copy(name = validName) else folder
        }
        return Result.success(config.copy(customFolders = updatedFolders))
    }

    fun deleteFolder(config: AppLibraryConfig, folderId: String): AppLibraryConfig {
        val ref = customFolderRef(folderId)
        val remainingFolders = config.customFolders.filterNot { it.id == folderId }
        val remainingOverrides = config.appFolderOverrides.filterValues { it != ref }
        return config.copy(
            customFolders = remainingFolders,
            appFolderOverrides = remainingOverrides,
        )
    }

    fun setAppFolder(
        config: AppLibraryConfig,
        appKey: String,
        folderRef: String?,
    ): Result<AppLibraryConfig> {
        if (folderRef == null) {
            if (appKey !in config.appFolderOverrides) return Result.success(config)
            return Result.success(config.copy(appFolderOverrides = config.appFolderOverrides - appKey))
        }
        if (!FolderNameValidation.isValidFolderRef(folderRef, config.customFolders)) {
            return Result.failure(IllegalArgumentException("Invalid folder reference: $folderRef"))
        }
        if (config.appFolderOverrides[appKey] == folderRef) return Result.success(config)
        val nextOverrides = config.appFolderOverrides.toMutableMap()
        nextOverrides[appKey] = folderRef
        return Result.success(config.copy(appFolderOverrides = nextOverrides.toMap()))
    }

    fun setFolderApps(
        config: AppLibraryConfig,
        folderRef: String,
        appKeys: Set<String>,
        allAppKeys: Set<String>,
    ): Result<AppLibraryConfig> {
        if (!FolderNameValidation.isValidFolderRef(folderRef, config.customFolders)) {
            return Result.failure(IllegalArgumentException("Invalid folder reference: $folderRef"))
        }
        val nextOverrides = config.appFolderOverrides.toMutableMap()
        appKeys.forEach { key -> nextOverrides[key] = folderRef }
        (allAppKeys - appKeys).forEach { key ->
            if (nextOverrides[key] == folderRef) {
                nextOverrides.remove(key)
            }
        }
        val immutable = nextOverrides.toMap()
        return if (immutable == config.appFolderOverrides) {
            Result.success(config)
        } else {
            Result.success(config.copy(appFolderOverrides = immutable))
        }
    }
}
