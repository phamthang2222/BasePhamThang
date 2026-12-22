package com.phamthang.base.ui.feature.badge_notifications

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.badge.AppBadgeConfig
import com.phamthang.launcher.badge.BadgeNotificationRepository
import com.phamthang.launcher.badge.NotificationBucket
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.repository.AppRepository
import com.phamthang.launcher.utils.IconProvider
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

sealed interface AppBadgeDetailUiState {
    data object Invalid : AppBadgeDetailUiState
    data class Ready(
        val packageName: String,
        val appLabel: String,
        val app: LauncherApp?,
        val config: AppBadgeConfig,
    ) : AppBadgeDetailUiState
}

@HiltViewModel
class AppBadgeDetailVM @Inject constructor(
    savedStateHandle: SavedStateHandle,
    appRepository: AppRepository,
    private val badgeRepository: BadgeNotificationRepository,
    private val iconProvider: IconProvider,
) : ViewModel() {

    private val packageName: String =
        savedStateHandle.get<String>(AppBadgeDetailActivity.EXTRA_PACKAGE_NAME).orEmpty()
    private val appKey: String =
        savedStateHandle.get<String>(AppBadgeDetailActivity.EXTRA_APP_KEY).orEmpty()
    private val fallbackLabel: String =
        savedStateHandle.get<String>(AppBadgeDetailActivity.EXTRA_APP_LABEL).orEmpty()

    val uiState: StateFlow<AppBadgeDetailUiState> =
        if (packageName.isBlank()) {
            kotlinx.coroutines.flow.MutableStateFlow<AppBadgeDetailUiState>(AppBadgeDetailUiState.Invalid)
        } else {
            combine(
                appRepository.observeApps(),
                badgeRepository.appConfigs,
            ) { apps, configs ->
                val matchedApp = apps.firstOrNull { it.key == appKey }
                    ?: apps.firstOrNull { it.packageName == packageName }
                val config = configs[packageName] ?: AppBadgeConfig()
                AppBadgeDetailUiState.Ready(
                    packageName = packageName,
                    appLabel = matchedApp?.label?.takeIf { it.isNotBlank() } ?: fallbackLabel,
                    app = matchedApp,
                    config = config,
                )
            }.stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                AppBadgeDetailUiState.Ready(
                    packageName = packageName,
                    appLabel = fallbackLabel,
                    app = null,
                    config = badgeRepository.configFor(packageName),
                ),
            )
        }

    private val _saveFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val saveFailed: SharedFlow<Unit> = _saveFailed.asSharedFlow()

    fun cachedIcon(app: LauncherApp): Bitmap? = iconProvider.getCached(app.key)

    suspend fun loadIcon(app: LauncherApp): Bitmap = iconProvider.load(app)

    fun toggleMaster() {
        if (packageName.isBlank()) return
        val current = badgeRepository.configFor(packageName)
        viewModelScope.launch {
            badgeRepository.setAppEnabled(packageName, !current.enabled)
                .onFailure { _saveFailed.tryEmit(Unit) }
        }
    }

    fun toggleBucket(bucket: NotificationBucket) {
        if (packageName.isBlank()) return
        val current = badgeRepository.configFor(packageName)
        if (!current.enabled) return
        val nextEnabled = bucket !in current.buckets
        viewModelScope.launch {
            badgeRepository.setBucketEnabled(packageName, bucket, nextEnabled)
                .onFailure { _saveFailed.tryEmit(Unit) }
        }
    }
}
