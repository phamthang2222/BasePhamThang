package com.phamthang.launcher.presentation.home.library

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.launcher.databinding.ItemLauncherSearchAppBinding
import com.phamthang.launcher.databinding.ItemLauncherSearchHeaderBinding
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.presentation.home.contract.LauncherHost
import com.phamthang.launcher.domain.logic.SearchRow

/**
 * Danh sách tìm kiếm A–Z của Thư viện (Figma "App Library / Search"):
 * tiêu đề chữ cái + dòng app (icon 42dp, tên, vạch ngăn). Chạm để mở app, nhấn giữ để hiện menu.
 */
internal class LibrarySearchAdapter(private val host: LauncherHost) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var rows: List<SearchRow<LauncherApp>> = emptyList()

    /** Chỉ cập nhật phần thay đổi để gõ tìm kiếm không vẽ lại cả danh sách. */
    fun submit(newRows: List<SearchRow<LauncherApp>>) {
        if (newRows == rows) return
        val old = rows
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = old.size
            override fun getNewListSize(): Int = newRows.size
            override fun areItemsTheSame(oldPosition: Int, newPosition: Int): Boolean {
                val a = old[oldPosition]
                val b = newRows[newPosition]
                return when {
                    a is SearchRow.Header && b is SearchRow.Header -> a.letter == b.letter
                    a is SearchRow.Item && b is SearchRow.Item -> a.value.key == b.value.key
                    else -> false
                }
            }
            override fun areContentsTheSame(oldPosition: Int, newPosition: Int): Boolean =
                old[oldPosition] == newRows[newPosition]
        })
        rows = newRows
        diff.dispatchUpdatesTo(this)
    }

    override fun getItemCount(): Int = rows.size

    override fun getItemViewType(position: Int): Int =
        if (rows[position] is SearchRow.Header) TYPE_HEADER else TYPE_APP

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(ItemLauncherSearchHeaderBinding.inflate(inflater, parent, false))
        } else {
            AppHolder(ItemLauncherSearchAppBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is SearchRow.Header -> (holder as HeaderHolder).bind(row.letter)
            is SearchRow.Item -> (holder as AppHolder).bind(row.value)
        }
    }

    /** Dòng tiêu đề chữ cái (A, B, C...). */
    class HeaderHolder(private val binding: ItemLauncherSearchHeaderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(letter: String) {
            binding.tvSearchLetter.text = letter
        }
    }

    /** Dòng app: icon và tên. */
    inner class AppHolder(private val binding: ItemLauncherSearchAppBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(app: LauncherApp) {
            binding.tvLabel.text = app.label
            binding.searchAppRow.contentDescription = app.label
            host.bindIcon(binding.ivIcon, app)
            binding.searchAppRow.setOnClickListener { host.onAppClick(app, binding.ivIcon) }
            binding.searchAppRow.setOnLongClickListener {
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
