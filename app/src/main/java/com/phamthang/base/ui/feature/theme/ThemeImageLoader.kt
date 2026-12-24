package com.phamthang.base.ui.feature.theme

import android.widget.ImageView
import com.bumptech.glide.Glide
import com.bumptech.glide.signature.ObjectKey

/**
 * Tải ảnh của theme từ [url] (link server hoặc asset của theme có sẵn); null thì xoá ảnh đang hiện.
 * [version] tăng khi server thay ảnh nhưng giữ nguyên link, để Glide bỏ bản đã lưu và tải lại.
 * [thumbnailUrl] là ảnh nhỏ hiện tạm trong lúc chờ ảnh lớn.
 */
fun ImageView.loadThemeImage(url: String?, version: Int, thumbnailUrl: String? = null) {
    val manager = Glide.with(this)
    if (url == null) {
        manager.clear(this)
        setImageDrawable(null)
        return
    }
    val signature = ObjectKey(version)
    val request = manager.load(url).signature(signature)
    if (thumbnailUrl != null && thumbnailUrl != url) {
        request.thumbnail(manager.load(thumbnailUrl).signature(signature)).into(this)
    } else {
        request.into(this)
    }
}
