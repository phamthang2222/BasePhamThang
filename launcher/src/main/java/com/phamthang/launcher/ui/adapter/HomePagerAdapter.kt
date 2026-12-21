package com.phamthang.launcher.ui.adapter

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherLibraryPageBinding
import com.phamthang.launcher.databinding.ItemLauncherPageBinding
import com.phamthang.launcher.glass.GlassView
import com.phamthang.launcher.model.GridSize
import com.phamthang.launcher.ui.LauncherHost
import com.phamthang.launcher.ui.HomePage
import com.phamthang.launcher.ui.widget.CellLayout

/**
 * Adapter cho ViewPager2: các trang Home (lưới theo [GridSize] người dùng chọn), một trang trống tạm khi đang kéo icon,
 * và trang cuối là Thư viện ứng dụng.
 */
class HomePagerAdapter(
    private val host: LauncherHost,
    private val cellBinder: HomeCellBinder,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var pages: List<HomePage> = emptyList()
    private var grid: GridSize = GridSize.DEFAULT
    private var libraryQuery: String = ""
    private val attachedPages = mutableSetOf<PageHolder>()

    /** Khoảng trống dưới đáy mỗi trang Home để icon không nằm dưới Dock (Dock nằm đè lên trang). */
    private var pageBottomInset: Int = 0

    /** Trang trống ở cuối để thả icon sang trang mới khi đang kéo. */
    var hasTrailingEmptyPage: Boolean = false
        private set

    /** Số trang Home đang hiện (kể cả trang trống tạm). */
    val homePageCount: Int get() = pages.size + if (hasTrailingEmptyPage) 1 else 0

    @SuppressLint("NotifyDataSetChanged")
    fun submit(newPages: List<HomePage>, newGrid: GridSize, trailingEmptyPage: Boolean = false) {
        val sameCount = newPages.size == pages.size && trailingEmptyPage == hasTrailingEmptyPage
        pages = newPages
        grid = newGrid
        hasTrailingEmptyPage = trailingEmptyPage
        if (sameCount) {
            // Gắn lại ngay trên view đang có để icon không bị tạo lại (giữ được icon đang kéo).
            notifyItemRangeChanged(0, homePageCount, PAYLOAD_REBIND)
            notifyItemChanged(homePageCount, PAYLOAD_REBIND)
        } else {
            notifyDataSetChanged()
        }
    }

    fun setPageBottomInset(inset: Int) {
        if (inset == pageBottomInset) return
        pageBottomInset = inset
        attachedPages.forEach { it.applyBottomInset() }
    }

    fun setTrailingEmptyPage(show: Boolean) {
        if (show == hasTrailingEmptyPage) return
        hasTrailingEmptyPage = show
        if (show) notifyItemInserted(pages.size) else notifyItemRemoved(pages.size)
    }

    /** Lưới của trang [index] nếu trang đó đang được hiển thị (trang hiện tại hoặc kề bên). */
    fun cellLayoutFor(index: Int): CellLayout? =
        attachedPages.firstOrNull { it.bindingAdapterPosition == index }?.cellLayout

    fun forEachAttachedPage(action: (index: Int, cellLayout: CellLayout) -> Unit) {
        attachedPages.forEach { holder ->
            val index = holder.bindingAdapterPosition
            if (index != RecyclerView.NO_POSITION) action(index, holder.cellLayout)
        }
    }

    override fun getItemCount(): Int = homePageCount + 1

    override fun getItemViewType(position: Int): Int =
        if (position < homePageCount) TYPE_PAGE else TYPE_LIBRARY

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_PAGE) {
            PageHolder(ItemLauncherPageBinding.inflate(inflater, parent, false))
        } else {
            LibraryHolder(ItemLauncherLibraryPageBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is PageHolder -> holder.bind(pages.getOrNull(position) ?: EMPTY_PAGE)
            is LibraryHolder -> holder.bind()
        }
    }

    override fun onViewAttachedToWindow(holder: RecyclerView.ViewHolder) {
        super.onViewAttachedToWindow(holder)
        if (holder is PageHolder) {
            attachedPages.add(holder)
            holder.applyBottomInset()
        }
    }

    override fun onViewDetachedFromWindow(holder: RecyclerView.ViewHolder) {
        super.onViewDetachedFromWindow(holder)
        if (holder is PageHolder) attachedPages.remove(holder)
    }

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

        fun applyBottomInset() {
            if (cellLayout.paddingBottom == pageBottomInset) return
            cellLayout.setPadding(cellLayout.paddingLeft, cellLayout.paddingTop, cellLayout.paddingRight, pageBottomInset)
        }
    }

    inner class LibraryHolder(private val binding: ItemLauncherLibraryPageBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val libraryAdapter = LibraryAdapter(host)

        init {
            // Box kính tính vị trí đứng yên tới trang này (xem GlassView.restingBackdrop):
            // khi vuốt giữa Home và Thư viện, kính không phải vẽ lại ở mỗi khung hình.
            binding.root.setTag(R.id.launcher_glass_frame, true)
            // Cuộn danh sách thì box đổi chỗ trên màn hình: vẽ lại để phần nền mờ khớp vị trí mới
            // (chỉ là vẽ một mảnh ảnh nhỏ đã mờ sẵn cho mỗi box đang hiện, không blur lại).
            binding.rvLibrary.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    if (dx != 0 || dy != 0) GlassView.invalidateAll(recyclerView)
                }
            })
            val layoutManager = GridLayoutManager(binding.root.context, LibraryAdapter.SPAN_COUNT)
            layoutManager.spanSizeLookup = libraryAdapter.spanSizeLookup
            binding.rvLibrary.layoutManager = layoutManager
            binding.rvLibrary.adapter = libraryAdapter
            binding.edtLibrarySearch.doAfterTextChanged { text ->
                val query = text?.toString().orEmpty()
                if (query != libraryQuery) {
                    libraryQuery = query
                    libraryAdapter.submit(host.buildLibraryItems(query))
                    binding.rvLibrary.scrollToPosition(0)
                }
            }
        }

        fun bind() {
            if (binding.edtLibrarySearch.text?.toString().orEmpty() != libraryQuery) {
                binding.edtLibrarySearch.setText(libraryQuery)
            }
            libraryAdapter.submit(host.buildLibraryItems(libraryQuery))
        }
    }

    private companion object {
        const val TYPE_PAGE = 0
        const val TYPE_LIBRARY = 1
        const val PAYLOAD_REBIND = "rebind"
        val EMPTY_PAGE = HomePage(emptyList(), emptyList())
    }
}
