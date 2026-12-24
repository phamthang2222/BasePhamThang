package com.phamthang.launcher.setup

import com.phamthang.launcher.glass.GlassBackdrop
import com.phamthang.launcher.model.HomeLayout
import com.phamthang.launcher.model.LauncherApp
import com.phamthang.launcher.repository.AppRepository
import com.phamthang.launcher.repository.HomeLayoutRepository
import com.phamthang.launcher.repository.preferredDockKeys
import com.phamthang.launcher.utils.IconProvider
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Chuẩn bị sẵn Launcher trước khi mở (chạy trong lúc màn "Hello" đang hiện):
 * đọc danh sách app, tạo và lưu bố cục Home mặc định nếu chưa có, vẽ sẵn icon trang đầu + Dock
 * và làm sẵn ảnh nền mờ. Nhờ vậy LauncherActivity mở lên là có ngay giao diện.
 */
@Singleton
class LauncherPreloader @Inject constructor(
    private val appRepository: AppRepository,
    private val layoutRepository: HomeLayoutRepository,
    private val iconProvider: IconProvider,
    private val glassBackdrop: GlassBackdrop,
) {

    /** Chạy toàn bộ phần chuẩn bị cho màn hình kích thước [screenWidth]x[screenHeight] (px). */
    suspend fun prepare(screenWidth: Int, screenHeight: Int): Result<Unit> = runCatching {
        val apps = appRepository.observeApps().first()
        val byKey = apps.associateBy { it.key }
        // Chỉ ghi khi chưa có bố cục: từ lần mở thứ hai, bố cục người dùng đã xếp không bị ghi lại ở đây.
        val layout = layoutRepository.load().getOrThrow() ?: createDefaultLayout(apps)
        // Icon thấy ngay khi mở: trang đầu và Dock. Các trang sau LauncherActivity tự vẽ dần.
        val firstKeys = layout.dock + layout.pages.firstOrNull().orEmpty().map { it.key }
        firstKeys.mapNotNull { byKey[it] }.forEach { app -> runCatching { iconProvider.load(app) } }
        glassBackdrop.refresh(screenWidth, screenHeight)
    }

    /** Tạo bố cục Home mặc định cho [apps] và lưu lại. */
    private suspend fun createDefaultLayout(apps: List<LauncherApp>): HomeLayout {
        val layout = layoutRepository.loadOrDefault(apps.map { it.key }, appRepository.preferredDockKeys(apps))
        layoutRepository.save(layout).getOrThrow()
        return layout
    }
}
