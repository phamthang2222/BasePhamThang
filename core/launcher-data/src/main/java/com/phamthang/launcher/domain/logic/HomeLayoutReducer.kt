package com.phamthang.launcher.domain.logic

import com.phamthang.launcher.domain.model.home.DropTarget
import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.GridSize
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeLayout.Companion.DOCK_SIZE
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.domain.model.home.WidgetSize

/**
 * Các phép biến đổi bố cục Home dạng hàm thuần (không phụ thuộc Android) để dễ unit test.
 * Mọi hàm trả về bố cục mới, không sửa bố cục cũ.
 *
 * Lưới cho phép ô trống giữa các icon. Khi thả icon vào ô đã có app, các app từ ô đó trở đi
 * (theo thứ tự đọc: trái sang phải, trên xuống dưới) dịch lên một ô cho tới chỗ trống gần nhất;
 * nếu trang đầy thì app cuối bị đẩy sang đầu trang sau.
 *
 * Kích thước lưới lấy từ [HomeLayout.grid]; widget là ô nhiều ô có key [HomeWidget].
 */
object HomeLayoutReducer {

    /** Bố cục lần đầu: Dock lấy các app mặc định (gọi điện, tin nhắn, trình duyệt, camera), còn lại xếp theo tên. */
    fun createDefault(
        sortedKeys: List<String>,
        preferredDock: List<String>,
        grid: GridSize = GridSize.DEFAULT,
        defaultWidgets: List<Pair<WidgetKind, WidgetSize>> = emptyList(),
    ): HomeLayout {
        val installed = sortedKeys.toSet()
        val dock = preferredDock.filter { it in installed }.distinct().take(DOCK_SIZE)
        val rest = sortedKeys.filterNot { it in dock }
        if (defaultWidgets.isEmpty()) {
            return HomeLayout(grid = grid, pages = paginate(rest, grid), dock = dock)
        }
        val page0 = mutableListOf<GridItem>()
        defaultWidgets.forEachIndexed { index, (kind, size) ->
            val spanX = size.spanX(grid).coerceIn(1, grid.columns)
            val spanY = size.spanY().coerceIn(1, grid.rows)
            val cell = findFreeCell(page0, spanX, spanY, grid) ?: return@forEachIndexed
            page0.add(GridItem(HomeWidget.createKey(kind, "default_$index"), cell.first, cell.second, spanX, spanY))
        }
        var appIndex = 0
        readingOrderCells(grid).forEach { (x, y) ->
            if (appIndex >= rest.size) return@forEach
            if (page0.none { it.covers(x, y) }) {
                page0.add(GridItem(rest[appIndex++], x, y))
            }
        }
        val remaining = rest.drop(appIndex)
        val pages = buildList {
            add(sortReading(page0))
            if (remaining.isNotEmpty()) addAll(paginate(remaining, grid))
        }
        return HomeLayout(grid = grid, pages = pages, dock = dock)
    }

    /**
     * Đồng bộ bố cục với danh sách app đang cài: bỏ app đã gỡ, sửa ô chồng nhau hoặc ngoài lưới,
     * app mới cài đặt vào ô trống đầu tiên của trang cuối (hết chỗ thì thêm trang, giống iOS).
     * Widget không phải app nên luôn được giữ (chỉ bị bỏ khỏi Dock và Thư viện).
     */
    fun reconcile(layout: HomeLayout, sortedKeys: List<String>): HomeLayout {
        val grid = layout.grid
        val installed = sortedKeys.toSet()
        val seen = mutableSetOf<String>()
        val dock = layout.dock.filter { it in installed && seen.add(it) }.take(DOCK_SIZE)
        val dockOverflow = layout.dock.filter { it in installed }.distinct().drop(DOCK_SIZE)
        val pages = mutableListOf<List<GridItem>>()
        var carry = emptyList<GridItem>()
        layout.pages.forEach { page ->
            val valid = page.filter { (it.key in installed || HomeWidget.isWidgetKey(it.key)) && seen.add(it.key) }
            val (fixed, overflow) = sanitize(carry + valid, grid)
            pages.add(fixed)
            carry = overflow
        }
        // Widget bị đẩy khỏi trang cuối thì mở thêm trang, app thì xếp vào ô trống như app mới.
        val (carryWidgets, carryApps) = carry.partition { HomeWidget.isWidgetKey(it.key) }
        val withWidgets = cascade(pages, pages.size, carryWidgets, grid)
        val libraryOnly = layout.libraryOnly.filter { it in installed && it !in seen }.toSet()
        val known = seen + libraryOnly
        val newKeys = carryApps.map { it.key } + dockOverflow + sortedKeys.filterNot { it in known }
        return HomeLayout(
            grid = grid,
            pages = dropEmptyPages(appendToEnd(withWidgets, newKeys, grid)),
            dock = dock,
            libraryOnly = libraryOnly,
        )
    }

    /**
     * Đưa [key] vào ô đầu tiên của trang đầu (sau widget nếu widget nằm ở góc trên), các app khác dịch lên một ô.
     * Chỉ làm khi bố cục chưa có [key], nên người dùng chuyển hoặc gỡ đi thì vị trí đó được giữ nguyên.
     */
    fun addFirstIfMissing(layout: HomeLayout, key: String): HomeLayout {
        if (key in layout.libraryOnly || layout.isOnHome(key)) return layout
        val pages = layout.pages.ifEmpty { listOf(emptyList()) }
        return layout.copy(pages = cascade(pages, 0, listOf(GridItem(key, 0, 0)), layout.grid))
    }

    /**
     * Đổi kích thước lưới. Mỗi trang được xếp lại theo thứ tự đọc: widget giữ chỗ cũ nếu còn vừa,
     * app lấp vào các ô trống từ trên xuống; phần không vừa dồn sang đầu trang sau (không mất app nào).
     * Widget cỡ Vừa đổi chiều rộng theo số cột mới để luôn rộng hết trang.
     */
    fun changeGrid(layout: HomeLayout, grid: GridSize): HomeLayout {
        if (grid == layout.grid) return layout
        val pages = mutableListOf<List<GridItem>>()
        var carry = emptyList<GridItem>()
        layout.pages.forEach { page ->
            val (fixed, overflow) = reflow(carry + sortReading(page), grid)
            pages.add(fixed)
            carry = overflow
        }
        while (carry.isNotEmpty()) {
            val (fixed, overflow) = reflow(carry, grid)
            pages.add(fixed)
            carry = overflow
        }
        return layout.copy(grid = grid, pages = dropEmptyPages(pages))
    }

    /**
     * Thêm widget [key] cỡ [spanX]x[spanY] vào trang [page]: ô trống đầu tiên đủ chỗ,
     * không có thì đặt ở đầu trang và đẩy các ô khác (tràn sang trang sau).
     */
    fun addWidget(layout: HomeLayout, key: String, spanX: Int, spanY: Int, page: Int): HomeLayout {
        if (!HomeWidget.isWidgetKey(key) || layout.findItem(key) != null) return layout
        val grid = layout.grid
        val clampedSpanX = spanX.coerceIn(1, grid.columns)
        val clampedSpanY = spanY.coerceIn(1, grid.rows)
        val pages = layout.pages.toMutableList().ifEmpty { mutableListOf(emptyList()) }
        val index = page.coerceIn(0, pages.lastIndex)
        val cell = findFreeCell(pages[index], clampedSpanX, clampedSpanY, grid) ?: (0 to 0)
        val (placed, overflow) = placeWithPush(
            pages[index],
            GridItem(key, cell.first, cell.second, clampedSpanX, clampedSpanY),
            grid,
        )
        pages[index] = placed
        return layout.copy(pages = cascade(pages, index + 1, overflow, grid))
    }

    /** Đổi cỡ widget [key] sang [size] trên trang hiện tại, đẩy các ô chồng lên sang chỗ trống hoặc trang sau. */
    fun resizeWidget(layout: HomeLayout, key: String, size: WidgetSize): HomeLayout {
        if (!HomeWidget.isWidgetKey(key)) return layout
        val pageIndex = layout.pageIndexOf(key)
        if (pageIndex < 0) return layout
        val item = layout.pages[pageIndex].firstOrNull { it.key == key } ?: return layout
        val grid = layout.grid
        val spanX = size.spanX(grid).coerceIn(1, grid.columns)
        val spanY = size.spanY().coerceIn(1, grid.rows)
        if (item.spanX == spanX && item.spanY == spanY) return layout
        val pages = layout.pages.toMutableList()
        val withoutOld = pages[pageIndex].filterNot { it.key == key }
        val clampedX = item.x.coerceIn(0, (grid.columns - spanX).coerceAtLeast(0))
        val clampedY = item.y.coerceIn(0, (grid.rows - spanY).coerceAtLeast(0))
        val (placed, overflow) = placeWithPush(
            withoutOld,
            GridItem(key, clampedX, clampedY, spanX, spanY),
            grid,
        )
        pages[pageIndex] = placed
        return layout.copy(pages = cascade(pages, pageIndex + 1, overflow, grid))
    }

    /** Xoá widget khỏi trang Home (widget không có trong Thư viện nên bị bỏ hẳn). */
    fun removeWidget(layout: HomeLayout, key: String): HomeLayout {
        if (layout.findItem(key) == null) return layout
        return layout.copy(pages = dropEmptyPages(layout.pages.map { page -> page.filterNot { it.key == key } }))
    }

    /**
     * Kéo thả: đưa [key] (đang ở trang, Dock hoặc chỉ trong Thư viện) tới [target].
     * Trả về null nếu không thả được (Dock đầy).
     *
     * @param autoArrange true khi đang bật Auto arrange: dồn icon trước và sau khi đặt, để icon rơi đúng ô đã thả.
     * @param dropEmptyPages false khi xem trước lúc đang kéo, để chỉ số trang không bị lệch.
     */
    fun moveItem(
        layout: HomeLayout,
        key: String,
        target: DropTarget,
        dropEmptyPages: Boolean = true,
        autoArrange: Boolean = false,
    ): HomeLayout? {
        val lifted = layout.copy(
            pages = layout.pages.map { page -> page.filterNot { it.key == key } },
            dock = layout.dock - key,
            libraryOnly = layout.libraryOnly - key,
        )
        val removed = if (autoArrange) autoArrange(lifted) else lifted
        val grid = layout.grid
        val placedLayout = when (target) {
            is DropTarget.Dock -> {
                if (HomeWidget.isWidgetKey(key) || removed.dock.size >= DOCK_SIZE) return null
                val dock = removed.dock.toMutableList()
                dock.add(target.index.coerceIn(0, dock.size), key)
                removed.copy(dock = dock)
            }

            is DropTarget.Page -> {
                if (target.page < 0 || target.page > removed.pages.size) return null
                val spanX = layout.findItem(key)?.spanX ?: 1
                val spanY = layout.findItem(key)?.spanY ?: 1
                val pages = removed.pages.toMutableList()
                if (target.page == pages.size) pages.add(emptyList())
                val (placed, overflow) =
                    placeWithPush(pages[target.page], GridItem(key, target.x, target.y, spanX, spanY), grid)
                pages[target.page] = placed
                removed.copy(pages = cascade(pages, target.page + 1, overflow, grid))
            }
        }
        val result = if (autoArrange) autoArrange(placedLayout) else placedLayout
        return if (dropEmptyPages) result.copy(pages = dropEmptyPages(result.pages)) else result
    }

    /**
     * Auto arrange: trong từng trang, dồn app vào các ô trống theo thứ tự đọc. Widget đứng yên,
     * app không chuyển sang trang khác. Bố cục đã kín thì trả về chính [layout].
     */
    fun autoArrange(layout: HomeLayout): HomeLayout {
        val pages = layout.pages.map { page -> pack(page, layout.grid) }
        return if (pages == layout.pages) layout else layout.copy(pages = pages)
    }

    /** Chuyển app sang trang [targetPage] (từ menu). Bằng số trang hiện có thì tạo trang mới. */
    fun moveToPage(layout: HomeLayout, key: String, targetPage: Int): HomeLayout {
        val fromPage = layout.pageIndexOf(key)
        if (fromPage < 0 || targetPage < 0 || targetPage > layout.pages.size || targetPage == fromPage) return layout
        val item = layout.findItem(key) ?: return layout
        val targetItems = layout.pages.getOrNull(targetPage).orEmpty()
        val grid = layout.grid
        val cell = findFreeCell(targetItems, item.spanX, item.spanY, grid)
            ?: ((grid.columns - item.spanX).coerceAtLeast(0) to (grid.rows - item.spanY).coerceAtLeast(0))
        return moveItem(layout, key, DropTarget.Page(targetPage, cell.first, cell.second)) ?: layout
    }

    /** Thêm app vào cuối Dock. Trả về null nếu Dock đã đầy. */
    fun addToDock(layout: HomeLayout, key: String): HomeLayout? {
        if (key in layout.dock) return layout
        return moveItem(layout, key, DropTarget.Dock(layout.dock.size))
    }

    /** Bỏ app khỏi Dock và đặt vào ô trống đầu tiên trên các trang Home. */
    fun removeFromDock(layout: HomeLayout, key: String): HomeLayout {
        if (key !in layout.dock) return layout
        return layout.copy(pages = placeInFirstFreeCell(layout.pages, key, layout.grid), dock = layout.dock - key)
    }

    /** "Xóa khỏi Màn hình chính": app vẫn còn trong Thư viện ứng dụng, ô cũ để trống. */
    fun removeFromHome(layout: HomeLayout, key: String): HomeLayout = removeFromHome(layout, setOf(key))

    /** Gỡ nhiều mục cùng lúc: app vẫn còn trong Thư viện ứng dụng, widget thì mất hẳn. */
    fun removeFromHome(layout: HomeLayout, keys: Set<String>): HomeLayout = layout.copy(
        pages = dropEmptyPages(layout.pages.map { page -> page.filterNot { it.key in keys } }),
        dock = layout.dock.filterNot { it in keys },
        libraryOnly = layout.libraryOnly + keys.filterNot { HomeWidget.isWidgetKey(it) },
    )

    /** Đưa app từ Thư viện ứng dụng trở lại ô trống đầu tiên của trang cuối. */
    fun addToHome(layout: HomeLayout, key: String): HomeLayout {
        if (key !in layout.libraryOnly) return layout
        return layout.copy(
            pages = dropEmptyPages(appendToEnd(layout.pages, listOf(key), layout.grid)),
            libraryOnly = layout.libraryOnly - key,
        )
    }

    /**
     * Đặt [item] vào ô (x, y) của một trang, đẩy các app khác nếu cần.
     * @return các ô sau khi đặt và các ô bị đẩy ra khỏi trang (theo thứ tự đọc).
     */
    fun placeWithPush(
        pageItems: List<GridItem>,
        item: GridItem,
        grid: GridSize = GridSize.DEFAULT,
    ): Pair<List<GridItem>, List<GridItem>> {
        val spanX = item.spanX.coerceIn(1, grid.columns)
        val spanY = item.spanY.coerceIn(1, grid.rows)
        val placed = item.copy(
            x = item.x.coerceIn(0, grid.columns - spanX),
            y = item.y.coerceIn(0, grid.rows - spanY),
            spanX = spanX,
            spanY = spanY,
        )
        val others = pageItems.filterNot { it.key == item.key }
        return if (placed.isSingleCell) pushSingle(others, placed, grid) else pushSpanned(others, placed, grid)
    }

    /** Ô trống đầu tiên (theo thứ tự đọc) đủ chỗ cho kích thước [spanX]x[spanY]. */
    fun findFreeCell(
        pageItems: List<GridItem>,
        spanX: Int = 1,
        spanY: Int = 1,
        grid: GridSize = GridSize.DEFAULT,
    ): Pair<Int, Int>? {
        for (y in 0..grid.rows - spanY) {
            for (x in 0..grid.columns - spanX) {
                val candidate = GridItem("", x, y, spanX, spanY)
                if (pageItems.none { it.overlaps(candidate) }) return x to y
            }
        }
        return null
    }

    /** App 1x1: dịch chuỗi app liền nhau từ ô đích tới chỗ trống gần nhất, widget đứng yên. */
    private fun pushSingle(
        others: List<GridItem>,
        item: GridItem,
        grid: GridSize,
    ): Pair<List<GridItem>, List<GridItem>> {
        val fixed = others.filterNot { it.isSingleCell }
        val singles = others.filter { it.isSingleCell }
        val available = readingOrderCells(grid).filter { (x, y) -> fixed.none { it.covers(x, y) } }
        val targetIndex = item.y * grid.columns + item.x
        val start = available.indexOfFirst { (x, y) -> y * grid.columns + x >= targetIndex }
        if (start < 0) return others to listOf(item)

        val byCell = singles.associateBy { it.x to it.y }
        val chain = mutableListOf<GridItem>()
        var index = start
        while (index < available.size) {
            val occupant = byCell[available[index]] ?: break
            chain.add(occupant)
            index++
        }
        val chainKeys = chain.map { it.key }.toSet()
        val result = fixed + singles.filterNot { it.key in chainKeys } +
            item.copy(x = available[start].first, y = available[start].second)
        val moved = mutableListOf<GridItem>()
        val overflow = mutableListOf<GridItem>()
        chain.forEachIndexed { i, occupant ->
            val cell = available.getOrNull(start + i + 1)
            if (cell == null) overflow.add(occupant) else moved.add(occupant.copy(x = cell.first, y = cell.second))
        }
        return sortReading(result + moved) to overflow
    }

    /** Ô nhiều ô (widget): đặt cố định, các ô bị chồng tìm chỗ trống khác hoặc bị đẩy sang trang sau. */
    private fun pushSpanned(
        others: List<GridItem>,
        item: GridItem,
        grid: GridSize,
    ): Pair<List<GridItem>, List<GridItem>> {
        val displaced = sortReading(others.filter { it.overlaps(item) })
        val result = (others - displaced.toSet()).toMutableList().apply { add(item) }
        val overflow = mutableListOf<GridItem>()
        displaced.forEach { moved ->
            val cell = findFreeCell(result, moved.spanX, moved.spanY, grid)
            if (cell == null) overflow.add(moved) else result.add(moved.copy(x = cell.first, y = cell.second))
        }
        return sortReading(result) to overflow
    }

    /** Đưa các ô bị đẩy vào đầu trang [fromPage], tiếp tục dồn sang trang sau nếu vẫn thừa. */
    private fun cascade(
        pages: List<List<GridItem>>,
        fromPage: Int,
        overflow: List<GridItem>,
        grid: GridSize,
    ): List<List<GridItem>> {
        if (overflow.isEmpty()) return pages
        val result = pages.toMutableList()
        var carry = overflow
        var pageIndex = fromPage
        while (carry.isNotEmpty()) {
            if (pageIndex == result.size) result.add(emptyList())
            var page = result[pageIndex]
            val next = mutableListOf<GridItem>()
            // Đặt ngược từ cuối về đầu tại ô (0,0) để giữ đúng thứ tự đọc.
            carry.asReversed().forEach { moved ->
                val (placed, extra) = placeWithPush(page, moved.copy(x = 0, y = 0), grid)
                page = placed
                next.addAll(0, extra)
            }
            result[pageIndex] = page
            carry = next
            pageIndex++
        }
        return result
    }

    /** Sửa một trang: giữ ô hợp lệ theo thứ tự đọc, ô chồng nhau hoặc ngoài lưới chuyển vào chỗ trống hoặc bị đẩy ra. */
    private fun sanitize(items: List<GridItem>, grid: GridSize): Pair<List<GridItem>, List<GridItem>> {
        val result = mutableListOf<GridItem>()
        val pending = mutableListOf<GridItem>()
        // Widget phải nới rộng theo lưới được đặt trước, để app nhường chỗ chứ không phải widget.
        val (resized, unchanged) = items.map { it to fitSpan(it, grid) }.partition { (old, new) -> new.spanX > old.spanX }
        val ordered = resized.map { (_, new) -> new.copy(x = new.x.coerceIn(0, grid.columns - new.spanX)) } +
            unchanged.map { (_, new) -> new }
        ordered.forEach { item ->
            val inBounds = item.spanX in 1..grid.columns && item.spanY in 1..grid.rows &&
                item.x in 0..grid.columns - item.spanX && item.y in 0..grid.rows - item.spanY
            if (inBounds && result.none { it.overlaps(item) }) result.add(item) else pending.add(item)
        }
        val overflow = mutableListOf<GridItem>()
        pending.forEach { item ->
            val cell = findFreeCell(result, item.spanX, item.spanY, grid)
            if (cell == null) overflow.add(item) else result.add(item.copy(x = cell.first, y = cell.second))
        }
        return sortReading(result) to overflow
    }

    /**
     * Chỉnh số ô mà [item] chiếm cho đúng lưới [grid]: widget theo cỡ của nó
     * ([WidgetSize.MEDIUM] và [WidgetSize.LARGE] luôn rộng hết trang), và không mục nào to hơn lưới.
     */
    private fun fitSpan(item: GridItem, grid: GridSize): GridItem {
        if (!HomeWidget.isWidgetKey(item.key)) {
            return item.copy(spanX = item.spanX.coerceIn(1, grid.columns), spanY = item.spanY.coerceIn(1, grid.rows))
        }
        val size = WidgetSize.of(item)
        return item.copy(
            spanX = size.spanX(grid).coerceIn(1, grid.columns),
            spanY = size.spanY().coerceIn(1, grid.rows),
        )
    }

    /**
     * Xếp lại một trang cho lưới mới: widget trước (giữ chỗ cũ nếu còn vừa, không thì ô trống đầu tiên),
     * rồi app theo thứ tự trong [items] vào ô trống đầu tiên. Ô không vừa trả về để dồn sang trang sau.
     * Trang trống luôn nhận được ô đầu tiên (kích thước đã bị giới hạn theo lưới) nên không lặp vô hạn.
     */
    private fun reflow(items: List<GridItem>, grid: GridSize): Pair<List<GridItem>, List<GridItem>> {
        val result = mutableListOf<GridItem>()
        val overflow = mutableListOf<GridItem>()
        val (spanned, singles) = items.partition { !it.isSingleCell }
        spanned.forEach { item ->
            val resized = fitSpan(item, grid)
            val keep = resized.copy(
                x = item.x.coerceIn(0, grid.columns - resized.spanX),
                y = item.y.coerceIn(0, grid.rows - resized.spanY),
            )
            when {
                result.none { it.overlaps(keep) } -> result.add(keep)
                else -> {
                    val cell = findFreeCell(result, resized.spanX, resized.spanY, grid)
                    if (cell == null) overflow.add(resized) else result.add(resized.copy(x = cell.first, y = cell.second))
                }
            }
        }
        singles.forEach { item ->
            val cell = findFreeCell(result, 1, 1, grid)
            if (cell == null) overflow.add(item) else result.add(item.copy(x = cell.first, y = cell.second))
        }
        if (result.isEmpty() && overflow.isNotEmpty()) {
            // Không thể xảy ra với trang trống, nhưng vẫn chặn để chắc chắn không lặp vô hạn.
            val first = overflow.removeAt(0)
            result.add(first.copy(x = 0, y = 0, spanX = 1, spanY = 1))
        }
        return sortReading(result) to overflow
    }

    /** Dồn app của một trang vào các ô không có widget, giữ nguyên thứ tự đọc. */
    private fun pack(items: List<GridItem>, grid: GridSize): List<GridItem> {
        val (singles, spanned) = sortReading(items).partition { it.isSingleCell }
        val available = readingOrderCells(grid).filter { (x, y) -> spanned.none { it.covers(x, y) } }
        val packed = singles.mapIndexed { index, item ->
            available.getOrNull(index)?.let { (x, y) -> item.copy(x = x, y = y) } ?: item
        }
        return sortReading(spanned + packed)
    }

    /** Đặt [key] vào ô trống đầu tiên tìm thấy từ trang đầu; mọi trang đều đầy thì thêm trang mới. */
    private fun placeInFirstFreeCell(pages: List<List<GridItem>>, key: String, grid: GridSize): List<List<GridItem>> {
        pages.forEachIndexed { index, page ->
            val cell = findFreeCell(page, grid = grid) ?: return@forEachIndexed
            return pages.toMutableList().also { it[index] = sortReading(page + GridItem(key, cell.first, cell.second)) }
        }
        return pages + listOf(listOf(GridItem(key, 0, 0)))
    }

    /** Xếp [keys] lần lượt kín từng trang. */
    private fun paginate(keys: List<String>, grid: GridSize): List<List<GridItem>> =
        keys.chunked(grid.cellCount)
            .map { chunk -> chunk.mapIndexed { index, key -> GridItem(key, index % grid.columns, index / grid.columns) } }
            .ifEmpty { listOf(emptyList()) }

    /** Thêm app vào ô trống của trang cuối; trang cuối hết chỗ thì mở trang mới. */
    private fun appendToEnd(pages: List<List<GridItem>>, keys: List<String>, grid: GridSize): List<List<GridItem>> {
        if (keys.isEmpty()) return pages
        val result = pages.toMutableList()
        if (result.isEmpty()) result.add(emptyList())
        keys.forEach { key ->
            val cell = findFreeCell(result.last(), grid = grid)
            if (cell == null) {
                result.add(listOf(GridItem(key, 0, 0)))
            } else {
                result[result.lastIndex] = sortReading(result.last() + GridItem(key, cell.first, cell.second))
            }
        }
        return result
    }

    /** Bỏ trang trống nhưng luôn giữ lại ít nhất một trang. */
    private fun dropEmptyPages(pages: List<List<GridItem>>): List<List<GridItem>> =
        pages.filter { it.isNotEmpty() }.ifEmpty { listOf(emptyList()) }

    /** Sắp theo thứ tự đọc: trên xuống dưới, trái sang phải. */
    private fun sortReading(items: List<GridItem>): List<GridItem> = items.sortedWith(compareBy({ it.y }, { it.x }))

    /** Mọi ô của lưới theo thứ tự đọc. */
    private fun readingOrderCells(grid: GridSize): List<Pair<Int, Int>> =
        (0 until grid.rows).flatMap { y -> (0 until grid.columns).map { x -> x to y } }
}
