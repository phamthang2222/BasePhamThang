package com.phamthang.launcher.domain.repository

import kotlinx.coroutines.flow.StateFlow

/** Ngôn ngữ người dùng chọn trong app. Module :app cài đặt, vì màn chọn và nơi lưu ngôn ngữ nằm ở đó. */
interface AppLanguage {

    /** Mã ngôn ngữ đang chọn, ví dụ "vi"; chuỗi rỗng là chưa chọn và dùng theo ngôn ngữ máy. */
    val code: StateFlow<String>
}
