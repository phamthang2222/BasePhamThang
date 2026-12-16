package com.phamthang.launcher.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.launcher.databinding.ItemLauncherAppBinding
import com.phamthang.launcher.databinding.ItemLauncherLibraryHeaderBinding
import com.phamthang.launcher.ui.LauncherHost
import com.phamthang.launcher.ui.LibraryItem

/** Thư viện ứng dụng: tiêu đề nhóm + lưới icon. */
class LibraryAdapter(
    private val host: LauncherHost,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = mutableListOf<LibraryItem>()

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
        old is LibraryItem.Header && new is LibraryItem.Header -> old.title == new.title
        old is LibraryItem.App && new is LibraryItem.App -> old.app.key == new.app.key
        else -> false
    }

    fun isHeader(position: Int): Boolean = items.getOrNull(position) is LibraryItem.Header

    override fun getItemCount(): Int = items.size

    override fun getItemViewType(position: Int): Int =
        if (items[position] is LibraryItem.Header) TYPE_HEADER else TYPE_APP

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(ItemLauncherLibraryHeaderBinding.inflate(inflater, parent, false))
        } else {
            AppHolder(ItemLauncherAppBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is LibraryItem.Header -> (holder as HeaderHolder).binding.tvHeader.text = item.title
            is LibraryItem.App -> (holder as AppHolder).bind(item)
        }
    }

    class HeaderHolder(val binding: ItemLauncherLibraryHeaderBinding) : RecyclerView.ViewHolder(binding.root)

    inner class AppHolder(private val binding: ItemLauncherAppBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: LibraryItem.App) {
            val app = item.app
            binding.tvLabel.text = app.label
            binding.root.contentDescription = app.label
            host.bindIcon(binding.ivIcon, app)
            binding.root.setOnClickListener { host.onAppClick(app, binding.ivIcon) }
            binding.root.setOnLongClickListener {
                host.onAppLongClick(app, binding.ivIcon)
                true
            }
        }
    }

    private companion object {
        const val TYPE_HEADER = 0
        const val TYPE_APP = 1
    }
}
