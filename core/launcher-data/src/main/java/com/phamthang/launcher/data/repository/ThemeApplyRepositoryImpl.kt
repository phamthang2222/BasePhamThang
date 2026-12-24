package com.phamthang.launcher.data.repository

import android.net.Uri
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.repository.HomeLayoutRepository
import com.phamthang.launcher.domain.model.theme.BundledTheme
import com.phamthang.launcher.domain.repository.LauncherThemeRepository
import com.phamthang.launcher.domain.model.theme.WidgetThemeRef
import com.phamthang.launcher.domain.model.theme.ThemeItem
import com.phamthang.launcher.domain.model.theme.WidgetSetItem
import com.phamthang.launcher.common.suspendRunCatching
import com.phamthang.launcher.domain.repository.LauncherWallpaperRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import com.phamthang.launcher.data.local.file.ThemeFileStore
import com.phamthang.launcher.data.remote.theme.DownloadGroup
import com.phamthang.launcher.data.remote.theme.ThemeDownloader
import com.phamthang.launcher.domain.repository.ThemeApplyRepository

/** Tải ảnh bằng [ThemeDownloader], cất trong [ThemeFileStore], rồi ghi lựa chọn vào [LauncherThemeRepository]. */
internal class ThemeApplyRepositoryImpl @Inject constructor(
    private val downloader: ThemeDownloader,
    private val files: ThemeFileStore,
    private val themeRepository: LauncherThemeRepository,
    private val wallpaperRepository: LauncherWallpaperRepository,
    private val homeLayoutRepository: HomeLayoutRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ThemeApplyRepository {

    /** Mỗi lúc chỉ áp dụng một phần, để lần dọn ảnh cũ không xoá nhầm ảnh đang tải. */
    private val mutex = Mutex()

    override suspend fun applyIcons(theme: ThemeItem, onProgress: (Int) -> Unit): Result<Unit> = apply {
        val pack = requireNotNull(theme.iconPack) { "Theme ${theme.id} has no icons" }
        if (!theme.isBundled) {
            val images = pack.icons.mapKeys { it.key.slotId } +
                listOfNotNull(pack.baseUrl?.let { ThemeFileStore.ICON_BASE to it })
            downloader.download(listOf(DownloadGroup(files.iconDir(theme.id, theme.version), images)), onProgress)
        }
        themeRepository.applyIconPack(BundledTheme.iconPackIdOf(theme.id), theme.version).getOrThrow()
    }

    override suspend fun applyWallpaper(
        theme: ThemeItem,
        screenWidth: Int,
        screenHeight: Int,
        onProgress: (Int) -> Unit,
    ): Result<Unit> = apply {
        val wallpaper = requireNotNull(theme.wallpaper) { "Theme ${theme.id} has no wallpaper" }
        val result = if (theme.isBundled) {
            wallpaperRepository.applyAsset(BundledTheme.WALLPAPER_ASSET, screenWidth, screenHeight, alsoLockScreen = true)
        } else {
            val dir = files.wallpaperDir(theme.id, theme.version)
            downloader.download(
                listOf(DownloadGroup(dir, mapOf(ThemeFileStore.WALLPAPER_FILE to wallpaper.url))),
                onProgress,
            )
            val image = File(dir, ThemeFileStore.WALLPAPER_FILE)
            wallpaperRepository.applyImage(Uri.fromFile(image), screenWidth, screenHeight, alsoLockScreen = true)
        }
        result.getOrThrow()
        themeRepository.setActiveWallpaperId(theme.id).getOrThrow()
    }

    override suspend fun applyWidgets(
        theme: ThemeItem,
        kinds: Set<WidgetKind>,
        onProgress: (Int) -> Unit,
    ): Result<Int> = apply {
        val set = theme.requireWidgetSet()
        // Loại mà theme không có ảnh thì giữ giao diện hiện tại.
        val available = if (set.colors == null) kinds else kinds.intersect(set.themedKinds)
        if (available.isEmpty()) return@apply 0
        val ref = downloadWidgets(theme, set, onProgress)
        val widgets = widgetsOnHome(available)
        themeRepository.setWidgetTheme(widgets.map { it.key }.toSet(), available, ref).getOrThrow()
        widgets.size
    }

    override suspend fun useForNewWidgets(theme: ThemeItem, onProgress: (Int) -> Unit): Result<Unit> = apply {
        val ref = downloadWidgets(theme, theme.requireWidgetSet(), onProgress)
        themeRepository.setNewWidgetTheme(ref).getOrThrow()
    }

    /**
     * Tải ảnh của mọi loại widget trong [set], kể cả loại chưa có trên Home, để thêm widget lúc không có mạng vẫn đúng theme.
     * Trả về null với theme có sẵn trong app: theme này không có màu riêng, widget dùng giao diện gốc.
     */
    private suspend fun downloadWidgets(
        theme: ThemeItem,
        set: WidgetSetItem,
        onProgress: (Int) -> Unit,
    ): WidgetThemeRef? {
        val colors = set.colors ?: return null
        val groups = set.themedKinds.map { kind ->
            val images = set.backgrounds.filterKeys { it.kind == kind }.mapKeys { it.key.size.name }
            DownloadGroup(files.widgetDir(theme.id, theme.version, kind), images)
        }
        downloader.download(groups, onProgress)
        return WidgetThemeRef(theme.id, theme.version, colors)
    }

    private fun ThemeItem.requireWidgetSet(): WidgetSetItem = requireNotNull(widgetSet) { "Theme $id has no widgets" }

    private val WidgetSetItem.themedKinds: Set<WidgetKind> get() = backgrounds.keys.map { it.kind }.toSet()

    /** Các widget thuộc [kinds] trên mọi trang Home. */
    private suspend fun widgetsOnHome(kinds: Set<WidgetKind>): List<HomeWidget> =
        homeLayoutRepository.load().getOrThrow()?.pages.orEmpty().flatten()
            .mapNotNull { HomeWidget.parse(it.key) }
            .filter { it.kind in kinds }

    private val ThemeItem.isBundled: Boolean get() = id == BundledTheme.ID

    /** Chạy [block] lần lượt, gói lỗi vào [Result], xong thì dọn ảnh không còn dùng. */
    private suspend fun <T> apply(block: suspend () -> T): Result<T> = mutex.withLock {
        suspendRunCatching {
            val value = block()
            withContext(ioDispatcher) { deleteUnusedFiles() }
            value
        }
    }

    /** Hình nền đã được chép sang kho riêng khi áp dụng nên không cần giữ; chỉ giữ icon và widget đang dùng. */
    private suspend fun deleteUnusedFiles() {
        themeRepository.awaitLoaded()
        val state = themeRepository.state.value
        val icons = state.activeIconPackId?.let { files.iconDir(it, state.activeIconPackVersion) }
        val widgets = state.widgetThemes.mapNotNull { (key, ref) ->
            HomeWidget.parse(key)?.let { files.widgetDir(ref.themeId, ref.version, it.kind) }
        }
        // Giữ cả ảnh cho widget sẽ thêm sau này.
        val newWidgets = state.newWidgetThemes.byKind.map { (kind, ref) -> files.widgetDir(ref.themeId, ref.version, kind) } +
            state.newWidgetThemes.fallback?.let { ref ->
                WidgetKind.entries.map { files.widgetDir(ref.themeId, ref.version, it) }
            }.orEmpty()
        files.deleteExcept((widgets + newWidgets + listOfNotNull(icons)).toSet())
    }
}
