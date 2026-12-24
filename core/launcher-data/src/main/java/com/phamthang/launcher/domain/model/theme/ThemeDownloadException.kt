package com.phamthang.launcher.domain.model.theme

import java.io.IOException

/** Không tải được ảnh của theme (mất mạng, server lỗi, thiếu ảnh hoặc hết bộ nhớ). */
class ThemeDownloadException(cause: Throwable) : IOException(cause)
