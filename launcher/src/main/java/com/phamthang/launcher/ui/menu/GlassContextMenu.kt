package com.phamthang.launcher.ui.menu

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherAppMenuRowBinding
import com.phamthang.launcher.databinding.ItemLauncherMenuRowBinding
import com.phamthang.launcher.databinding.LayoutLauncherWidgetMenuBinding
import com.phamthang.launcher.glass.GlassView
import com.phamthang.launcher.glass.HomeBlurController
import com.phamthang.launcher.glass.OverlayStyle
import com.phamthang.launcher.model.WidgetSize
import com.phamthang.launcher.ui.motion.LauncherMotion

/**
 * Menu nhấn giữ kiểu kính của iOS, thay cho PopupMenu:
 * nền phía sau tối và mờ, icon được "nhấc" lên, bảng kính tối có icon cho từng mục,
 * mục xoá màu đỏ. Riêng menu của app dùng bảng trắng theo Figma ([Style.APP]). Bảng tự đặt dưới icon nếu đủ chỗ, không thì đặt phía trên.
 *
 * Lớp phủ được thêm vào [root] (DragLayer), nên chạm ra ngoài bảng là đóng menu.
 */
class GlassContextMenu(
    private val root: FrameLayout,
    private val blurController: HomeBlurController,
) {

    /** Một dòng trong menu. [id] để nơi gọi biết mục nào được chọn; [destructive] = tô đỏ. */
    data class Item(
        val id: Int,
        @StringRes val label: Int,
        @DrawableRes val icon: Int,
        val destructive: Boolean = false,
    )

    /** Kiểu bảng menu. */
    enum class Style {
        /** Bảng kính tối, chữ bên trái, icon bên phải. */
        GLASS,

        /** Bảng trắng nhỏ, icon bên trái, chữ bên phải (menu của app, Figma 30049:68291). */
        APP,
    }

    /** Vị trí của view được nhấn, tính theo [root]. */
    private class AnchorBounds(val left: Int, val top: Int, val width: Int, val height: Int)

    /** Chỗ đặt bảng, và bảng nằm phía nào của icon (để biết hướng "bung" ra). */
    private class Placement(val left: Int, val top: Int, val alignLeft: Boolean, val below: Boolean)

    private val resources = root.resources
    private var overlay: FrameLayout? = null

    val isShowing: Boolean get() = overlay != null

    /**
     * Mở menu tại [anchor], thay cho menu đang mở nếu có.
     *
     * @param anchor view được nhấn (icon app hoặc nút).
     * @param lifted ảnh icon để "nhấc" lên trên nền mờ; null với nút thường (ví dụ nút Sửa).
     * @param style kiểu bảng menu.
     */
    fun show(
        anchor: View,
        items: List<Item>,
        lifted: Drawable?,
        style: Style = Style.GLASS,
        onSelect: (Item) -> Unit,
    ) {
        dismiss(animate = false)
        if (items.isEmpty() || root.width == 0) return

        val card = when (style) {
            Style.GLASS -> createGlassCard(items, onSelect)
            Style.APP -> createAppCard(items, onSelect)
        }
        presentCard(anchor, lifted, card, measureWidth(card, style))
    }

    /**
     * Mở menu nhấn giữ widget (Figma 30049:81051): hàng 3 nút cỡ ở trên,
     * Edit Homescreen và Remove widget ở dưới.
     */
    fun showWidgetMenu(
        anchor: View,
        lifted: Drawable?,
        currentSize: WidgetSize,
        supportedSizes: List<WidgetSize>,
        showEditHome: Boolean,
        onResize: (WidgetSize) -> Unit,
        onEditHome: () -> Unit,
        onRemove: () -> Unit,
    ) {
        dismiss(animate = false)
        if (root.width == 0) return

        val binding = LayoutLauncherWidgetMenuBinding.inflate(LayoutInflater.from(root.context), root, false)
        val card = binding.root.apply {
            elevation = resources.getDimension(R.dimen.launcher_menu_elevation)
            isClickable = true
        }
        listOf(
            WidgetSize.SMALL to binding.btnSizeSmall,
            WidgetSize.MEDIUM to binding.btnSizeMedium,
            WidgetSize.LARGE to binding.btnSizeLarge,
        ).forEach { (size, button) ->
            val supported = size in supportedSizes
            if (size == currentSize) {
                button.setBackgroundResource(R.drawable.bg_launcher_widget_size_selected)
            }
            button.isEnabled = supported
            button.alpha = if (supported) 1f else DISABLED_SIZE_ALPHA
            if (supported) {
                button.setOnClickListener { onCardAction(card) { onResize(size) } }
            }
        }
        binding.rowEditHome.visibility = if (showEditHome) View.VISIBLE else View.GONE
        binding.rowEditHome.setOnClickListener { onCardAction(card, onEditHome) }
        binding.rowRemoveWidget.setOnClickListener { onCardAction(card, onRemove) }

        val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        card.measure(unspecified, unspecified)
        presentCard(anchor, lifted, card, card.measuredWidth)
    }

    private fun presentCard(anchor: View, lifted: Drawable?, card: View, preferredWidth: Int) {
        val layer = createLayer()
        val bounds = boundsOf(anchor)
        val liftedView = lifted?.let { addLiftedIcon(layer, it, bounds) }

        val margin = resources.getDimensionPixelSize(R.dimen.launcher_menu_margin)
        val menuWidth = preferredWidth.coerceAtMost(root.width - 2 * margin)
        card.measure(
            View.MeasureSpec.makeMeasureSpec(menuWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val placement = placeCard(bounds, menuWidth, card.measuredHeight, margin)
        layer.addView(
            card,
            FrameLayout.LayoutParams(menuWidth, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = placement.left
                topMargin = placement.top
            },
        )
        card.pivotX = if (placement.alignLeft) 0f else menuWidth.toFloat()
        card.pivotY = if (placement.below) 0f else card.measuredHeight.toFloat()

        root.addView(layer, FrameLayout.LayoutParams(MATCH, MATCH))
        overlay = layer
        blurController.setBlurred(this, true)
        animateOpen(layer, card, liftedView)
    }

    /** Đóng menu; [animate] = false khi bắt đầu kéo icon hoặc thay bằng menu khác. */
    fun dismiss(animate: Boolean = true) {
        val layer = overlay ?: return
        overlay = null
        blurController.setBlurred(this, false)
        if (animate) {
            layer.isClickable = false
            layer.animate().alpha(0f).setDuration(LauncherMotion.OVERLAY_OUT_MS)
                .setInterpolator(LauncherMotion.EXIT).withEndAction { root.removeView(layer) }.start()
        } else {
            layer.animate().cancel()
            root.removeView(layer)
        }
    }

    /** Bảng kính rộng cố định; bảng của app rộng theo chữ dài nhất để không bị cắt khi máy đặt chữ to. */
    private fun measureWidth(card: View, style: Style): Int = when (style) {
        Style.GLASS -> resources.getDimensionPixelSize(R.dimen.launcher_menu_width)
        Style.APP -> {
            val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            card.measure(unspecified, unspecified)
            card.measuredWidth.coerceAtLeast(resources.getDimensionPixelSize(R.dimen.launcher_app_menu_min_width))
        }
    }

    /** Lớp phủ kín màn hình với nền tối; chạm vào đâu ngoài bảng cũng đóng menu. */
    private fun createLayer(): FrameLayout {
        val context = root.context
        val layer = FrameLayout(context).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener { dismiss() }
        }
        val scrim = GlassView(context).apply {
            cornerRadius = 0f
            strokeColor = 0
        }
        OverlayStyle.applyScrim(scrim, blurController)
        layer.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
        return layer
    }

    private fun boundsOf(anchor: View): AnchorBounds {
        val rootLocation = IntArray(2).also { root.getLocationOnScreen(it) }
        val anchorLocation = IntArray(2).also { anchor.getLocationOnScreen(it) }
        return AnchorBounds(
            left = anchorLocation[0] - rootLocation[0],
            top = anchorLocation[1] - rootLocation[1],
            width = anchor.width,
            height = anchor.height,
        )
    }

    /** Vẽ một bản icon rõ nét đúng chỗ icon thật, nằm trên nền mờ. */
    private fun addLiftedIcon(layer: FrameLayout, icon: Drawable, bounds: AnchorBounds): ImageView {
        val view = ImageView(root.context).apply {
            setImageDrawable(icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            elevation = resources.getDimension(R.dimen.launcher_drag_elevation)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val params = FrameLayout.LayoutParams(bounds.width, bounds.height).apply {
            leftMargin = bounds.left
            topMargin = bounds.top
        }
        layer.addView(view, params)
        return view
    }

    /** Đặt bảng dưới icon nếu đủ chỗ, không thì phía trên; canh theo mép icon gần cạnh màn hình hơn. */
    private fun placeCard(bounds: AnchorBounds, menuWidth: Int, menuHeight: Int, margin: Int): Placement {
        val gap = resources.getDimensionPixelSize(R.dimen.launcher_menu_gap)
        val topIfBelow = bounds.top + bounds.height + gap
        val below = topIfBelow + menuHeight <= root.height - root.paddingBottom - margin
        val top = if (below) topIfBelow else (bounds.top - gap - menuHeight).coerceAtLeast(margin)

        val alignLeft = bounds.left + bounds.width / 2 < root.width / 2
        val preferredLeft = if (alignLeft) bounds.left else bounds.left + bounds.width - menuWidth
        val left = preferredLeft.coerceIn(margin, (root.width - margin - menuWidth).coerceAtLeast(margin))
        return Placement(left, top, alignLeft, below)
    }

    /** Nền hiện dần, bảng "bung" ra từ phía icon, icon phóng nhẹ. */
    private fun animateOpen(layer: View, card: View, liftedView: View?) {
        layer.alpha = 0f
        layer.animate().alpha(1f).setDuration(LauncherMotion.FADE_MS).start()
        card.scaleX = START_SCALE
        card.scaleY = START_SCALE
        card.alpha = 0f
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(OPEN_MS)
            .setInterpolator(LauncherMotion.EMPHASIZED).start()
        liftedView?.animate()?.scaleX(LIFT_SCALE)?.scaleY(LIFT_SCALE)?.setDuration(OPEN_MS)
            ?.setInterpolator(LauncherMotion.EMPHASIZED)?.start()
    }

    /** Bảng kính chứa danh sách mục. */
    private fun createGlassCard(items: List<Item>, onSelect: (Item) -> Unit): GlassView {
        val context = root.context
        val card = GlassView(context).apply {
            cornerRadius = resources.getDimension(R.dimen.launcher_menu_radius)
            tintColor = ContextCompat.getColor(
                context,
                if (blurController.blursWallpaper) R.color.launcher_glass_menu else R.color.launcher_glass_menu_flat,
            )
            elevation = resources.getDimension(R.dimen.launcher_menu_elevation)
            isClickable = true
        }
        OverlayStyle.applyCard(card, blurController)
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
            dividerDrawable = AppCompatResources.getDrawable(context, R.drawable.divider_launcher_menu)
        }
        items.forEach { item -> list.addView(createRow(list, item) { onRowClick(card, item, onSelect) }) }
        card.addView(list, FrameLayout.LayoutParams(MATCH, ViewGroup.LayoutParams.WRAP_CONTENT))
        return card
    }

    /** Bảng trắng của menu app. */
    private fun createAppCard(items: List<Item>, onSelect: (Item) -> Unit): View {
        val context = root.context
        val paddingVertical = resources.getDimensionPixelSize(R.dimen.launcher_app_menu_padding_vertical)
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
            dividerDrawable = AppCompatResources.getDrawable(context, R.drawable.divider_launcher_app_menu)
            dividerPadding = resources.getDimensionPixelSize(R.dimen.launcher_app_menu_padding)
            setBackgroundResource(R.drawable.bg_launcher_app_menu)
            clipToOutline = true
            elevation = resources.getDimension(R.dimen.launcher_menu_elevation)
            setPadding(0, paddingVertical, 0, paddingVertical)
            isClickable = true
        }
        items.forEach { item ->
            val row = ItemLauncherAppMenuRowBinding.inflate(LayoutInflater.from(context), card, false)
            row.tvAppMenuLabel.setText(item.label)
            row.ivAppMenuIcon.setImageResource(item.icon)
            row.root.setOnClickListener { onRowClick(card, item, onSelect) }
            card.addView(row.root)
        }
        return card
    }

    /** Một dòng của bảng kính: tên và icon, mục xoá thì màu đỏ. */
    private fun createRow(list: LinearLayout, item: Item, onClick: () -> Unit): View {
        val row = ItemLauncherMenuRowBinding.inflate(LayoutInflater.from(list.context), list, false)
        val colorRes = if (item.destructive) R.color.launcher_destructive else R.color.launcher_text
        val color = ContextCompat.getColor(list.context, colorRes)
        row.tvMenuLabel.setText(item.label)
        row.tvMenuLabel.setTextColor(color)
        row.ivMenuIcon.setImageResource(item.icon)
        row.ivMenuIcon.setColorFilter(color)
        row.root.setOnClickListener { onClick() }
        return row.root
    }

    private fun onRowClick(card: View, item: Item, onSelect: (Item) -> Unit) {
        onCardAction(card) { onSelect(item) }
    }

    private fun onCardAction(card: View, action: () -> Unit) {
        // Menu đang mờ dần sau lần bấm trước: không chạy lệnh lần nữa.
        val current = overlay ?: return
        if (card.parent !== current) return
        dismiss()
        action()
    }

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val OPEN_MS = 300L
        const val START_SCALE = 0.6f
        const val LIFT_SCALE = 1.08f
        const val DISABLED_SIZE_ALPHA = 0.30f
    }
}
