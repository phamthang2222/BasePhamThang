package com.phamthang.launcher.presentation.home.library

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.launcher.databinding.ItemLauncherFolderAppBinding
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.presentation.home.contract.LauncherHost

/** Lưới app trong folder Thư viện: icon + tên theo kích thước Figma, chạm để mở, nhấn giữ để hiện menu. */
internal class LibraryFolderAdapter(private val host: LauncherHost) :
    RecyclerView.Adapter<LibraryFolderAdapter.FolderAppHolder>() {

    private var items: List<LauncherApp> = emptyList()

    /** Đổi sang danh sách app của box vừa mở. */
    fun submit(apps: List<LauncherApp>) {
        if (apps == items) return
        items = apps.toList()
        @Suppress("NotifyDataSetChanged") // Mỗi lần mở folder là một danh sách mới hoàn toàn.
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FolderAppHolder =
        FolderAppHolder(ItemLauncherFolderAppBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: FolderAppHolder, position: Int) = holder.bind(items[position])

    /** Một app trong folder. */
    inner class FolderAppHolder(private val binding: ItemLauncherFolderAppBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(app: LauncherApp) {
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

    companion object {
        /** Figma: lưới 3 cột. */
        const val COLUMNS = 3
    }
}
