package com.phamthang.launcher.domain.logic

import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.library.FolderNameValidation
import com.phamthang.launcher.domain.model.library.customFolderRef

/** Pure JVM state transitions for [AppLibraryConfig]. */
internal object AppLibraryReducer {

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
