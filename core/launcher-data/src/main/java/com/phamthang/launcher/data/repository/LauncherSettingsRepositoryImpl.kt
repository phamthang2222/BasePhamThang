package com.phamthang.launcher.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.LauncherSettings
import com.phamthang.launcher.domain.model.home.PageTransition
import com.phamthang.launcher.common.suspendRunCatching
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import com.phamthang.launcher.domain.repository.LauncherSettingsRepository

/**
 * Lưu tuỳ chọn trong SharedPreferences riêng của launcher, đọc từ bộ nhớ một lần rồi giữ trong [state].
 * Ghi bằng commit ở luồng nền, để luồng chính không phải chờ ghi xong khi Activity dừng.
 */
internal class LauncherSettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : LauncherSettingsRepository {

    /** Tuỳ chọn đang dùng; null = chưa đọc từ bộ nhớ. */
    private val state = MutableStateFlow<LauncherSettings?>(null)

    /** Bản đã ghi xuống bộ nhớ gần nhất, để không ghi lại khi không có gì đổi. */
    private var written: LauncherSettings? = null

    private val loadMutex = Mutex()
    private val writeMutex = Mutex()

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override val settings: Flow<LauncherSettings> = state.filterNotNull().onStart { ensureLoaded() }

    override suspend fun update(transform: (LauncherSettings) -> LauncherSettings): Result<Unit> {
        ensureLoaded()
        state.update { current -> transform(current ?: LauncherSettings()) }
        // Rời màn hình ngay sau khi bấm thì vẫn phải ghi xong, nên phần này không huỷ được.
        return withContext(NonCancellable + Dispatchers.IO) {
            suspendRunCatching { writeMutex.withLock { writeLatest() } }
        }
    }

    /** Đọc từ bộ nhớ một lần duy nhất; đọc lỗi thì dùng giá trị mặc định. */
    private suspend fun ensureLoaded() {
        if (state.value != null) return
        loadMutex.withLock {
            if (state.value != null) return@withLock
            state.value = withContext(Dispatchers.IO) { runCatching { read() }.getOrDefault(LauncherSettings()) }
        }
    }

    private fun read(): LauncherSettings {
        val default = LauncherSettings()
        return LauncherSettings(
            grid = GridSize.fromId(prefs.getString(KEY_GRID, null)),
            transition = PageTransition.fromId(prefs.getString(KEY_TRANSITION, null)),
            hideNavigation = prefs.getBoolean(KEY_HIDE_NAVIGATION, default.hideNavigation),
            autoArrange = prefs.getBoolean(KEY_AUTO_ARRANGE, default.autoArrange),
            hideAppName = prefs.getBoolean(KEY_HIDE_APP_NAME, default.hideAppName),
            flexibleTextSize = prefs.getBoolean(KEY_FLEXIBLE_TEXT_SIZE, default.flexibleTextSize),
            textSizePercent = prefs.getInt(KEY_TEXT_SIZE_PERCENT, default.textSizePercent)
                .coerceIn(LauncherSettings.MIN_TEXT_SIZE_PERCENT, LauncherSettings.MAX_TEXT_SIZE_PERCENT),
        )
    }

    /** Ghi bản mới nhất. Nhiều thay đổi liên tiếp thì lần ghi sau bỏ qua nếu lần trước đã ghi đủ. */
    private fun writeLatest() {
        val latest = state.value ?: return
        if (latest == written) return
        prefs.edit(commit = true) {
            putString(KEY_GRID, latest.grid.id)
            putString(KEY_TRANSITION, latest.transition.name)
            putBoolean(KEY_HIDE_NAVIGATION, latest.hideNavigation)
            putBoolean(KEY_AUTO_ARRANGE, latest.autoArrange)
            putBoolean(KEY_HIDE_APP_NAME, latest.hideAppName)
            putBoolean(KEY_FLEXIBLE_TEXT_SIZE, latest.flexibleTextSize)
            putInt(KEY_TEXT_SIZE_PERCENT, latest.textSizePercent)
        }
        written = latest
    }

    private companion object {
        const val PREFS_NAME = "launcher_settings"
        const val KEY_GRID = "home_grid"
        const val KEY_TRANSITION = "page_transition"
        const val KEY_HIDE_NAVIGATION = "hide_navigation"
        const val KEY_AUTO_ARRANGE = "auto_arrange"
        const val KEY_HIDE_APP_NAME = "hide_app_name"
        const val KEY_FLEXIBLE_TEXT_SIZE = "flexible_text_size"
        const val KEY_TEXT_SIZE_PERCENT = "text_size_percent"
    }
}
