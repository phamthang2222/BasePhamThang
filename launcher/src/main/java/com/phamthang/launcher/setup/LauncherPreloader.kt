package com.phamthang.launcher.setup

import com.phamthang.launcher.glass.GlassBackdrop
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.model.LauncherSettings
import com.phamthang.launcher.repository.AppRepository
import com.phamthang.launcher.repository.HomeLayoutRepository
import com.phamthang.launcher.repository.LauncherSettingsRepository
import com.phamthang.launcher.utils.HomeLayoutReducer
import com.phamthang.launcher.utils.IconProvider
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Chuẩn bị sẵn Launcher trước khi mở lần đầu (chạy trong lúc màn "Hello" đang hiện):
 * đọc danh sách app, tạo và lưu bố cục Home mặc định, vẽ sẵn icon trang đầu + Dock
 * và làm sẵn ảnh nền mờ. Nhờ vậy LauncherActivity mở lên là có ngay giao diện.
 */
@Singleton
class LauncherPreloader @Inject constructor(
    private val appRepository: AppRepository,
    private val layoutRepository: HomeLayoutRepository,
    private val settingsRepository: LauncherSettingsRepository,
    private val iconProvider: IconProvider,
    private val glassBackdrop: GlassBackdrop,
) {

    suspend fun prepare(screenWidth: Int, screenHeight: Int): Result<Unit> = runCatching {
        val apps = appRepository.observeApps().first()
        val byKey = apps.associateBy { it.key }
        val layout = layoutRepository.load().getOrNull() ?: run {
            val settings = settingsRepository.load().getOrDefault(LauncherSettings())
            HomeLayoutReducer.createDefault(apps.map { it.key }, preferredDockKeys(apps), settings.grid)
                .also { layoutRepository.save(it).getOrThrow() }
        }
        // Icon thấy ngay khi mở: trang đầu và Dock. Các trang sau LauncherActivity tự vẽ dần.
        val firstKeys = layout.dock + layout.pages.firstOrNull().orEmpty().map { it.key }
        firstKeys.mapNotNull { byKey[it] }.forEach { app -> runCatching { iconProvider.load(app) } }
        glassBackdrop.refresh(screenWidth, screenHeight)
    }

    private suspend fun preferredDockKeys(apps: List<LauncherApp>): List<String> =
        appRepository.preferredDockPackages().mapNotNull { pkg ->
            apps.firstOrNull { it.packageName == pkg }?.key
        }
}
