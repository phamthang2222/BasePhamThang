package com.phamthang.launcher.domain.repository

import kotlinx.coroutines.flow.StateFlow
import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder

interface AppLibraryRepository {

    val config: StateFlow<AppLibraryConfig>

    suspend fun createFolder(
        name: String,
        reservedNames: Set<String> = emptySet(),
    ): Result<CustomLibraryFolder>

    suspend fun renameFolder(
        folderId: String,
        newName: String,
        reservedNames: Set<String> = emptySet(),
    ): Result<Unit>

    suspend fun deleteFolder(folderId: String): Result<Unit>

    suspend fun setAppFolder(appKey: String, folderRef: String?): Result<Unit>

    suspend fun setFolderApps(
        folderRef: String,
        appKeys: Set<String>,
        allAppKeys: Set<String>,
    ): Result<Unit>

    suspend fun resetAll(): Result<Unit>

    fun hasChanges(): Boolean
}
