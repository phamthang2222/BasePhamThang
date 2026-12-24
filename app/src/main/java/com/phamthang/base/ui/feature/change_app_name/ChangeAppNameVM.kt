package com.phamthang.base.ui.feature.change_app_name

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.CustomAppNameRepository
import com.phamthang.launcher.platform.icon.IconProvider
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

sealed interface ChangeAppNameUiState {
    data object Loading : ChangeAppNameUiState
    data class Ready(
        val apps: List<LauncherApp>,
        val hasCustomNames: Boolean,
    ) : ChangeAppNameUiState
}

@HiltViewModel
class ChangeAppNameVM @Inject constructor(
    appRepository: AppRepository,
    private val customAppNameRepository: CustomAppNameRepository,
    private val iconProvider: IconProvider,
) : ViewModel() {

    val uiState: StateFlow<ChangeAppNameUiState> =
        combine(
            appRepository.observeApps(),
            customAppNameRepository.customNames,
        ) { apps, customNames ->
            ChangeAppNameUiState.Ready(
                apps = apps,
                hasCustomNames = customNames.isNotEmpty(),
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ChangeAppNameUiState.Loading)

    private val _saveFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val saveFailed: SharedFlow<Unit> = _saveFailed.asSharedFlow()

    fun cachedIcon(app: LauncherApp): Bitmap? = iconProvider.getCached(app.key)

    suspend fun loadIcon(app: LauncherApp): Bitmap = iconProvider.load(app)

    fun rename(app: LauncherApp, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed.length > CustomAppNameRepository.MAX_NAME_LENGTH) return
        viewModelScope.launch {
            customAppNameRepository.rename(app.key, trimmed, app.originalLabel)
                .onFailure { _saveFailed.tryEmit(Unit) }
        }
    }

    fun resetAll() {
        viewModelScope.launch {
            customAppNameRepository.resetAll()
                .onFailure { _saveFailed.tryEmit(Unit) }
        }
    }
}
