package com.phamthang.base.ui.feature.launcher.adapter

import android.annotation.SuppressLint
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.R
import com.phamthang.base.databinding.ItemLauncherLibraryPageBinding
import com.phamthang.base.databinding.ItemLauncherPageBinding
import com.phamthang.base.model.HomeLayout
import com.phamthang.base.model.LauncherApp
import com.phamthang.base.ui.feature.launcher.LauncherHost
import kotlin.math.abs

/**
 * Adapter cho ViewPager2: các trang Home (lưới 4x6) và trang cuối là Thư viện ứng dụng.
 */
class HomePagerAdapter(
    private val host: LauncherHost,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var pages: List<List<LauncherApp>> = emptyList()
    private var libraryQuery: String = ""

    /** Chiều cao mỗi hàng icon, tính từ chiều cao ViewPager2 / số hàng. */
    var cellHeight: Int = 0

    @SuppressLint("NotifyDataSetChanged")
    fun submit(newPages: List<List<LauncherApp>>) {
        pages = newPages
        notifyDataSetChanged()
    }

    val homePageCount: Int get() = pages.size

    override fun getItemCount(): Int = pages.size + 1

    override fun getItemViewType(position: Int): Int =
        if (position < pages.size) TYPE_PAGE else TYPE_LIBRARY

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
            is PageHolder -> holder.bind(position, pages[position])
            is LibraryHolder -> holder.bind()
        }
    }

    inner class PageHolder(binding: ItemLauncherPageBinding) : RecyclerView.ViewHolder(binding.root) {
        private val recyclerView = binding.rvPage
        private val appAdapter = AppIconAdapter(host)
        private var pageIndex = 0

        private val touchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT, 0
        ) {
            override fun isLongPressDragEnabled(): Boolean = host.isEditMode

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder,
            ): Boolean {
                appAdapter.moveItem(viewHolder.bindingAdapterPosition, target.bindingAdapterPosition)
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) = Unit

            override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(viewHolder, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder != null) {
                    host.onDragStateChanged(true)
                    viewHolder.itemView.animate().scaleX(DRAG_SCALE).scaleY(DRAG_SCALE).setDuration(120).start()
                }
            }

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                viewHolder.itemView.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                host.onDragStateChanged(false)
                host.onPageReordered(pageIndex, appAdapter.currentKeys())
            }
        })

        init {
            recyclerView.layoutManager = object : GridLayoutManager(recyclerView.context, HomeLayout.COLUMNS) {
                override fun canScrollVertically(): Boolean = false
            }
            recyclerView.adapter = appAdapter
            recyclerView.itemAnimator = null
            touchHelper.attachToRecyclerView(recyclerView)
            attachPageGestures(recyclerView)
        }

        fun bind(index: Int, apps: List<LauncherApp>) {
            pageIndex = index
            appAdapter.cellHeight = cellHeight
            appAdapter.submit(apps)
        }
    }

    inner class LibraryHolder(private val binding: ItemLauncherLibraryPageBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val libraryAdapter = LibraryAdapter(host)

        init {
            val layoutManager = GridLayoutManager(binding.root.context, HomeLayout.COLUMNS)
            layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int =
                    if (libraryAdapter.isHeader(position)) HomeLayout.COLUMNS else 1
            }
            binding.rvLibrary.layoutManager = layoutManager
            binding.rvLibrary.adapter = libraryAdapter
            binding.edtLibrarySearch.doAfterTextChanged { text ->
                val query = text?.toString().orEmpty()
                if (query != libraryQuery) {
                    libraryQuery = query
                    libraryAdapter.submit(host.buildLibraryItems(query))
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

    /** Nhấn giữ vào chỗ trống để vào chế độ sửa, vuốt xuống để mở tìm kiếm. */
    private fun attachPageGestures(recyclerView: RecyclerView) {
        val threshold = recyclerView.resources.getDimensionPixelSize(R.dimen.launcher_swipe_down_threshold)
        val detector = GestureDetector(recyclerView.context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onLongPress(e: MotionEvent) {
                if (recyclerView.findChildViewUnder(e.x, e.y) == null) host.onEmptyAreaLongPress()
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val start = e1 ?: return false
                val dy = e2.y - start.y
                val dx = e2.x - start.x
                if (!host.isEditMode && dy > threshold && abs(dy) > abs(dx) * 1.5f && velocityY > 0) {
                    host.onSwipeDown()
                    return true
                }
                return false
            }
        })
        recyclerView.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                detector.onTouchEvent(e)
                return false
            }
        })
    }

    private companion object {
        const val TYPE_PAGE = 0
        const val TYPE_LIBRARY = 1
        const val DRAG_SCALE = 1.15f
    }
}
