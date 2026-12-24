package com.phamthang.launcher.presentation.home.library

import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.launcher.databinding.ItemLauncherLibraryPageBinding
import com.phamthang.launcher.domain.logic.LibrarySearchIndex
import com.phamthang.launcher.presentation.home.contract.LauncherHost

/**
 * Trạng thái tìm kiếm của Thư viện. Adapter giữ đối tượng này thay vì để trong holder,
 * để không mất chữ đang gõ khi trang Thư viện được gắn lại hoặc tạo lại.
 */
internal class LibrarySearchState {
    var isActive = false
    var query = ""

    fun reset() {
        isActive = false
        query = ""
    }
}

/**
 * Trang Thư viện ứng dụng (trang cuối của màn Home), có hai chế độ:
 * - Bình thường: viên kính tìm kiếm và các box nhóm app.
 * - Tìm kiếm: ô nhập, nút Huỷ và danh sách app A–Z.
 */
internal class LibraryPageHolder(
    private val binding: ItemLauncherLibraryPageBinding,
    private val host: LauncherHost,
    private val search: LibrarySearchState,
    onCancelSearch: () -> Unit,
) : RecyclerView.ViewHolder(binding.root) {

    private val boxAdapter = LibraryAdapter(host)
    private val searchAdapter = LibrarySearchAdapter(host)
    private val inputMethodManager: InputMethodManager? =
        binding.root.context.getSystemService(InputMethodManager::class.java)

    init {
        setupBoxes()
        setupSearch(onCancelSearch)
    }

    /** Vẽ lại các box theo dữ liệu mới, giữ nguyên chế độ tìm kiếm đang mở. */
    fun bind() {
        boxAdapter.submit(host.buildLibraryBoxes())
        applySearchMode()
    }

    /** Đổi giao diện theo [LibrarySearchState.isActive]: viên kính + box, hoặc ô nhập + danh sách A–Z. */
    fun applySearchMode() {
        val searching = search.isActive
        binding.librarySearchPill.isVisible = !searching
        binding.librarySearchRow.isVisible = searching
        // Dùng INVISIBLE để danh sách box giữ nguyên kích thước và vị trí cuộn.
        binding.rvLibrary.visibility = if (searching) View.INVISIBLE else View.VISIBLE
        binding.librarySearchPanel.isVisible = searching
        if (binding.edtLibrarySearch.text?.toString().orEmpty() != search.query) {
            binding.edtLibrarySearch.setText(search.query)
        }
        if (searching) {
            showResults()
        } else {
            binding.edtLibrarySearch.clearFocus()
            hideKeyboard()
            searchAdapter.submit(emptyList())
        }
    }

    /** Danh sách box, mỗi hàng hai box. */
    private fun setupBoxes() {
        val layoutManager = GridLayoutManager(binding.root.context, LibraryAdapter.SPAN_COUNT)
        layoutManager.spanSizeLookup = boxAdapter.spanSizeLookup
        binding.rvLibrary.layoutManager = layoutManager
        binding.rvLibrary.adapter = boxAdapter
    }

    /** Ô nhập, nút Huỷ và danh sách kết quả. */
    private fun setupSearch(onCancelSearch: () -> Unit) {
        binding.rvLibrarySearch.layoutManager = LinearLayoutManager(binding.root.context)
        binding.rvLibrarySearch.adapter = searchAdapter
        // Cuộn danh sách thì ẩn bàn phím để thấy hết danh sách (giống iOS).
        binding.rvLibrarySearch.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) hideKeyboard()
            }
        })
        binding.librarySearchPill.setOnClickListener {
            search.isActive = true
            applySearchMode()
            binding.edtLibrarySearch.requestFocus()
            inputMethodManager?.showSoftInput(binding.edtLibrarySearch, 0)
        }
        binding.btnLibrarySearchCancel.setOnClickListener { onCancelSearch() }
        binding.edtLibrarySearch.doAfterTextChanged { text ->
            val query = text?.toString().orEmpty()
            if (search.isActive && query != search.query) {
                search.query = query
                showResults()
                binding.rvLibrarySearch.scrollToPosition(0)
            }
        }
    }

    /** Danh sách A–Z theo chữ đang gõ; chưa gõ gì thì hiện mọi app. */
    private fun showResults() {
        searchAdapter.submit(LibrarySearchIndex.build(host.searchLibraryApps(search.query), { it.label }))
    }

    private fun hideKeyboard() {
        inputMethodManager?.hideSoftInputFromWindow(binding.edtLibrarySearch.windowToken, 0)
    }
}
