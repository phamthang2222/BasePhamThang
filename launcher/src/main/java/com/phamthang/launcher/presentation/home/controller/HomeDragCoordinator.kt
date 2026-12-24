package com.phamthang.launcher.presentation.home.controller

import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.core.view.children
import androidx.core.view.drawToBitmap
import androidx.core.view.isVisible
import com.phamthang.launcher.databinding.ActivityLauncherBinding
import com.phamthang.launcher.domain.model.home.DropTarget
import com.phamthang.launcher.domain.model.home.HomeLayout
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.presentation.home.state.LauncherUiState
import com.phamthang.launcher.presentation.home.LauncherViewModel
import com.phamthang.launcher.presentation.home.adapter.HomeCellBinder
import com.phamthang.launcher.presentation.home.drag.DragController
import com.phamthang.launcher.presentation.home.drag.DragHost
import com.phamthang.launcher.presentation.home.drag.DragSource
import com.phamthang.launcher.presentation.home.widget.CellLayout
import com.phamthang.launcher.platform.icon.IconProvider

/**
 * Nối cử chỉ của [DragController] với màn Home: nhấn giữ thì mở menu hoặc vào chế độ sửa,
 * kéo thì xem trước vị trí mới, thả thì lưu bố cục.
 *
 * Phân vai: [DragController] nhận chạm và vẽ icon nổi; lớp này biết trên màn hình có gì
 * và ngón tay đang ở ô nào; [LauncherViewModel] tính và lưu bố cục.
 *
 * @param renderLatest vẽ lại màn Home theo state mới nhất; tham số true = vẽ lại cả khi state không đổi.
 */
internal class HomeDragCoordinator(
    private val binding: ActivityLauncherBinding,
    private val pager: HomePagerController,
    private val searchPill: SearchPillController,
    private val overlays: LauncherOverlays,
    private val menus: HomeMenus,
    private val viewModel: LauncherViewModel,
    private val iconProvider: IconProvider,
    private val currentState: () -> LauncherUiState.Ready?,
    private val renderLatest: (force: Boolean) -> Unit,
) : DragHost {

    private val controller = DragController(binding.rootLauncher, this)

    /** Đang kéo icon: màn Home tạm dừng vẽ lại lưới theo state để không phá phần xem trước. */
    var isDragging = false
        private set

    /**
     * Key của icon có ô thật đang được ẩn, vì người dùng chỉ nên thấy icon nổi.
     * Còn giữ sau khi thả, tới lúc icon nổi bay về chỗ xong.
     */
    var hiddenKey: String? = null
        private set

    private var dragKey: String? = null
    private var lastDropTarget: DropTarget? = null

    /** Toạ độ ngón tay gần nhất khi kéo icon, để tính lại chỗ thả sau khi trang dừng trượt. */
    private var lastDragX = Float.NaN
    private var lastDragY = Float.NaN

    /** Ô của widget đang kéo mà ngón tay chạm vào (so với góc trên trái widget), để widget không nhảy khi kéo. */
    private var widgetDragOffset: Pair<Int, Int>? = null

    override val isEditMode: Boolean get() = currentState()?.isEditMode == true

    init {
        binding.rootLauncher.touchHandler = controller
    }

    /** Rời launcher giữa chừng: huỷ cử chỉ đang dở, icon đang kéo về chỗ cũ. */
    fun cancel() = controller.cancel()

    /** Kéo icon sang trang khác: trang vừa dừng hẳn thì mới tính lại chỗ thả. */
    fun onPageSettled() {
        if (isDragging && !lastDragX.isNaN()) onDragMoved(lastDragX, lastDragY)
    }

    // region Nhận cử chỉ

    override fun canHandleGestureAt(rawX: Float, rawY: Float): Boolean {
        if (overlays.isAnyShowing) return false
        // Chế độ chọn nhiều app chỉ có bấm để chọn và vuốt trang: không kéo, không mở menu hay tìm kiếm.
        if (currentState()?.isSelectMode == true) return false
        // Thanh chỉnh sửa nằm đè mép trên của trang: để các nút tự nhận chạm.
        if (binding.editBar.isVisible && binding.editBar.containsScreenPoint(rawX, rawY)) return false
        // Trang còn đang trượt: chạm lúc này để dừng trang, không tính là nhấn giữ icon hay màn hình.
        if (!pager.isIdle || !pager.isOnHomePage) return false
        return binding.vpPages.containsScreenPoint(rawX, rawY) || binding.dockContainer.containsScreenPoint(rawX, rawY)
    }

    override fun hitTestIcon(rawX: Float, rawY: Float): DragSource? {
        // Dock nằm đè lên trang nên được xét trước.
        val layouts = listOfNotNull(binding.dockCells, pager.adapter.cellLayoutFor(pager.currentPage))
        return layouts.firstNotNullOfOrNull { cellLayout ->
            cellLayout.children
                .firstOrNull { it.isVisible && it.containsScreenPoint(rawX, rawY) }
                ?.let(::createDragSource)
        }
    }

    /** Ô trên lưới thành nguồn kéo: app thì kéo ảnh icon, widget thì kéo ảnh chụp cả thẻ. */
    private fun createDragSource(cell: View): DragSource? {
        val key = HomeCellBinder.keyOf(cell) ?: return null
        HomeCellBinder.bindingOf(cell)?.let { app ->
            return DragSource(key, cell, app.ivIcon) {
                iconProvider.getCached(key)
                    ?: (app.ivIcon.drawable as? BitmapDrawable)?.bitmap
                    ?: runCatching { app.ivIcon.drawToBitmap() }.getOrNull()
            }
        }
        HomeCellBinder.widgetBindingOf(cell)?.let { widget ->
            val card = widget.widgetCard
            return DragSource(key, cell, card) { runCatching { card.drawToBitmap() }.getOrNull() }
        }
        return null
    }

    override fun onIconLongPress(source: DragSource) {
        val widget = HomeWidget.parse(source.key)
        if (widget != null) {
            vibrate()
            menus.showWidgetMenu(widget, source.iconView)
            return
        }
        val app = currentState()?.apps?.get(source.key) ?: return
        vibrate()
        menus.showAppMenu(app, source.iconView)
    }

    override fun onEmptyLongPress() {
        if (isEditMode) return
        vibrate()
        viewModel.enterEditMode()
    }

    override fun onEmptyTap() = viewModel.exitEditMode()

    override fun onSwipeDown() = overlays.spotlight.show()

    // endregion

    // region Kéo và thả

    override fun onDragStarted(source: DragSource) {
        isDragging = true
        dragKey = source.key
        hiddenKey = source.key
        lastDropTarget = null
        widgetDragOffset = null
        overlays.contextMenu.dismiss(animate = false)
        if (!isEditMode) {
            viewModel.enterEditMode()
            renderLatest(false)
        }
        vibrate()
        source.cellView.alpha = 0f
        findCellView(source.key)?.alpha = 0f
        pager.setSwipeEnabled(false)
        searchPill.renderMode()
        // Thêm trang trống ở cuối để có thể kéo icon sang trang mới (trừ khi trang cuối chỉ có chính icon này).
        val lastPage = currentState()?.layout?.pages?.lastOrNull().orEmpty()
        if (lastPage.any { it.key != source.key }) {
            pager.adapter.setTrailingEmptyPage(true)
            searchPill.render()
        }
    }

    override fun onDragMoved(rawX: Float, rawY: Float) {
        val key = dragKey ?: return
        lastDragX = rawX
        lastDragY = rawY
        // Trang đang trượt (đổi trang ở mép): vị trí ô trên trang đang chạy hiệu ứng không đúng, chờ trang dừng.
        if (!pager.isIdle) return
        val target = findDropTarget(key, rawX, rawY)
        if (target == lastDropTarget) return
        lastDropTarget = target
        applyPreview(target?.let { viewModel.previewMove(key, it) } ?: currentState()?.layout ?: return)
    }

    override fun onEdgeHover(direction: Int): Boolean {
        val next = pager.currentPage + direction
        if (next < 0 || next >= pager.adapter.homePageCount) return false
        lastDropTarget = null
        pager.showPage(next)
        return true
    }

    override fun onDrop(rawX: Float, rawY: Float) {
        val key = dragKey ?: return
        // Toạ độ NaN nghĩa là cử chỉ bị huỷ: không lưu gì, icon về chỗ cũ.
        val target = if (rawX.isNaN() || rawY.isNaN()) null else findDropTarget(key, rawX, rawY)
        target?.let { viewModel.moveItem(key, it) }

        isDragging = false
        lastDropTarget = null
        lastDragX = Float.NaN
        lastDragY = Float.NaN
        pager.setSwipeEnabled(true)
        // Vẽ lại theo state mới nhất, gồm cả những thay đổi đã bỏ qua trong lúc kéo.
        renderLatest(true)
        searchPill.renderMode()
        val page = currentState()?.layout?.pageIndexOf(key) ?: -1
        if (page >= 0 && page != pager.currentPage) pager.showPage(page, smooth = false)
    }

    override fun findIconRectOnScreen(key: String): Rect? {
        val cell = findCellView(key) ?: return null
        val icon = HomeCellBinder.bindingOf(cell)?.ivIcon
            ?: HomeCellBinder.widgetBindingOf(cell)?.widgetCard
            ?: return null
        if (!icon.isShown) return null
        val (left, top) = icon.screenLocation()
        return Rect(left, top, left + icon.width, top + icon.height)
    }

    override fun onDragFinished(key: String) {
        hiddenKey = null
        dragKey = null
        widgetDragOffset = null
        findCellView(key)?.alpha = 1f
    }

    // endregion

    // region Tìm chỗ thả

    /** Ô thả dưới ngón tay: Dock nếu đang ở trên Dock, ngược lại là ô trên trang hiện tại. */
    private fun findDropTarget(key: String, rawX: Float, rawY: Float): DropTarget? = when {
        binding.dockContainer.containsScreenPoint(rawX, rawY) -> findDockTarget(key, rawX)
        binding.vpPages.containsScreenPoint(rawX, rawY) -> findPageTarget(key, rawX, rawY)
        else -> null
    }

    /** Vị trí trên Dock dưới ngón tay, có tính cả chỗ cho icon đang kéo. */
    private fun findDockTarget(key: String, rawX: Float): DropTarget? {
        // Widget không vào được Dock: thả ở đây thì widget về chỗ cũ.
        if (HomeWidget.isWidgetKey(key)) return null
        val others = currentState()?.layout?.dock?.count { it != key } ?: 0
        val count = (others + 1).coerceAtMost(HomeLayout.DOCK_SIZE)
        val (dockLeft, _) = binding.dockCells.screenLocation()
        return DropTarget.Dock(binding.dockCells.slotAt(rawX - dockLeft, count))
    }

    /** Ô trên trang hiện tại dưới ngón tay. */
    private fun findPageTarget(key: String, rawX: Float, rawY: Float): DropTarget? {
        if (!pager.isOnHomePage) return null
        val page = pager.currentPage
        val cellLayout = pager.adapter.cellLayoutFor(page) ?: return null
        // Trang phủ kín ViewPager2 nên lấy gốc toạ độ của ViewPager2: vẫn đúng khi trang còn đang trượt/xoay.
        val (pagerLeft, pagerTop) = binding.vpPages.screenLocation()
        val (x, y) = cellLayout.cellAt(rawX - pagerLeft, rawY - pagerTop)
        if (!HomeWidget.isWidgetKey(key)) return DropTarget.Page(page, x, y)
        // Widget: giữ đúng ô ngón tay đang chạm trên widget, toạ độ đích là góc trên trái.
        val (offsetX, offsetY) = widgetDragOffset
            ?: computeWidgetOffset(key, page, x, y).also { widgetDragOffset = it }
        return DropTarget.Page(page, (x - offsetX).coerceAtLeast(0), (y - offsetY).coerceAtLeast(0))
    }

    /** Ngón tay đang chạm ô thứ mấy bên trong widget; (0, 0) nếu widget không nằm trên trang này. */
    private fun computeWidgetOffset(key: String, page: Int, x: Int, y: Int): Pair<Int, Int> {
        val layout = currentState()?.layout ?: return 0 to 0
        val item = layout.findItem(key)
        if (item == null || layout.pageIndexOf(key) != page) return 0 to 0
        return (x - item.x).coerceIn(0, item.spanX - 1) to (y - item.y).coerceIn(0, item.spanY - 1)
    }

    // endregion

    // region Xem trước

    /** Cho các icon trượt tới vị trí xem trước; icon bị đẩy khỏi trang hiện tại thì tạm ẩn. */
    private fun applyPreview(layout: HomeLayout) {
        pager.adapter.forEachAttachedPage { index, cellLayout ->
            val items = layout.pages.getOrNull(index).orEmpty().associateBy { it.key }
            cellLayout.updatePositions(animate = true) {
                cellLayout.children.forEach { child ->
                    val item = HomeCellBinder.keyOf(child)?.let { items[it] }
                    if (item == null) {
                        child.visibility = View.INVISIBLE
                    } else {
                        val params = child.layoutParams as CellLayout.LayoutParams
                        params.cellX = item.x
                        params.cellY = item.y
                        child.visibility = View.VISIBLE
                    }
                }
            }
        }
        binding.dockCells.updatePositions(animate = true) {
            binding.dockCells.centerCount = layout.dock.size
            binding.dockCells.children.forEach { child ->
                val index = HomeCellBinder.keyOf(child)?.let { layout.dock.indexOf(it) } ?: -1
                if (index < 0) {
                    child.visibility = View.INVISIBLE
                } else {
                    (child.layoutParams as CellLayout.LayoutParams).cellX = index
                    child.visibility = View.VISIBLE
                }
            }
        }
    }

    // endregion

    /** Ô đang hiện của app hoặc widget [key], tìm trong Dock rồi tới các trang đang gắn. */
    private fun findCellView(key: String): View? {
        binding.dockCells.children.firstOrNull { HomeCellBinder.keyOf(it) == key }?.let { return it }
        var found: View? = null
        pager.adapter.forEachAttachedPage { _, cellLayout ->
            if (found == null) found = cellLayout.children.firstOrNull { HomeCellBinder.keyOf(it) == key }
        }
        return found
    }

    private fun vibrate() {
        binding.rootLauncher.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    private fun View.screenLocation(): IntArray = IntArray(2).also { getLocationOnScreen(it) }

    private fun View.containsScreenPoint(rawX: Float, rawY: Float): Boolean {
        val (left, top) = screenLocation()
        return rawX >= left && rawX < left + width && rawY >= top && rawY < top + height
    }
}
