package com.phamthang.launcher.domain.usecase

import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.repository.AppRepository
import com.phamthang.launcher.domain.repository.HiddenAppsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject

/** App đang hiển thị trên launcher (đã lọc bỏ app người dùng ẩn). */
class ObserveVisibleAppsUseCase @Inject constructor(
    private val appRepository: AppRepository,
    private val hiddenAppsRepository: HiddenAppsRepository,
) {
    operator fun invoke(): Flow<List<LauncherApp>> =
        combine(appRepository.observeApps(), hiddenAppsRepository.hiddenKeys) { apps, hidden ->
            apps.filterNot { it.key in hidden }
        }.distinctUntilChanged()
}
