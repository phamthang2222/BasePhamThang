package com.phamthang.launcher.presentation.home.contract

import com.phamthang.launcher.domain.model.app.LauncherApp

/**
 * Một box kính trong Thư viện ứng dụng: tên nhóm và các app trong nhóm.
 *
 * @property id mã ổn định của nhóm, để danh sách nhận ra box cũ và chỉ vẽ lại box thay đổi.
 */
data class LibraryBox(val id: String, val title: String, val apps: List<LauncherApp>)
