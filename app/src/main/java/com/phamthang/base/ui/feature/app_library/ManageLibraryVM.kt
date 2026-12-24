package com.phamthang.base.ui.feature.app_library

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.repository.AppLibraryRepository
import com.phamthang.launcher.domain.model.library.BUILT_IN_FOLDER_CATEGORIES
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.library.FolderNameValidation
import com.phamthang.launcher.domain.model.library.customFolderRef
import com.phamthang.launcher.domain.model.library.parseCustomFolderId
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.platform.icon.IconProvider
import com.phamthang.launcher.domain.logic.LibraryGrouper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ManageLibraryUiState {
    data object Loading : ManageLibraryUiState
    data class Ready(
        val folders: List<ManageLibraryFolderRow>,
        val customFolders: List<CustomLibraryFolder>,
        val apps: List<LauncherApp>,
        val config: AppLibraryConfig,
    ) : ManageLibraryUiState
}

@HiltViewModel
class ManageLibraryVM @Inject constructor(
    appRepository: AppRepository,
    private val appLibraryRepository: AppLibraryRepository,
    private val iconProvider: IconProvider,
) : ViewModel() {

    val uiState: StateFlow<ManageLibraryUiState> =
        combine(
            appRepository.observeApps(),
            appLibraryRepository.config,
        ) { apps, config ->
            buildReadyState(apps, config)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ManageLibraryUiState.Loading)

    private val _saveFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val saveFailed: SharedFlow<Unit> = _saveFailed.asSharedFlow()

    fun cachedIcon(app: LauncherApp): Bitmap? = iconProvider.getCached(app.key)

    suspend fun loadIcon(app: LauncherApp): Bitmap = iconProvider.load(app)

    fun appsInFolder(folderRef: String): Set<String> {
        val state = uiState.value as? ManageLibraryUiState.Ready ?: return emptySet()
        return resolveAppKeysByFolder(state.apps, state.config)[folderRef].orEmpty()
    }

    fun targetFor(row: ManageLibraryFolderRow): FolderTarget? {
        val state = uiState.value as? ManageLibraryUiState.Ready ?: return null
        val customFolder = row.customFolderId?.let { id ->
            state.customFolders.firstOrNull { it.id == id }
        }
        val builtInCategory = FolderNameValidation.builtInCategoryOf(row.folderRef)
        return FolderTarget(
            folderRef = row.folderRef,
            customFolder = customFolder,
            builtInCategory = builtInCategory,
            titleRes = builtInCategory?.appTitleRes,
        )
    }

    fun createFolder(name: String, reservedNames: Set<String>) {
        viewModelScope.launch {
            appLibraryRepository.createFolder(name, reservedNames)
                .onFailure { _saveFailed.tryEmit(Unit) }
        }
    }

    fun renameFolder(folderId: String, newName: String, reservedNames: Set<String>) {
        viewModelScope.launch {
            appLibraryRepository.renameFolder(folderId, newName, reservedNames)
                .onFailure { _saveFailed.tryEmit(Unit) }
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            appLibraryRepository.deleteFolder(folderId)
                .onFailure { _saveFailed.tryEmit(Unit) }
        }
    }

    fun setFolderApps(folderRef: String, checkedKeys: Set<String>) {
        val state = uiState.value as? ManageLibraryUiState.Ready ?: return
        val allAppKeys = state.apps.mapTo(mutableSetOf()) { it.key }
        viewModelScope.launch {
            appLibraryRepository.setFolderApps(folderRef, checkedKeys, allAppKeys)
                .onFailure { _saveFailed.tryEmit(Unit) }
        }
    }

    private fun buildReadyState(
        apps: List<LauncherApp>,
        config: AppLibraryConfig,
    ): ManageLibraryUiState.Ready {
        val countsByRef = resolveAppKeysByFolder(apps, config).mapValues { it.value.size }
        val raw = mutableListOf<ManageLibraryFolderRow>()

        config.customFolders.forEach { folder ->
            val ref = customFolderRef(folder.id)
            raw += ManageLibraryFolderRow(
                folderRef = ref,
                customFolderId = folder.id,
                customTitle = folder.name,
                titleRes = null,
                appCount = countsByRef[ref] ?: 0,
                showDivider = true,
            )
        }
        BUILT_IN_FOLDER_CATEGORIES.forEach { category ->
            val ref = category.name
            raw += ManageLibraryFolderRow(
                folderRef = ref,
                customFolderId = null,
                customTitle = null,
                titleRes = category.appTitleRes,
                appCount = countsByRef[ref] ?: 0,
                showDivider = true,
            )
        }
        val lastIndex = raw.lastIndex
        val rows = raw.mapIndexed { index, row ->
            row.copy(showDivider = index < lastIndex)
        }
        return ManageLibraryUiState.Ready(
            folders = rows,
            customFolders = config.customFolders,
            apps = apps,
            config = config,
        )
    }

    private fun resolveAppKeysByFolder(
        apps: List<LauncherApp>,
        config: AppLibraryConfig,
    ): Map<String, Set<String>> {
        val customFoldersById = config.customFolders.associateBy { it.id }
        val result = mutableMapOf<String, MutableSet<String>>()
        apps.forEach { app ->
            val overrideRef = config.appFolderOverrides[app.key]
            val customId = overrideRef?.let(::parseCustomFolderId)
            val resolvedRef = when {
                customId != null && customId in customFoldersById -> customFolderRef(customId)
                overrideRef != null -> {
                    val builtIn = FolderNameValidation.builtInCategoryOf(overrideRef)
                    (builtIn ?: LibraryGrouper.categoryFor(app.category)).name
                }
                else -> LibraryGrouper.categoryFor(app.category).name
            }
            result.getOrPut(resolvedRef) { mutableSetOf() }.add(app.key)
        }
        return result
    }
}
