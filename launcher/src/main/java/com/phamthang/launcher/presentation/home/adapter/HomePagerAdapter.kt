package com.phamthang.launcher.presentation.home.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherLibraryPageBinding
import com.phamthang.launcher.databinding.ItemLauncherPageBinding
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.presentation.home.contract.LauncherHost
import com.phamthang.launcher.presentation.home.state.HomePage
import com.phamthang.launcher.presentation.home.library.LibraryPageHolder
import com.phamthang.launcher.presentation.home.library.LibrarySearchState
import com.phamthang.launcher.presentation.home.widget.CellLayout

/**
 * Adapter cho ViewPager2: các trang Home (lưới theo [GridSize] người dùng chọn), một trang trống tạm khi đang kéo icon,
 * và trang cuối là Thư viện ứng dụng.
 */
internal class HomePagerAdapter(
    private val host: LauncherHost,
    private val cellBinder: HomeCellBinder,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var pages: List<HomePage> = emptyList()
    private var grid: GridSize = GridSize.DEFAULT
    private val librarySearch = LibrarySearchState()
    private var libraryHolder: LibraryPageHolder? = null

    /** Các trang Home đang gắn trên màn hình: trang hiện tại và trang kề bên. */
    private val attachedPages = mutableSetOf<PageHolder>()

    /** Khoảng trống dưới đáy mỗi trang Home để icon không nằm dưới Dock (Dock nằm đè lên trang). */
    private var pageBottomInset: Int = 0

    /** Trang trống ở cuối để thả icon sang trang mới khi đang kéo. */
    var hasTrailingEmptyPage: Boolean = false
        private set

    /** Số trang Home đang hiện (kể cả trang trống tạm). */
    val homePageCount: Int get() = pages.size + if (hasTrailingEmptyPage) 1 else 0

    /** Thoát chế độ tìm kiếm của Thư viện; trả về false nếu đang không tìm kiếm. */
    fun exitLibrarySearch(): Boolean {
        if (!librarySearch.isActive) return false
        librarySearch.reset()
        libraryHolder?.applySearchMode()
        return true
    }

    /** Nhận nội dung mới cho mọi trang. Chỉ thêm/bớt trang thay đổi và gắn lại trực tiếp trên view cũ để không nháy icon. */
    fun submit(newPages: List<HomePage>, newGrid: GridSize, trailingEmptyPage: Boolean = false) {
        val oldHomeCount = homePageCount
        pages = newPages
        grid = newGrid
        hasTrailingEmptyPage = trailingEmptyPage
        val newHomeCount = homePageCount
        when {
            oldHomeCount == 0 && newHomeCount > 0 -> {
                notifyDataSetChanged()
                return
            }
            newHomeCount > oldHomeCount -> notifyItemRangeInserted(oldHomeCount, newHomeCount - oldHomeCount)
            newHomeCount < oldHomeCount -> notifyItemRangeRemoved(newHomeCount, oldHomeCount - newHomeCount)
        }
        attachedPages.toList().forEach { holder ->
            val pos = holder.bindingAdapterPosition
            if (pos in 0 until newHomeCount) {
                holder.bind(pages.getOrNull(pos) ?: EMPTY_PAGE)
            }
        }
        libraryHolder?.bind()
    }

    /** Chừa đáy trang bằng chiều cao Dock ([inset], px). */
    fun setPageBottomInset(inset: Int) {
        if (inset == pageBottomInset) return
        pageBottomInset = inset
        attachedPages.forEach { it.applyBottomInset() }
    }

    /** Thêm hoặc bỏ trang trống ở cuối; bật khi bắt đầu kéo icon. */
    fun setTrailingEmptyPage(show: Boolean) {
        if (show == hasTrailingEmptyPage) return
        hasTrailingEmptyPage = show
        if (show) notifyItemInserted(pages.size) else notifyItemRemoved(pages.size)
    }

    /** Lưới của trang [index] nếu trang đó đang được hiển thị (trang hiện tại hoặc kề bên). */
    fun cellLayoutFor(index: Int): CellLayout? =
        attachedPages.firstOrNull { it.bindingAdapterPosition == index }?.cellLayout

    /** Chạy [action] cho lưới của từng trang Home đang gắn trên màn hình. */
    fun forEachAttachedPage(action: (index: Int, cellLayout: CellLayout) -> Unit) {
        attachedPages.forEach { holder ->
            val index = holder.bindingAdapterPosition
            if (index != RecyclerView.NO_POSITION) action(index, holder.cellLayout)
        }
    }

    /** Các trang Home cộng thêm trang Thư viện ở cuối. */
    override fun getItemCount(): Int = homePageCount + 1

    override fun getItemViewType(position: Int): Int =
        if (position < homePageCount) TYPE_PAGE else TYPE_LIBRARY

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_PAGE) {
            PageHolder(ItemLauncherPageBinding.inflate(inflater, parent, false))
        } else {
            val binding = ItemLauncherLibraryPageBinding.inflate(inflater, parent, false)
            LibraryPageHolder(binding, host, librarySearch, onCancelSearch = ::exitLibrarySearch)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is PageHolder -> holder.bind(pages.getOrNull(position) ?: EMPTY_PAGE)
            is LibraryPageHolder -> {
                libraryHolder = holder
                holder.bind()
            }
        }
    }

    override fun onViewAttachedToWindow(holder: RecyclerView.ViewHolder) {
        super.onViewAttachedToWindow(holder)
        if (holder is PageHolder) {
            attachedPages.add(holder)
            holder.applyBottomInset()
            val pos = holder.bindingAdapterPosition
            if (pos in 0 until homePageCount) {
                holder.bind(pages.getOrNull(pos) ?: EMPTY_PAGE)
            }
        }
    }

    override fun onViewDetachedFromWindow(holder: RecyclerView.ViewHolder) {
        super.onViewDetachedFromWindow(holder)
        if (holder is PageHolder) {
            attachedPages.remove(holder)
            HomeCellBinder.stopAllJiggle(holder.cellLayout)
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        if (holder is PageHolder) {
            HomeCellBinder.stopAllJiggle(holder.cellLayout)
        }
    }

    /** Một trang Home: chỉ gồm một [CellLayout], icon và widget do [HomeCellBinder] đặt vào. */
    inner class PageHolder(binding: ItemLauncherPageBinding) : RecyclerView.ViewHolder(binding.root) {
        val cellLayout: CellLayout = binding.root.apply {
            // Widget kính trên trang tính vị trí đứng yên tới đây (xem GlassView.restingBackdrop).
            setTag(R.id.launcher_glass_frame, true)
        }

        fun bind(page: HomePage) {
            applyBottomInset()
            if (cellLayout.columns != grid.columns || cellLayout.rows != grid.rows) {
                cellLayout.configure(grid.columns, grid.rows)
            }
            cellBinder.bindPage(cellLayout, page)
        }

        /** Cập nhật phần đáy chừa cho Dock. */
        fun applyBottomInset() {
            if (cellLayout.paddingBottom == pageBottomInset) return
            cellLayout.setPadding(cellLayout.paddingLeft, cellLayout.paddingTop, cellLayout.paddingRight, pageBottomInset)
        }
    }

    private companion object {
        const val TYPE_PAGE = 0
        const val TYPE_LIBRARY = 1
        val EMPTY_PAGE = HomePage(emptyList(), emptyList())
    }
}
