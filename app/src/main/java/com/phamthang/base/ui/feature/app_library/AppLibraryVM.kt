package com.phamthang.base.ui.feature.app_library

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.repository.AppLibraryRepository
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

sealed interface AppLibraryUiState {
    data object Loading : AppLibraryUiState
    data class Ready(
        val rows: List<AppLibraryAppRow>,
        val customFolders: List<CustomLibraryFolder>,
        val hasChanges: Boolean,
    ) : AppLibraryUiState
}

@HiltViewModel
class AppLibraryVM @Inject constructor(
    appRepository: AppRepository,
    private val appLibraryRepository: AppLibraryRepository,
    private val iconProvider: IconProvider,
) : ViewModel() {

    val uiState: StateFlow<AppLibraryUiState> =
        combine(
            appRepository.observeApps(),
            appLibraryRepository.config,
        ) { apps, config ->
            buildReadyState(apps, config)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, AppLibraryUiState.Loading)

    private val _saveFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val saveFailed: SharedFlow<Unit> = _saveFailed.asSharedFlow()

    fun cachedIcon(app: LauncherApp): Bitmap? = iconProvider.getCached(app.key)

    suspend fun loadIcon(app: LauncherApp): Bitmap = iconProvider.load(app)

    fun setAppFolder(appKey: String, folderRef: String?) {
        viewModelScope.launch {
            appLibraryRepository.setAppFolder(appKey, folderRef)
                .onFailure { _saveFailed.tryEmit(Unit) }
        }
    }

    fun resetAll() {
        viewModelScope.launch {
            appLibraryRepository.resetAll()
                .onFailure { _saveFailed.tryEmit(Unit) }
        }
    }

    private fun buildReadyState(
        apps: List<LauncherApp>,
        config: AppLibraryConfig,
    ): AppLibraryUiState.Ready {
        val customFoldersById = config.customFolders.associateBy { it.id }
        val lastIndex = apps.lastIndex
        val rows = apps.mapIndexed { index, app ->
            val defaultCategory = LibraryGrouper.categoryFor(app.category)
            val overrideRef = config.appFolderOverrides[app.key]
            val customId = overrideRef?.let(::parseCustomFolderId)
            val customFolder = customId?.let { customFoldersById[it] }
            val builtInOverride = overrideRef?.let(FolderNameValidation::builtInCategoryOf)

            val resolvedRef = when {
                customFolder != null -> customFolderRef(customFolder.id)
                builtInOverride != null -> builtInOverride.name
                else -> null
            }

            AppLibraryAppRow(
                app = app,
                activeFolderRef = resolvedRef,
                customFolderName = customFolder?.name,
                categoryTitleRes = (builtInOverride ?: defaultCategory).appTitleRes,
                defaultCategory = defaultCategory,
                showDivider = index < lastIndex,
            )
        }
        return AppLibraryUiState.Ready(
            rows = rows,
            customFolders = config.customFolders,
            hasChanges = config.hasChanges,
        )
    }
}
