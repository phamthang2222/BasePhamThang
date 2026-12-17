package com.phamthang.launcher.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherAppBinding
import com.phamthang.launcher.databinding.ItemLauncherLibraryBoxBinding
import com.phamthang.launcher.ui.LauncherHost
import com.phamthang.launcher.ui.LibraryItem

/**
 * Thư viện ứng dụng kiểu iOS: mỗi nhóm là một box kính (2 box mỗi hàng).
 * Khi đang tìm kiếm thì hiện danh sách app phẳng, 4 cột.
 *
 * Dùng với [GridLayoutManager] có [SPAN_COUNT] cột và [spanSizeLookup].
 */
class LibraryAdapter(
    private val host: LauncherHost,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = mutableListOf<LibraryItem>()

    val spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
        override fun getSpanSize(position: Int): Int =
            if (items.getOrNull(position) is LibraryItem.Box) SPAN_COUNT / BOX_COLUMNS else 1
    }

    /** Chỉ cập nhật phần thay đổi (DiffUtil) để gõ tìm kiếm hay đổi bố cục không vẽ lại toàn bộ lưới. */
    fun submit(newItems: List<LibraryItem>) {
        if (newItems == items) return
        val old = items.toList()
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = old.size
            override fun getNewListSize(): Int = newItems.size
            override fun areItemsTheSame(oldPosition: Int, newPosition: Int): Boolean =
                sameItem(old[oldPosition], newItems[newPosition])
            override fun areContentsTheSame(oldPosition: Int, newPosition: Int): Boolean =
                old[oldPosition] == newItems[newPosition]
        })
        items.clear()
        items.addAll(newItems)
        diff.dispatchUpdatesTo(this)
    }

    private fun sameItem(old: LibraryItem, new: LibraryItem): Boolean = when {
        old is LibraryItem.Box && new is LibraryItem.Box -> old.id == new.id
        old is LibraryItem.App && new is LibraryItem.App -> old.app.key == new.app.key
        else -> false
    }

    override fun getItemCount(): Int = items.size

    override fun getItemViewType(position: Int): Int =
        if (items[position] is LibraryItem.Box) TYPE_BOX else TYPE_APP

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_BOX) {
            BoxHolder(ItemLauncherLibraryBoxBinding.inflate(inflater, parent, false))
        } else {
            AppHolder(ItemLauncherAppBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is LibraryItem.Box -> (holder as BoxHolder).bind(item)
            is LibraryItem.App -> (holder as AppHolder).bind(item)
        }
    }

    inner class BoxHolder(private val binding: ItemLauncherLibraryBoxBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val bigIcons = listOf(binding.ivApp0, binding.ivApp1, binding.ivApp2, binding.ivApp3)
        private val miniIcons = listOf(binding.ivMini0, binding.ivMini1, binding.ivMini2, binding.ivMini3)

        fun bind(box: LibraryItem.Box) {
            val apps = box.apps
            binding.tvBoxTitle.text = box.title
            binding.boxGlass.contentDescription = box.title

            // Nhóm có hơn 4 app: ô thứ 4 là cụm icon nhỏ của các app còn lại.
            val useCluster = apps.size > BIG_SLOTS
            val bigCount = if (useCluster) BIG_SLOTS - 1 else BIG_SLOTS
            bigIcons.forEachIndexed { index, imageView ->
                val app = apps.getOrNull(index)
                if (index < bigCount && app != null) {
                    imageView.visibility = View.VISIBLE
                    imageView.contentDescription = app.label
                    host.bindIcon(imageView, app)
                    imageView.setOnClickListener { host.onAppClick(app, imageView) }
                    imageView.setOnLongClickListener {
                        host.onAppLongClick(app, imageView)
                        true
                    }
                } else {
                    clear(imageView, if (index == BIG_SLOTS - 1 && useCluster) View.GONE else View.INVISIBLE)
                }
            }

            binding.miniCluster.visibility = if (useCluster) View.VISIBLE else View.GONE
            miniIcons.forEachIndexed { index, imageView ->
                val app = if (useCluster) apps.getOrNull(bigCount + index) else null
                if (app != null) {
                    imageView.visibility = View.VISIBLE
                    host.bindIcon(imageView, app)
                } else {
                    clear(imageView, View.INVISIBLE)
                }
            }

            val openFolder = View.OnClickListener { host.onLibraryBoxClick(box, binding.boxGlass) }
            binding.boxGlass.setOnClickListener(openFolder)
            binding.miniCluster.setOnClickListener(openFolder)
            binding.tvBoxTitle.setOnClickListener(openFolder)
        }

        private fun clear(imageView: ImageView, visibility: Int) {
            imageView.setTag(R.id.launcher_icon_key, null)
            imageView.setImageDrawable(null)
            imageView.setOnClickListener(null)
            imageView.setOnLongClickListener(null)
            imageView.isClickable = false
            imageView.isLongClickable = false
            imageView.visibility = visibility
        }
    }

    inner class AppHolder(private val binding: ItemLauncherAppBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: LibraryItem.App) {
            val app = item.app
            binding.tvLabel.text = app.label
            binding.tvLabel.setCompoundDrawablesRelativeWithIntrinsicBounds(
                if (host.isNewApp(app.key)) R.drawable.bg_launcher_new_dot else 0, 0, 0, 0,
            )
            binding.root.contentDescription = app.label
            host.bindIcon(binding.ivIcon, app)
            binding.root.setOnClickListener { host.onAppClick(app, binding.ivIcon) }
            binding.root.setOnLongClickListener {
                host.onAppLongClick(app, binding.ivIcon)
                true
            }
        }
    }

    companion object {
        /** Lưới 4 cột: box chiếm 2 cột, app trong kết quả tìm kiếm chiếm 1 cột. */
        const val SPAN_COUNT = 4
        private const val BOX_COLUMNS = 2
        private const val BIG_SLOTS = 4
        private const val TYPE_BOX = 0
        private const val TYPE_APP = 1
    }
}
