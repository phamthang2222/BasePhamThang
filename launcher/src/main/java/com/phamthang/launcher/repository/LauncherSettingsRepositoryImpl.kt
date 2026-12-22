package com.phamthang.launcher.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.phamthang.launcher.model.GridSize
import com.phamthang.launcher.model.LauncherSettings
import com.phamthang.launcher.model.PageTransition
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Lưu lưới và hiệu ứng chuyển trang trong SharedPreferences riêng của launcher.
 * Ghi bằng commit ở luồng nền, để luồng chính không phải chờ ghi xong khi Activity dừng.
 */
class LauncherSettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : LauncherSettingsRepository {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override suspend fun load(): Result<LauncherSettings> = withContext(Dispatchers.IO) {
        runCatching {
            LauncherSettings(
                grid = GridSize.fromId(prefs.getString(KEY_GRID, null)),
                transition = PageTransition.fromId(prefs.getString(KEY_TRANSITION, null)),
            )
        }
    }

    override suspend fun setGrid(grid: GridSize): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            // Được gọi mỗi lần lưu bố cục: lưới không đổi thì khỏi ghi lại.
            if (prefs.getString(KEY_GRID, null) != grid.id) prefs.edit(commit = true) { putString(KEY_GRID, grid.id) }
        }
    }

    override suspend fun setTransition(transition: PageTransition): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { prefs.edit(commit = true) { putString(KEY_TRANSITION, transition.name) } }
    }

    private companion object {
        const val PREFS_NAME = "launcher_settings"
        const val KEY_GRID = "home_grid"
        const val KEY_TRANSITION = "page_transition"
    }
}
