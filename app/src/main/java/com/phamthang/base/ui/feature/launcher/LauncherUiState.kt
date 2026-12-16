package com.phamthang.base.ui.feature.launcher

import androidx.annotation.StringRes
import com.phamthang.base.model.HomeLayout
import com.phamthang.base.model.LauncherApp

data class LauncherUiState(
    val isLoading: Boolean = true,
    val apps: Map<String, LauncherApp> = emptyMap(),
    val sortedApps: List<LauncherApp> = emptyList(),
    val layout: HomeLayout = HomeLayout(),
    val isEditMode: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
) {
    val pages: List<List<LauncherApp>>
        get() = layout.pages.map { page -> page.mapNotNull { apps[it] } }

    val dock: List<LauncherApp>
        get() = layout.dock.mapNotNull { apps[it] }
}

sealed interface LauncherEvent {
    data class ShowMessage(@StringRes val messageRes: Int) : LauncherEvent
}
