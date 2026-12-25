package com.phamthang.base.ui.feature.theme.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.databinding.ItemThemeCardBinding
import com.phamthang.base.databinding.ItemThemeIconPackBinding
import com.phamthang.base.databinding.ItemThemeLoadErrorBinding
import com.phamthang.base.databinding.ItemThemeWallpaperBinding
import com.phamthang.base.databinding.ItemThemeWidgetBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.base.ui.feature.theme.ThemeGridEntry
import com.phamthang.base.ui.feature.theme.errorTitleRes
import com.phamthang.base.ui.feature.theme.loadThemeImage
import com.phamthang.base.ui.feature.theme.showThemeWidget
import com.phamthang.base.ui.feature.theme.widgetKinds
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.theme.IconSlot

/** Lưới 2 cột của màn Theme, dùng chung cho cả 4 tab. */
class ThemeGridAdapter(
    private val onItemClick: (ThemeGridEntry) -> Unit,
    private val onRetryClick: () -> Unit
) : ListAdapter<ThemeGridEntry, RecyclerView.ViewHolder>(DiffCallback) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is ThemeGridEntry.Theme -> TYPE_THEME
        is ThemeGridEntry.IconPack -> TYPE_ICON_PACK
        is ThemeGridEntry.Wallpaper -> TYPE_WALLPAPER
        is ThemeGridEntry.WidgetSet -> TYPE_WIDGET_SET
        is ThemeGridEntry.LoadError -> TYPE_LOAD_ERROR
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_THEME -> ThemeViewHolder(ItemThemeCardBinding.inflate(inflater, parent, false))
            TYPE_ICON_PACK -> IconPackViewHolder(ItemThemeIconPackBinding.inflate(inflater, parent, false))
            TYPE_WALLPAPER -> WallpaperViewHolder(ItemThemeWallpaperBinding.inflate(inflater, parent, false))
            TYPE_WIDGET_SET -> WidgetSetViewHolder(ItemThemeWidgetBinding.inflate(inflater, parent, false))
            TYPE_LOAD_ERROR -> LoadErrorViewHolder(ItemThemeLoadErrorBinding.inflate(inflater, parent, false))
            else -> error("Unsupported viewType: $viewType")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val entry = getItem(position)) {
            is ThemeGridEntry.Theme -> (holder as ThemeViewHolder).bind(entry)
            is ThemeGridEntry.IconPack -> (holder as IconPackViewHolder).bind(entry)
            is ThemeGridEntry.Wallpaper -> (holder as WallpaperViewHolder).bind(entry)
            is ThemeGridEntry.WidgetSet -> (holder as WidgetSetViewHolder).bind(entry)
            is ThemeGridEntry.LoadError -> (holder as LoadErrorViewHolder).bind(entry)
        }
    }

    /** Ô báo lỗi chiếm cả hàng, còn lại mỗi thẻ một cột. */
    fun getSpanSize(position: Int): Int {
        if (position !in 0 until itemCount) return 1
        return if (getItem(position) is ThemeGridEntry.LoadError) FULL_SPAN else 1
    }

    inner class ThemeViewHolder(
        private val binding: ItemThemeCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: ThemeGridEntry.Theme) {
            binding.tvName.text = entry.theme.name
            binding.layoutInUse.isVisible = entry.isInUse
            binding.ivPreview.loadThemeImage(entry.theme.thumbnail, entry.theme.version)
            binding.root.tap { onItemClick(entry) }
        }
    }

    inner class IconPackViewHolder(
        private val binding: ItemThemeIconPackBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: ThemeGridEntry.IconPack) {
            binding.tvName.text = entry.theme.name
            binding.layoutInUse.isVisible = entry.isInUse
            val icons = entry.theme.iconPack?.icons.orEmpty()
            val previewUrls = PREVIEW_SLOTS.mapNotNull { icons[it] }
                .ifEmpty { icons.values.take(PREVIEW_SLOTS.size) }
            listOf(binding.ivIcon1, binding.ivIcon2, binding.ivIcon3, binding.ivIcon4)
                .forEachIndexed { index, view ->
                    view.loadThemeImage(previewUrls.getOrNull(index), entry.theme.version)
                }
            binding.root.tap { onItemClick(entry) }
        }
    }

    inner class WallpaperViewHolder(
        private val binding: ItemThemeWallpaperBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: ThemeGridEntry.Wallpaper) {
            binding.tvName.text = entry.theme.name
            binding.layoutInUse.isVisible = entry.isInUse
            binding.ivPreview.loadThemeImage(entry.theme.wallpaper?.thumbnail, entry.theme.version)
            binding.root.tap { onItemClick(entry) }
        }
    }

    /** Thẻ bộ widget: 4 widget cỡ nhỏ của theme, vẽ đủ nội dung như trên Home. */
    inner class WidgetSetViewHolder(
        private val binding: ItemThemeWidgetBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: ThemeGridEntry.WidgetSet) {
            binding.tvName.text = entry.theme.name
            val kinds = PREVIEW_WIDGETS.filter { it in entry.theme.widgetKinds }
            listOf(binding.widget1, binding.widget2, binding.widget3, binding.widget4)
                .forEachIndexed { index, preview ->
                    val kind = kinds.getOrNull(index)
                    if (kind == null) {
                        preview.removeAllViews()
                    } else {
                        preview.showThemeWidget(entry.theme, kind, WidgetSize.SMALL)
                    }
                }
            binding.root.tap { onItemClick(entry) }
        }
    }

    inner class LoadErrorViewHolder(
        private val binding: ItemThemeLoadErrorBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: ThemeGridEntry.LoadError) {
            binding.tvTitle.setText(entry.tab.errorTitleRes)
            binding.btnRetry.tap { onRetryClick() }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ThemeGridEntry>() {
        override fun areItemsTheSame(oldItem: ThemeGridEntry, newItem: ThemeGridEntry): Boolean {
            return oldItem.stableId == newItem.stableId
        }

        override fun areContentsTheSame(oldItem: ThemeGridEntry, newItem: ThemeGridEntry): Boolean {
            return oldItem == newItem
        }
    }

    companion object {
        /** Số cột của lưới. */
        const val FULL_SPAN = 2

        private const val TYPE_THEME = 0
        private const val TYPE_ICON_PACK = 1
        private const val TYPE_WALLPAPER = 2
        private const val TYPE_WIDGET_SET = 3
        private const val TYPE_LOAD_ERROR = 4

        private val PREVIEW_SLOTS = listOf(
            IconSlot.PHONE,
            IconSlot.MAIL,
            IconSlot.PHOTOS,
            IconSlot.CAMERA
        )

        private val PREVIEW_WIDGETS = listOf(
            WidgetKind.CLOCK,
            WidgetKind.CALENDAR,
            WidgetKind.ANALOG_CLOCK,
            WidgetKind.APP_SUGGESTIONS
        )
    }
}
