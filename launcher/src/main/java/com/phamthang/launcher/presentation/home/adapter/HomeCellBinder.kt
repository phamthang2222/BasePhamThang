package com.phamthang.launcher.presentation.home.adapter

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.children
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.badge.BadgeCounter
import com.phamthang.launcher.databinding.ItemLauncherAppBinding
import com.phamthang.launcher.databinding.ItemLauncherWidgetBinding
import com.phamthang.launcher.domain.model.home.GridItem
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.app.LauncherApp
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.presentation.home.state.HomePage
import com.phamthang.launcher.presentation.home.contract.LauncherHost
import com.phamthang.launcher.presentation.home.homewidget.HomeWidgetContent
import com.phamthang.launcher.presentation.home.homewidget.HomeWidgetViews
import com.phamthang.launcher.presentation.home.homewidget.ThemedWidgetView
import com.phamthang.launcher.presentation.home.homewidget.WidgetCellLayout
import com.phamthang.launcher.presentation.home.homewidget.WidgetSnapshot
import com.phamthang.launcher.presentation.home.widget.CellLayout
import kotlin.random.Random

/**
 * Gắn app và widget vào một [CellLayout] (trang Home hoặc Dock).
 * Tái sử dụng view theo key để lúc kéo thả các icon/widget trượt mượt thay vì bị tạo lại.
 */
internal class HomeCellBinder(private val host: LauncherHost) {

    /** Vẽ app và widget của một trang Home; icon co theo lưới, tên app có thể được ẩn trong cài đặt. */
    fun bindPage(cellLayout: CellLayout, page: HomePage) {
        val cells = page.apps.map { Cell.App(it.app, it.item) } + page.widgets.map { Cell.Widget(it.widget, it.item) }
        bind(
            cellLayout,
            cells,
            CellStyle(
                showLabel = host.showPageLabels,
                iconSize = host.pageIconSize,
                labelSize = host.pageLabelSize,
                selectable = host.isSelectMode,
            ),
        )
    }

    /** Vẽ các app trên Dock: căn giữa, không có tên, icon cùng cỡ với icon trên trang Home. */
    fun bindDock(cellLayout: CellLayout, apps: List<LauncherApp>) {
        cellLayout.centerCount = apps.size
        // Icon nhỏ lại theo lưới thì Dock vẫn cao như cũ, để vùng đặt icon trên trang không đổi theo.
        cellLayout.minimumHeight = cellLayout.resources.getDimensionPixelSize(
            if (apps.isEmpty()) R.dimen.launcher_dock_min_height else R.dimen.launcher_dock_row_height,
        )
        bind(
            cellLayout,
            apps.mapIndexed { index, app -> Cell.App(app, GridItem(app.key, index, 0)) },
            CellStyle(
                showLabel = false,
                iconSize = host.pageIconSize,
                labelSize = host.pageLabelSize,
                // Dock không có ô chọn (theo Figma).
                selectable = false,
            ),
        )
    }

    /** Vẽ lại nội dung các widget đang có trên trang (mỗi phút, khi có thời tiết mới, đổi pin...). */
    fun refreshWidgets(cellLayout: CellLayout, snapshot: WidgetSnapshot) {
        cellLayout.children.forEach { view ->
            val binding = widgetBindingOf(view) ?: return@forEach
            val widget = keyOf(view)?.let(HomeWidget::parse) ?: return@forEach
            val params = view.layoutParams as? CellLayout.LayoutParams ?: return@forEach
            renderWidget(view, binding, widget, WidgetSize.ofSpan(params.spanX, params.spanY), snapshot)
        }
    }

    /** Cập nhật ô chọn của mọi app và widget trên trang sau khi chọn hoặc bỏ chọn, không gắn lại cả trang. */
    fun refreshSelection(cellLayout: CellLayout) {
        cellLayout.children.forEach { view ->
            val checkbox = bindingOf(view)?.ivSelect ?: widgetBindingOf(view)?.ivWidgetSelect ?: return@forEach
            bindCheckbox(view, checkbox, selectable = host.isSelectMode)
        }
    }

    /** Cập nhật badge thông báo của mọi app trên Home hoặc Dock mà không gắn lại cả trang. */
    fun refreshBadges(cellLayout: CellLayout, selectable: Boolean = host.isSelectMode) {
        val showBadge = !selectable && !host.isEditMode
        cellLayout.children.forEach { view ->
            val binding = bindingOf(view) ?: return@forEach
            val packageName = binding.tvBadge.tag as? String ?: return@forEach
            bindBadge(binding.tvBadge, packageName, showBadge)
        }
    }

    /** Hiện hoặc ẩn badge thông báo trên ô app. */
    private fun bindBadge(badge: TextView, packageName: String, showBadge: Boolean) {
        val count = if (showBadge) host.badgeCount(packageName) else 0
        if (count > 0) {
            badge.text = BadgeCounter.formatBadgeText(count)
            badge.visibility = View.VISIBLE
        } else {
            badge.visibility = View.GONE
        }
    }

    /** Hiện hoặc ẩn ô chọn của ô [view] và đánh dấu nếu đang được chọn. */
    private fun bindCheckbox(view: View, checkbox: ImageView, selectable: Boolean) {
        val selected = selectable && keyOf(view)?.let(host::isSelected) == true
        checkbox.visibility = if (selectable) View.VISIBLE else View.GONE
        checkbox.setImageResource(if (selected) R.drawable.ic_launcher_checkbox_on else R.drawable.ic_launcher_checkbox_off)
        // Trình đọc màn hình đọc "đã chọn" theo thuộc tính này.
        view.isSelected = selected
    }

    /** Làm cho lưới chứa đúng [cells]: bỏ view thừa, dùng lại view cũ theo key, tạo view còn thiếu. */
    private fun bind(cellLayout: CellLayout, cells: List<Cell>, style: CellStyle) {
        val existing = cellLayout.children.associateBy { keyOf(it) }
        val wanted = cells.associateBy { it.key }
        existing.forEach { (key, view) ->
            val cell = key?.let { wanted[it] }
            // Bỏ view không còn dùng, hoặc view sai loại (key cũ nay là loại khác).
            if (cell == null || (cell is Cell.Widget) != (widgetBindingOf(view) != null)) {
                view.stopJiggle()
                cellLayout.removeView(view)
            }
        }
        val kept = cellLayout.children.associateBy { keyOf(it) }
        cellLayout.updatePositions(animate = false) {
            cells.forEach { cell ->
                val view = kept[cell.key] ?: when (cell) {
                    is Cell.App -> inflateApp(cellLayout)
                    is Cell.Widget -> inflateWidget(cellLayout, cell.widget)
                }
                val params = view.layoutParams as CellLayout.LayoutParams
                params.cellX = cell.item.x
                params.cellY = cell.item.y
                params.spanX = cell.item.spanX
                params.spanY = cell.item.spanY
                if (view.parent == null) cellLayout.addView(view)
                when (cell) {
                    is Cell.App -> bindApp(view, cell.app, style)
                    is Cell.Widget -> bindWidget(view, cell, style)
                }
            }
        }
    }

    /** Tạo ô app mới (chưa có nội dung). */
    private fun inflateApp(cellLayout: CellLayout): View {
        val binding = ItemLauncherAppBinding.inflate(LayoutInflater.from(cellLayout.context), cellLayout, false)
        binding.root.layoutParams = CellLayout.LayoutParams(0, 0)
        binding.root.setTag(R.id.launcher_item_binding, binding)
        return binding.root
    }

    /** Tạo ô widget mới với nội dung theo loại widget. */
    private fun inflateWidget(cellLayout: CellLayout, widget: HomeWidget): View {
        val context = cellLayout.context
        val binding = ItemLauncherWidgetBinding.inflate(LayoutInflater.from(context), cellLayout, false)
        binding.root.layoutParams = CellLayout.LayoutParams(0, 0)
        binding.root.setTag(R.id.launcher_widget_binding, binding)
        // Phải bật ở đây: thuộc tính clipToOutline trong XML chỉ có từ Android 12, máy cũ hơn bỏ qua.
        binding.widgetCard.clipToOutline = true
        binding.widgetContent.addView(HomeWidgetViews.createContent(context, widget.kind))
        return binding.root
    }

    /** Đổ dữ liệu app vào ô: icon, tên, chấm "mới", dấu trừ và hiệu ứng lắc ở chế độ sửa, ô chọn ở chế độ chọn. */
    private fun bindApp(view: View, app: LauncherApp, style: CellStyle) {
        val binding = bindingOf(view) ?: return
        val iconParams = binding.ivIcon.layoutParams
        if (iconParams.width != style.iconSize || iconParams.height != style.iconSize) {
            iconParams.width = style.iconSize
            iconParams.height = style.iconSize
            binding.ivIcon.layoutParams = iconParams
        }
        if (binding.tvLabel.textSize != style.labelSize) {
            binding.tvLabel.setTextSize(TypedValue.COMPLEX_UNIT_PX, style.labelSize)
        }
        view.setTag(R.id.launcher_item_key, app.key)
        view.visibility = View.VISIBLE
        view.alpha = if (app.key == host.hiddenKey) 0f else 1f
        view.contentDescription = app.label
        binding.tvLabel.text = app.label
        binding.tvLabel.visibility = if (style.showLabel) View.VISIBLE else View.GONE
        binding.tvLabel.setCompoundDrawablesRelativeWithIntrinsicBounds(
            if (host.isNewApp(app.key)) R.drawable.bg_launcher_new_dot else 0, 0, 0, 0,
        )
        host.bindIcon(binding.ivIcon, app)

        val editing = host.isEditMode
        binding.ivRemove.visibility = if (editing) View.VISIBLE else View.GONE
        binding.tvBadge.tag = app.packageName
        bindBadge(binding.tvBadge, app.packageName, showBadge = !style.selectable && !editing)
        if (editing) view.startJiggle() else view.stopJiggle()
        bindCheckbox(view, binding.ivSelect, style.selectable)

        // Nhấn giữ và kéo do DragController xử lý; ở đây chỉ nhận bấm.
        view.setOnClickListener { host.onAppClick(app, binding.ivIcon) }
        view.isLongClickable = false
        binding.ivRemove.setOnClickListener { host.onRemoveBadgeClick(app) }
    }

    /** Vẽ nội dung widget; vừa áp dụng hoặc bỏ theme thì thay view nội dung cho đúng giao diện. */
    private fun renderWidget(
        view: View,
        binding: ItemLauncherWidgetBinding,
        widget: HomeWidget,
        size: WidgetSize,
        snapshot: WidgetSnapshot,
    ) {
        val isThemed = snapshot.themeOf(widget.key, size) != null
        (view as? WidgetCellLayout)?.aspect = HomeWidgetViews.aspectOf(size, isThemed)
        val container = binding.widgetContent
        if (container.getChildAt(0) is ThemedWidgetView != isThemed) {
            container.removeAllViews()
            container.addView(
                if (isThemed) {
                    ThemedWidgetView(container.context, widget.kind)
                } else {
                    HomeWidgetViews.createContent(container.context, widget.kind)
                },
            )
        }
        (container.getChildAt(0) as? HomeWidgetContent)?.render(snapshot, size, widget.key)
    }

    /** Đổ dữ liệu vào ô widget; dấu trừ, hiệu ứng lắc và ô chọn giống ô app. */
    private fun bindWidget(view: View, cell: Cell.Widget, style: CellStyle) {
        val binding = widgetBindingOf(view) ?: return
        val widget = cell.widget
        val size = WidgetSize.of(cell.item)
        view.setTag(R.id.launcher_item_key, widget.key)
        view.visibility = View.VISIBLE
        view.alpha = if (widget.key == host.hiddenKey) 0f else 1f
        renderWidget(view, binding, widget, size, host.widgetSnapshot)

        binding.tvWidgetLabel.setText(HomeWidgetViews.nameRes(widget.kind))
        binding.tvWidgetLabel.visibility = if (style.showLabel) View.VISIBLE else View.GONE
        if (binding.tvWidgetLabel.textSize != style.labelSize) {
            binding.tvWidgetLabel.setTextSize(TypedValue.COMPLEX_UNIT_PX, style.labelSize)
        }

        val editing = host.isEditMode
        binding.ivWidgetRemove.visibility = if (editing) View.VISIBLE else View.GONE
        if (editing) view.startJiggle() else view.stopJiggle()
        bindCheckbox(view, binding.ivWidgetSelect, selectable = host.isSelectMode)

        view.setOnClickListener { host.onWidgetClick(widget, binding.widgetCard) }
        view.isLongClickable = false
        binding.ivWidgetRemove.setOnClickListener { host.onWidgetRemoveClick(widget) }
    }

    /** Cách vẽ ô app: có hiện tên không, cỡ icon và cỡ chữ (px, co theo lưới đang chọn), có ô chọn không. */
    private data class CellStyle(
        val showLabel: Boolean,
        val iconSize: Int,
        val labelSize: Float,
        val selectable: Boolean,
    )

    /** Một mục cần đặt lên lưới: app hoặc widget. */
    private sealed interface Cell {
        val key: String
        val item: GridItem

        data class App(val app: LauncherApp, override val item: GridItem) : Cell {
            override val key: String get() = app.key
        }

        data class Widget(val widget: HomeWidget, override val item: GridItem) : Cell {
            override val key: String get() = widget.key
        }
    }

    companion object {
        /** Key của app hoặc widget đang nằm trong ô [view]. */
        fun keyOf(view: View): String? = view.getTag(R.id.launcher_item_key) as? String

        /** Binding nếu [view] là ô app, ngược lại null. */
        fun bindingOf(view: View): ItemLauncherAppBinding? =
            view.getTag(R.id.launcher_item_binding) as? ItemLauncherAppBinding

        /** Binding nếu [view] là ô widget, ngược lại null. */
        fun widgetBindingOf(view: View): ItemLauncherWidgetBinding? =
            view.getTag(R.id.launcher_widget_binding) as? ItemLauncherWidgetBinding

        private const val JIGGLE_DURATION = 110L
        private const val JIGGLE_VARIATION = 40L

        /** Widget to hơn icon nhiều nên lắc nhẹ hơn để không bị chói. */
        private const val WIDGET_JIGGLE_FACTOR = 0.35f

        /** Dừng hiệu ứng lắc cho toàn bộ ô đang có trong [cellLayout]. */
        fun stopAllJiggle(cellLayout: CellLayout) {
            cellLayout.children.forEach { it.stopJiggle() }
        }

        /** Bắt đầu lắc (chế độ sửa). Mỗi ô lệch nhịp ngẫu nhiên một chút để trông tự nhiên như iOS. */
        private fun View.startJiggle() {
            val running = getTag(R.id.launcher_jiggle_animator) as? ObjectAnimator
            if (running?.isStarted == true) return
            running?.cancel()
            val appContainer = bindingOf(this)?.iconContainer
            val target = appContainer ?: if (widgetBindingOf(this) != null) this else return
            val baseAngle = resources.getInteger(R.integer.launcher_jiggle_degrees).toFloat() / 10f
            val angle = if (appContainer != null) baseAngle else baseAngle * WIDGET_JIGGLE_FACTOR
            val animator = ObjectAnimator.ofFloat(target, View.ROTATION, -angle, angle).apply {
                duration = JIGGLE_DURATION + Random.nextLong(JIGGLE_VARIATION)
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                startDelay = Random.nextLong(JIGGLE_VARIATION)
                start()
            }
            setTag(R.id.launcher_jiggle_animator, animator)
        }

        /** Dừng lắc và trả ô về góc thẳng. */
        private fun View.stopJiggle() {
            (getTag(R.id.launcher_jiggle_animator) as? ObjectAnimator)?.cancel()
            setTag(R.id.launcher_jiggle_animator, null)
            bindingOf(this)?.iconContainer?.rotation = 0f
            rotation = 0f
        }
    }
}
