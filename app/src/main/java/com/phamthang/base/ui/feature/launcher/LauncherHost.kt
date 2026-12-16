package com.phamthang.base.ui.feature.launcher

import android.view.View
import android.widget.ImageView
import com.phamthang.base.model.LauncherApp

/** Các hành động mà adapter của launcher cần từ màn hình chứa nó. */
interface LauncherHost {
    val isEditMode: Boolean
    fun bindIcon(imageView: ImageView, app: LauncherApp)
    fun onAppClick(app: LauncherApp, anchor: View)
    fun onAppLongClick(app: LauncherApp, anchor: View)
    fun onRemoveBadgeClick(app: LauncherApp)
    fun onPageReordered(pageIndex: Int, keys: List<String>)
    fun onDockReordered(keys: List<String>)
    fun onDragStateChanged(isDragging: Boolean)
    fun onEmptyAreaLongPress()
    fun onSwipeDown()
    fun buildLibraryItems(query: String): List<LibraryItem>
}

sealed interface LibraryItem {
    data class Header(val title: String) : LibraryItem
    data class App(val app: LauncherApp) : LibraryItem
}
