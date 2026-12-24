package com.phamthang.base.ui.feature.app_library

import androidx.annotation.StringRes
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.library.LibraryCategory

data class AppLibraryAppRow(
    val app: LauncherApp,
    val activeFolderRef: String?,
    val customFolderName: String?,
    @StringRes val categoryTitleRes: Int,
    val defaultCategory: LibraryCategory,
    val showDivider: Boolean,
)

data class CategoryOption(
    val folderRef: String?,
    val customTitle: String?,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int?,
    val isSelected: Boolean,
    val showDivider: Boolean,
)

data class ManageLibraryFolderRow(
    val folderRef: String,
    val customFolderId: String?,
    val customTitle: String?,
    @StringRes val titleRes: Int?,
    val appCount: Int,
    val showDivider: Boolean,
) {
    val isCustom: Boolean get() = customFolderId != null
}

data class FolderTarget(
    val folderRef: String,
    val customFolder: CustomLibraryFolder?,
    val builtInCategory: LibraryCategory?,
    @StringRes val titleRes: Int?,
) {
    val isCustom: Boolean get() = customFolder != null
}

data class FolderAppCheckRow(
    val app: LauncherApp,
    val isChecked: Boolean,
    val showDivider: Boolean,
)
