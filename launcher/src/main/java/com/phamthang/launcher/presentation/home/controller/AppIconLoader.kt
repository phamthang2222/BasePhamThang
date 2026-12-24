package com.phamthang.launcher.presentation.home.controller

import android.graphics.drawable.BitmapDrawable
import android.widget.ImageView
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.presentation.home.state.LauncherUiState
import com.phamthang.launcher.platform.icon.IconProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Đưa icon app lên ImageView và tải trước icon để vuốt trang không thấy ô trống. */
internal class AppIconLoader(
    private val iconProvider: IconProvider,
    private val scope: CoroutineScope,
) {
    private var preloadJob: Job? = null

    /**
     * Gắn icon của [app] vào [imageView]. Có sẵn trong bộ nhớ thì gắn ngay, chưa có thì tải ngầm.
     * View của danh sách được dùng lại nên phải huỷ lần tải cũ và kiểm tra key trước khi gắn ảnh.
     */
    fun bind(imageView: ImageView, app: LauncherApp) {
        (imageView.getTag(R.id.launcher_icon_job) as? Job)?.cancel()
        imageView.setTag(R.id.launcher_icon_key, app.key)
        val cached = iconProvider.getCached(app.key)
        if (cached != null) {
            // Gắn lại cùng một ảnh thì bỏ qua: setImageBitmap tạo drawable mới và yêu cầu layout lại.
            if ((imageView.drawable as? BitmapDrawable)?.bitmap !== cached) imageView.setImageBitmap(cached)
            return
        }
        imageView.setImageDrawable(null)
        val job = scope.launch {
            val bitmap = iconProvider.load(app)
            if (imageView.getTag(R.id.launcher_icon_key) == app.key) imageView.setImageBitmap(bitmap)
        }
        imageView.setTag(R.id.launcher_icon_job, job)
    }

    /** Tải trước icon: Dock và trang đang xem trước, rồi các trang khác, cuối cùng là app chỉ có trong Thư viện. */
    fun preload(state: LauncherUiState.Ready, currentPage: Int) {
        preloadJob?.cancel()
        val pages = state.pages
        val ordered = buildList {
            addAll(state.dock)
            pages.getOrNull(currentPage)?.forEach { add(it.app) }
            pages.forEachIndexed { index, page -> if (index != currentPage) page.forEach { add(it.app) } }
            addAll(state.sortedApps)
        }.distinctBy { it.key }
        preloadJob = scope.launch { iconProvider.preload(ordered) }
    }
}
