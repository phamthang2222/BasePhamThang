package com.phamthang.base.ui.feature.theme.detail.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.R
import com.phamthang.base.databinding.ItemThemeWidgetPreviewBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.base.ui.feature.theme.showThemeWidget
import com.phamthang.base.ui.feature.theme.widgetKinds
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.theme.ThemeItem

/**
 * Một ô trong bước Widget theo Figma: một hoặc hai widget trên nền màu, dùng chung một nút Apply.
 * [isWide] là ô chiếm cả hàng.
 */
data class WidgetPreviewItem(
    val theme: ThemeItem,
    val kinds: List<WidgetKind>,
    val size: WidgetSize,
    val isWide: Boolean,
    @param:ColorRes val tintRes: Int,
)

/** Chia bộ widget của theme thành các ô như Figma; rỗng nếu theme không có widget. */
fun ThemeItem.toWidgetPreviews(): List<WidgetPreviewItem> {
    val available = widgetKinds
    fun item(kinds: List<WidgetKind>, isWide: Boolean, tintRes: Int, size: WidgetSize = WidgetSize.SMALL) =
        kinds.filter { it in available }.takeIf { it.isNotEmpty() }
            ?.let { WidgetPreviewItem(this, it, size, isWide, tintRes) }

    // Bộ gốc có thêm Thời tiết nên Gợi ý ứng dụng đứng nửa hàng; theme server thì chiếm cả hàng cho kín lưới.
    val appsOnHalfRow = WidgetKind.WEATHER in available
    return listOfNotNull(
        item(listOf(WidgetKind.CALENDAR, WidgetKind.ANALOG_CLOCK), isWide = true, R.color.theme_widget_tint_indigo),
        item(listOf(WidgetKind.WEATHER), isWide = false, R.color.theme_widget_tint_blue),
        item(listOf(WidgetKind.CLOCK), isWide = false, R.color.theme_widget_tint_purple),
        item(listOf(WidgetKind.BATTERY), isWide = false, R.color.theme_widget_tint_blue),
        item(
            kinds = listOf(WidgetKind.APP_SUGGESTIONS),
            isWide = !appsOnHalfRow,
            tintRes = R.color.theme_widget_tint_indigo,
            size = if (appsOnHalfRow) WidgetSize.SMALL else WidgetSize.MEDIUM,
        ),
    )
}

/**
 * Danh sách ô widget của theme. [onApplyClick] null thì ẩn nút Apply của từng ô,
 * dùng cho màn có một nút Apply chung cho cả bộ.
 */
class WidgetPreviewAdapter(
    private val onApplyClick: ((WidgetPreviewItem) -> Unit)? = null,
) : ListAdapter<WidgetPreviewItem, WidgetPreviewAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemThemeWidgetPreviewBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    /** Tạo layout manager đi kèm, vì số cột mỗi ô phụ thuộc [WidgetPreviewItem.isWide]. */
    fun createLayoutManager(context: Context) = GridLayoutManager(context, SPAN_COUNT).apply {
        spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                if (position !in 0 until itemCount) return 1
                return if (getItem(position).isWide) SPAN_COUNT else 1
            }
        }
    }

    inner class ViewHolder(
        private val binding: ItemThemeWidgetPreviewBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: WidgetPreviewItem) {
            val context = binding.root.context
            binding.cardWidgets.setCardBackgroundColor(ContextCompat.getColor(context, item.tintRes))
            val density = context.resources.displayMetrics.density
            val widthDp = if (item.size == WidgetSize.SMALL) SMALL_PREVIEW_DP else MEDIUM_PREVIEW_WIDTH_DP
            val heightDp = if (item.size == WidgetSize.SMALL) SMALL_PREVIEW_DP else MEDIUM_PREVIEW_HEIGHT_DP
            listOf(binding.previewFirst, binding.previewSecond).forEachIndexed { index, preview ->
                val kind = item.kinds.getOrNull(index)
                preview.isVisible = kind != null
                if (kind == null) {
                    preview.removeAllViews()
                    return@forEachIndexed
                }
                preview.updateLayoutParams {
                    width = (widthDp * density).toInt()
                    height = (heightDp * density).toInt()
                }
                preview.showThemeWidget(item.theme, kind, item.size)
            }
            binding.btnApplyWidget.isVisible = onApplyClick != null
            binding.btnApplyWidget.tap { onApplyClick?.invoke(item) }
        }
    }

    private companion object {
        const val SPAN_COUNT = 2
        const val SMALL_PREVIEW_DP = 120
        const val MEDIUM_PREVIEW_WIDTH_DP = 292
        const val MEDIUM_PREVIEW_HEIGHT_DP = 119

        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<WidgetPreviewItem>() {
            override fun areItemsTheSame(oldItem: WidgetPreviewItem, newItem: WidgetPreviewItem): Boolean =
                oldItem.theme.id == newItem.theme.id && oldItem.kinds == newItem.kinds

            override fun areContentsTheSame(oldItem: WidgetPreviewItem, newItem: WidgetPreviewItem): Boolean =
                oldItem == newItem
        }
    }
}
