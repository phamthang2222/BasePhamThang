package com.phamthang.base.model

import androidx.annotation.StringRes

/**
 * Một bộ trang phục 3D.
 *
 * [assetPath] trỏ tới file GLB trong `assets/` (hoặc sau này là URL/file đã tải về).
 * File GLB phải được skin vào CÙNG skeleton với avatar (cùng tên joint) để [SkeletonSync]
 * có thể khớp xương theo tên.
 */
data class Outfit(
    val id: String,
    @StringRes val nameRes: Int,
    val assetPath: String
)
