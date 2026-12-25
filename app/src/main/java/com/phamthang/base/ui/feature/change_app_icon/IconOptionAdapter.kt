package com.phamthang.base.ui.feature.change_app_icon

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.databinding.ItemAppIconOptionBinding
import com.phamthang.base.common.extension.tap
import com.phamthang.base.ui.feature.theme.loadThemeImage

data class IconOptionRow(val option: IconOption, val isSelected: Boolean)

/** Lưới icon để chọn; ô đang chọn có viền và dấu tích. */
class IconOptionAdapter(
    private val onClick: (IconOption) -> Unit,
) : ListAdapter<IconOptionRow, IconOptionAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemAppIconOptionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    /** Chỉ đổi trạng thái chọn thì không tải lại ảnh, tránh nháy. */
    override fun onBindViewHolder(holder: Holder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isEmpty()) holder.bind(getItem(position)) else holder.bindSelection(getItem(position))
    }

    inner class Holder(private val binding: ItemAppIconOptionBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(row: IconOptionRow) {
            when (val option = row.option) {
                is IconOption.Default -> {
                    Glide.with(binding.ivIcon).clear(binding.ivIcon)
                    binding.ivIcon.setImageBitmap(option.icon)
                    binding.root.contentDescription =
                        binding.root.context.getString(R.string.change_app_icon_default)
                }

                is IconOption.Themed -> {
                    binding.ivIcon.loadThemeImage(option.choice.url, option.choice.version)
                    binding.root.contentDescription = option.choice.slot.displayName
                }
            }
            bindSelection(row)
        }

        fun bindSelection(row: IconOptionRow) {
            binding.root.isSelected = row.isSelected
            binding.ivSelected.isVisible = row.isSelected
            binding.root.tap { onClick(row.option) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<IconOptionRow>() {
        override fun areItemsTheSame(oldItem: IconOptionRow, newItem: IconOptionRow): Boolean =
            oldItem.option == newItem.option

        override fun areContentsTheSame(oldItem: IconOptionRow, newItem: IconOptionRow): Boolean =
            oldItem == newItem

        override fun getChangePayload(oldItem: IconOptionRow, newItem: IconOptionRow): Any = Unit
    }
}
