package com.phamthang.launcher.presentation.home.library

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherLibraryBoxBinding
import com.phamthang.launcher.presentation.home.contract.LauncherHost
import com.phamthang.launcher.presentation.home.contract.LibraryBox

/**
 * Thư viện ứng dụng kiểu iOS: mỗi nhóm là một box kính (2 box mỗi hàng).
 * Tìm kiếm dùng danh sách A–Z riêng (LibrarySearchAdapter).
 *
 * Dùng với [GridLayoutManager] có [SPAN_COUNT] cột và [spanSizeLookup].
 */
internal class LibraryAdapter(
    private val host: LauncherHost,
) : RecyclerView.Adapter<LibraryAdapter.BoxHolder>() {

    private val items = mutableListOf<LibraryBox>()

    /** Mỗi box chiếm nửa chiều rộng Thư viện. */
    val spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
        override fun getSpanSize(position: Int): Int = SPAN_COUNT / BOX_COLUMNS
    }

    /** Chỉ cập nhật phần thay đổi (DiffUtil) để gõ tìm kiếm hay đổi bố cục không vẽ lại toàn bộ lưới. */
    fun submit(newItems: List<LibraryBox>) {
        if (newItems == items) return
        val old = items.toList()
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = old.size
            override fun getNewListSize(): Int = newItems.size
            override fun areItemsTheSame(oldPosition: Int, newPosition: Int): Boolean =
                old[oldPosition].id == newItems[newPosition].id
            override fun areContentsTheSame(oldPosition: Int, newPosition: Int): Boolean =
                old[oldPosition] == newItems[newPosition]
        })
        items.clear()
        items.addAll(newItems)
        diff.dispatchUpdatesTo(this)
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BoxHolder =
        BoxHolder(ItemLauncherLibraryBoxBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: BoxHolder, position: Int) = holder.bind(items[position])

    /** Một box: khung kính, các icon và tên nhóm. */
    inner class BoxHolder(private val binding: ItemLauncherLibraryBoxBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val bigIcons = listOf(binding.ivApp0, binding.ivApp1, binding.ivApp2, binding.ivApp3)
        private val miniIcons = listOf(binding.ivMini0, binding.ivMini1, binding.ivMini2, binding.ivMini3)

        /** Vẽ tối đa 4 icon lớn, hoặc 3 icon lớn và một cụm icon nhỏ nếu nhóm có hơn 4 app. */
        fun bind(box: LibraryBox) {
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

        /** Trả ô icon về trạng thái trống: không ảnh, không nhận chạm (view được dùng lại cho box khác). */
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

    companion object {
        /** Lưới 4 cột, mỗi box chiếm 2 cột. */
        const val SPAN_COUNT = 4
        private const val BOX_COLUMNS = 2
        private const val BIG_SLOTS = 4
    }
}
