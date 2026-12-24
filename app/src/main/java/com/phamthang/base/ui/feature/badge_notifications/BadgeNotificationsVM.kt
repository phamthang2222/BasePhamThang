package com.phamthang.base.ui.feature.badge_notifications

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.launcher.domain.model.badge.AppBadgeConfig
import com.phamthang.launcher.domain.repository.BadgeNotificationRepository
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.platform.icon.IconProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface BadgeNotificationsUiState {
    data object Loading : BadgeNotificationsUiState
    data class Ready(
        val allowedApps: List<LauncherApp>,
        val notAllowedApps: List<LauncherApp>,
        val isAccessGranted: Boolean,
    ) : BadgeNotificationsUiState
}

@HiltViewModel
class BadgeNotificationsVM @Inject constructor(
    appRepository: AppRepository,
    private val badgeRepository: BadgeNotificationRepository,
    private val iconProvider: IconProvider,
) : ViewModel() {

    val uiState: StateFlow<BadgeNotificationsUiState> =
        combine(
            appRepository.observeApps(),
            badgeRepository.appConfigs,
            badgeRepository.isAccessGranted,
        ) { apps, configs, isAccessGranted ->
            val allowed = mutableListOf<LauncherApp>()
            val notAllowed = mutableListOf<LauncherApp>()
            // Mục Setting của launcher không nhận thông báo nên không có gì để bật tắt.
            apps.filterNot { it.isLauncherSettings }.forEach { app ->
                val config = configs[app.packageName] ?: AppBadgeConfig()
                if (config.enabled) {
                    allowed.add(app)
                } else {
                    notAllowed.add(app)
                }
            }
            BadgeNotificationsUiState.Ready(
                allowedApps = allowed,
                notAllowedApps = notAllowed,
                isAccessGranted = isAccessGranted,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, BadgeNotificationsUiState.Loading)

    fun refreshAccessStatus() {
        viewModelScope.launch {
            badgeRepository.refreshAccessStatus()
        }
    }

    fun cachedIcon(app: LauncherApp): Bitmap? = iconProvider.getCached(app.key)

    suspend fun loadIcon(app: LauncherApp): Bitmap = iconProvider.load(app)
}
