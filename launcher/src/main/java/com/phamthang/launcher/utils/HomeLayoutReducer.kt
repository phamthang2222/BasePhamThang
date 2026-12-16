package com.phamthang.launcher.utils

import com.phamthang.launcher.model.HomeLayout
import com.phamthang.launcher.model.HomeLayout.Companion.DOCK_SIZE
import com.phamthang.launcher.model.HomeLayout.Companion.PAGE_SIZE

/**
 * Các phép biến đổi bố cục Home dạng hàm thuần (không phụ thuộc Android) để dễ unit test.
 * Mọi hàm trả về bố cục mới, không sửa bố cục cũ.
 */
object HomeLayoutReducer {

    /** Bố cục lần đầu: Dock lấy các app mặc định (gọi điện, tin nhắn, trình duyệt, camera), còn lại xếp theo tên. */
    fun createDefault(sortedKeys: List<String>, preferredDock: List<String>): HomeLayout {
        val installed = sortedKeys.toSet()
        val dock = preferredDock.filter { it in installed }.distinct().take(DOCK_SIZE)
        val rest = sortedKeys.filterNot { it in dock }
        return HomeLayout(pages = paginate(rest), dock = dock)
    }

    /** Đồng bộ bố cục với danh sách app đang cài: bỏ app đã gỡ, app mới cài thêm vào trang cuối (giống iOS). */
    fun reconcile(layout: HomeLayout, sortedKeys: List<String>): HomeLayout {
        val installed = sortedKeys.toSet()
        val dock = layout.dock.filter { it in installed }.distinct()
        val pages = layout.pages.map { page -> page.filter { it in installed } }
        val libraryOnly = layout.libraryOnly.intersect(installed)
        val known = pages.flatten().toSet() + dock + libraryOnly
        val newKeys = sortedKeys.filterNot { it in known }
        return HomeLayout(
            pages = normalize(appendToEnd(pages, newKeys)),
            dock = dock,
            libraryOnly = libraryOnly,
        )
    }

    /** Ghi thứ tự mới của một trang sau khi kéo thả. Bỏ qua nếu tập app không khớp. */
    fun replacePageOrder(layout: HomeLayout, pageIndex: Int, newOrder: List<String>): HomeLayout {
        val current = layout.pages.getOrNull(pageIndex) ?: return layout
        if (current.toSet() != newOrder.toSet() || current.size != newOrder.size) return layout
        val pages = layout.pages.toMutableList().also { it[pageIndex] = newOrder }
        return layout.copy(pages = pages)
    }

    /** Ghi thứ tự mới của Dock sau khi kéo thả. */
    fun replaceDockOrder(layout: HomeLayout, newOrder: List<String>): HomeLayout {
        if (layout.dock.toSet() != newOrder.toSet() || layout.dock.size != newOrder.size) return layout
        return layout.copy(dock = newOrder)
    }

    /** Chuyển app sang trang [targetPage]; nếu bằng số trang hiện có thì tạo trang mới. Trang đầy thì đẩy app cuối sang trang sau. */
    fun moveToPage(layout: HomeLayout, key: String, targetPage: Int): HomeLayout {
        val fromPage = layout.pageIndexOf(key)
        if (fromPage < 0 || targetPage < 0 || targetPage > layout.pages.size || targetPage == fromPage) return layout
        val pages = layout.pages.map { it.toMutableList() }.toMutableList()
        pages[fromPage].remove(key)
        if (targetPage == pages.size) pages.add(mutableListOf())
        // Giữ app vừa chuyển trên trang đích; nếu trang đầy thì app cuối cũ bị đẩy sang trang sau.
        val target = pages[targetPage]
        target.add(minOf(target.size, PAGE_SIZE - 1), key)
        return layout.copy(pages = normalize(pages))
    }

    /** Thêm app vào Dock. Trả về null nếu Dock đã đầy. */
    fun addToDock(layout: HomeLayout, key: String): HomeLayout? {
        if (key in layout.dock) return layout
        if (layout.dock.size >= DOCK_SIZE) return null
        return layout.copy(
            pages = normalize(layout.pages.map { page -> page.filterNot { it == key } }),
            dock = layout.dock + key,
            libraryOnly = layout.libraryOnly - key,
        )
    }

    /** Bỏ app khỏi Dock và đưa về cuối trang Home cuối cùng. */
    fun removeFromDock(layout: HomeLayout, key: String): HomeLayout {
        if (key !in layout.dock) return layout
        return layout.copy(
            pages = normalize(appendToEnd(layout.pages, listOf(key))),
            dock = layout.dock - key,
        )
    }

    /** "Xóa khỏi Màn hình chính": app vẫn còn trong Thư viện ứng dụng. */
    fun removeFromHome(layout: HomeLayout, key: String): HomeLayout = layout.copy(
        pages = normalize(layout.pages.map { page -> page.filterNot { it == key } }),
        dock = layout.dock - key,
        libraryOnly = layout.libraryOnly + key,
    )

    /** Đưa app từ Thư viện ứng dụng trở lại trang Home cuối. */
    fun addToHome(layout: HomeLayout, key: String): HomeLayout {
        if (key !in layout.libraryOnly) return layout
        return layout.copy(
            pages = normalize(appendToEnd(layout.pages, listOf(key))),
            libraryOnly = layout.libraryOnly - key,
        )
    }

    private fun paginate(keys: List<String>): List<List<String>> =
        keys.chunked(PAGE_SIZE).ifEmpty { listOf(emptyList()) }

    private fun appendToEnd(pages: List<List<String>>, keys: List<String>): List<List<String>> {
        if (keys.isEmpty()) return pages
        val result = pages.map { it.toMutableList() }.toMutableList()
        if (result.isEmpty()) result.add(mutableListOf())
        keys.forEach { key ->
            if (result.last().size >= PAGE_SIZE) result.add(mutableListOf())
            result.last().add(key)
        }
        return result
    }

    /** Dồn app thừa của trang đầy sang trang sau và bỏ trang trống (luôn giữ ít nhất 1 trang). */
    private fun normalize(pages: List<List<String>>): List<List<String>> {
        val result = mutableListOf<List<String>>()
        var carry = emptyList<String>()
        pages.forEach { page ->
            val merged = carry + page
            result.add(merged.take(PAGE_SIZE))
            carry = merged.drop(PAGE_SIZE)
        }
        carry.chunked(PAGE_SIZE).forEach { result.add(it) }
        return result.filter { it.isNotEmpty() }.ifEmpty { listOf(emptyList()) }
    }
}
