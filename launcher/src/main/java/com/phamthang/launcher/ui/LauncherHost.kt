package com.phamthang.launcher.ui

import android.view.View
import android.widget.ImageView
import com.phamthang.launcher.model.LauncherApp

/** Các hành động mà adapter và lưới của launcher cần từ màn hình chứa nó. */
interface LauncherHost {
    val isEditMode: Boolean

    /** Key của icon đang được kéo (ẩn ô thật để chỉ thấy icon nổi); null nếu không kéo. */
    val hiddenKey: String?

    fun bindIcon(imageView: ImageView, app: LauncherApp)
    fun isNewApp(key: String): Boolean
    fun onAppClick(app: LauncherApp, anchor: View)
    fun onAppLongClick(app: LauncherApp, anchor: View)
    fun onRemoveBadgeClick(app: LauncherApp)
    fun buildLibraryItems(query: String): List<LibraryItem>
}

sealed interface LibraryItem {
    data class Header(val title: String) : LibraryItem
    data class App(val app: LauncherApp) : LibraryItem
}
