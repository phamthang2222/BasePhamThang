package com.phamthang.base.ui.feature.theme.adapter

import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.databinding.ItemThemeCardBinding
import com.phamthang.base.databinding.ItemThemeIconPackBinding
import com.phamthang.base.databinding.ItemThemeWallpaperBinding
import com.phamthang.base.databinding.ItemThemeWidgetBinding
import com.phamthang.base.extention.tap
import com.phamthang.base.ui.feature.theme.ThemeGridEntry
import com.phamthang.launcher.model.WidgetSize
import com.phamthang.launcher.theme.IconSlot

class ThemeGridAdapter(
    private val onItemClick: (ThemeGridEntry) -> Unit
) : ListAdapter<ThemeGridEntry, RecyclerView.ViewHolder>(DiffCallback) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is ThemeGridEntry.Theme -> TYPE_THEME
        is ThemeGridEntry.IconPack -> TYPE_ICON_PACK
        is ThemeGridEntry.Wallpaper -> TYPE_WALLPAPER
        is ThemeGridEntry.Widget -> TYPE_WIDGET
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_THEME -> ThemeViewHolder(ItemThemeCardBinding.inflate(inflater, parent, false))
            TYPE_ICON_PACK -> IconPackViewHolder(ItemThemeIconPackBinding.inflate(inflater, parent, false))
            TYPE_WALLPAPER -> WallpaperViewHolder(ItemThemeWallpaperBinding.inflate(inflater, parent, false))
            TYPE_WIDGET -> WidgetViewHolder(ItemThemeWidgetBinding.inflate(inflater, parent, false))
            else -> error("Unsupported viewType: $viewType")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val entry = getItem(position)) {
            is ThemeGridEntry.Theme -> (holder as ThemeViewHolder).bind(entry)
            is ThemeGridEntry.IconPack -> (holder as IconPackViewHolder).bind(entry)
            is ThemeGridEntry.Wallpaper -> (holder as WallpaperViewHolder).bind(entry)
            is ThemeGridEntry.Widget -> (holder as WidgetViewHolder).bind(entry)
        }
    }

    fun getSpanSize(position: Int): Int {
        if (position !in 0 until itemCount) return 1
        return when (val entry = getItem(position)) {
            is ThemeGridEntry.Widget -> when (entry.item.size) {
                WidgetSize.SMALL -> 1
                WidgetSize.MEDIUM, WidgetSize.LARGE -> 2
            }
            else -> 1
        }
    }

    private fun loadAsset(imageView: ImageView, assetPath: String?) {
        if (assetPath.isNullOrBlank()) {
            imageView.setImageDrawable(null)
            return
        }
        Glide.with(imageView)
            .load(Uri.parse("file:///android_asset/$assetPath"))
            .into(imageView)
    }

    inner class ThemeViewHolder(
        private val binding: ItemThemeCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: ThemeGridEntry.Theme) {
            binding.tvName.text = entry.item.name
            binding.layoutInUse.isVisible = entry.isInUse
            loadAsset(binding.ivPreview, entry.item.previewAssetPath)
            binding.root.tap { onItemClick(entry) }
        }
    }

    inner class IconPackViewHolder(
        private val binding: ItemThemeIconPackBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: ThemeGridEntry.IconPack) {
            binding.tvName.text = entry.item.name
            binding.layoutInUse.isVisible = entry.isInUse
            val iconMap = entry.item.iconAssets
            val previewPaths = PREVIEW_SLOTS.mapNotNull { iconMap[it] }
                .ifEmpty { iconMap.values.take(4) }
            val views = listOf(binding.ivIcon1, binding.ivIcon2, binding.ivIcon3, binding.ivIcon4)
            views.forEachIndexed { index, view ->
                loadAsset(view, previewPaths.getOrNull(index))
            }
            binding.root.tap { onItemClick(entry) }
        }
    }

    inner class WallpaperViewHolder(
        private val binding: ItemThemeWallpaperBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: ThemeGridEntry.Wallpaper) {
            binding.tvName.text = entry.item.name
            binding.layoutInUse.isVisible = entry.isInUse
            loadAsset(binding.ivPreview, entry.item.assetPath)
            binding.root.tap { onItemClick(entry) }
        }
    }

    inner class WidgetViewHolder(
        private val binding: ItemThemeWidgetBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: ThemeGridEntry.Widget) {
            val ctx = binding.root.context
            binding.tvName.text = entry.item.name
            val (sizeTextRes, ratio) = when (entry.item.size) {
                WidgetSize.SMALL -> R.string.theme_widget_size_small to "1:1"
                WidgetSize.MEDIUM -> R.string.theme_widget_size_medium to "2:1"
                WidgetSize.LARGE -> R.string.theme_widget_size_large to "1:1"
            }
            binding.tvSize.text = ctx.getString(sizeTextRes)
            val params = binding.ivWidgetPreview.layoutParams as? ConstraintLayout.LayoutParams
            if (params != null && params.dimensionRatio != ratio) {
                params.dimensionRatio = ratio
                binding.ivWidgetPreview.layoutParams = params
            }
            loadAsset(binding.ivWidgetPreview, entry.item.previewAssetPath)
            binding.root.tap { onItemClick(entry) }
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
        private const val TYPE_THEME = 0
        private const val TYPE_ICON_PACK = 1
        private const val TYPE_WALLPAPER = 2
        private const val TYPE_WIDGET = 3

        private val PREVIEW_SLOTS = listOf(
            IconSlot.PHONE,
            IconSlot.MAIL,
            IconSlot.PHOTOS,
            IconSlot.CAMERA
        )
    }
}
