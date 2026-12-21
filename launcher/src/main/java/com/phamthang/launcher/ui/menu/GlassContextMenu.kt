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
import com.phamthang.launcher.databinding.ItemLauncherMenuRowBinding
import com.phamthang.launcher.glass.GlassView
import com.phamthang.launcher.glass.HomeBlurController
import com.phamthang.launcher.ui.motion.LauncherMotion

/**
 * Menu nhấn giữ kiểu kính của iOS, thay cho PopupMenu:
 * nền phía sau tối và mờ, icon được "nhấc" lên, bảng kính tối có icon cho từng mục,
 * mục xoá màu đỏ. Bảng tự đặt dưới icon nếu đủ chỗ, không thì đặt phía trên.
 *
 * Lớp phủ được thêm vào [root] (DragLayer), nên chạm ra ngoài bảng là đóng menu.
 */
class GlassContextMenu(
    private val root: FrameLayout,
    private val blurController: HomeBlurController,
) {

    data class Item(
        val id: Int,
        @StringRes val label: Int,
        @DrawableRes val icon: Int,
        val destructive: Boolean = false,
    )

    private var overlay: FrameLayout? = null
    private var onDismiss: (() -> Unit)? = null

    val isShowing: Boolean get() = overlay != null

    /**
     * @param anchor view được nhấn (icon app hoặc nút).
     * @param lifted ảnh icon để "nhấc" lên trên nền mờ; null với nút thường (ví dụ nút Sửa).
     */
    fun show(
        anchor: View,
        items: List<Item>,
        lifted: Drawable?,
        onSelect: (Item) -> Unit,
        onDismiss: (() -> Unit)? = null,
    ) {
        dismiss(animate = false)
        if (items.isEmpty() || root.width == 0) return
        val context = root.context
        val res = context.resources
        val flat = !blurController.blursWallpaper

        val layer = FrameLayout(context).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener { dismiss() }
        }

        // Nền: ảnh nền mờ (máy cũ) hoặc chỉ lớp tối (Android 12+ đã có blur của hệ thống).
        val backdrop = GlassView(context).apply {
            cornerRadius = 0f
            strokeColor = 0
            tintColor = ContextCompat.getColor(
                context,
                if (flat) R.color.launcher_overlay_scrim_flat else R.color.launcher_overlay_scrim,
            )
            backdropAlpha = if (flat) FLAT_BACKDROP_ALPHA else 0f
        }
        layer.addView(backdrop, FrameLayout.LayoutParams(MATCH, MATCH))

        val rootLocation = IntArray(2).also { root.getLocationOnScreen(it) }
        val anchorLocation = IntArray(2).also { anchor.getLocationOnScreen(it) }
        val anchorLeft = anchorLocation[0] - rootLocation[0]
        val anchorTop = anchorLocation[1] - rootLocation[1]

        val liftedView = lifted?.let { drawable ->
            ImageView(context).apply {
                setImageDrawable(drawable)
                scaleType = ImageView.ScaleType.FIT_CENTER
                elevation = res.getDimension(R.dimen.launcher_drag_elevation)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }.also {
                layer.addView(
                    it,
                    FrameLayout.LayoutParams(anchor.width, anchor.height).apply {
                        leftMargin = anchorLeft
                        topMargin = anchorTop
                    },
                )
            }
        }

        val card = buildCard(items, flat, onSelect)
        val menuWidth = res.getDimensionPixelSize(R.dimen.launcher_menu_width)
            .coerceAtMost(root.width - 2 * res.getDimensionPixelSize(R.dimen.launcher_menu_margin))
        card.measure(
            View.MeasureSpec.makeMeasureSpec(menuWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val menuHeight = card.measuredHeight
        val gap = res.getDimensionPixelSize(R.dimen.launcher_menu_gap)
        val margin = res.getDimensionPixelSize(R.dimen.launcher_menu_margin)

        val belowTop = anchorTop + anchor.height + gap
        val showBelow = belowTop + menuHeight <= root.height - root.paddingBottom - margin
        val top = if (showBelow) belowTop else (anchorTop - gap - menuHeight).coerceAtLeast(margin)
        val alignLeft = anchorLeft + anchor.width / 2 < root.width / 2
        val preferredLeft = if (alignLeft) anchorLeft else anchorLeft + anchor.width - menuWidth
        val left = preferredLeft.coerceIn(margin, (root.width - margin - menuWidth).coerceAtLeast(margin))
        layer.addView(
            card,
            FrameLayout.LayoutParams(menuWidth, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = left
                topMargin = top
            },
        )

        root.addView(layer, FrameLayout.LayoutParams(MATCH, MATCH))
        overlay = layer
        this.onDismiss = onDismiss
        blurController.setBlurred(this, true)

        // Hiệu ứng: nền hiện dần, bảng "bung" ra từ phía icon, icon phóng nhẹ.
        layer.alpha = 0f
        layer.animate().alpha(1f).setDuration(LauncherMotion.FADE_MS).start()
        card.pivotX = if (alignLeft) 0f else menuWidth.toFloat()
        card.pivotY = if (showBelow) 0f else menuHeight.toFloat()
        card.scaleX = START_SCALE
        card.scaleY = START_SCALE
        card.alpha = 0f
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(OPEN_MS)
            .setInterpolator(LauncherMotion.EMPHASIZED).start()
        liftedView?.animate()?.scaleX(LIFT_SCALE)?.scaleY(LIFT_SCALE)?.setDuration(OPEN_MS)
            ?.setInterpolator(LauncherMotion.EMPHASIZED)?.start()
    }

    fun dismiss(animate: Boolean = true) {
        val layer = overlay ?: return
        overlay = null
        blurController.setBlurred(this, false)
        val callback = onDismiss
        onDismiss = null
        if (animate) {
            layer.isClickable = false
            layer.animate().alpha(0f).setDuration(LauncherMotion.OVERLAY_OUT_MS)
                .setInterpolator(LauncherMotion.EXIT).withEndAction { root.removeView(layer) }.start()
        } else {
            layer.animate().cancel()
            root.removeView(layer)
        }
        callback?.invoke()
    }

    private fun buildCard(items: List<Item>, flat: Boolean, onSelect: (Item) -> Unit): GlassView {
        val context = root.context
        val res = context.resources
        val card = GlassView(context).apply {
            cornerRadius = res.getDimension(R.dimen.launcher_menu_radius)
            tintColor = ContextCompat.getColor(
                context,
                if (flat) R.color.launcher_glass_menu_flat else R.color.launcher_glass_menu,
            )
            // Trên Android 12+ phía sau đã mờ sẵn; máy cũ thì bảng tự vẽ ảnh nền mờ.
            backdropAlpha = if (flat) 1f else 0f
            elevation = res.getDimension(R.dimen.launcher_menu_elevation)
            isClickable = true
        }
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
            dividerDrawable = AppCompatResources.getDrawable(context, R.drawable.divider_launcher_menu)
        }
        val inflater = LayoutInflater.from(context)
        val normalColor = ContextCompat.getColor(context, R.color.launcher_text)
        val destructiveColor = ContextCompat.getColor(context, R.color.launcher_destructive)
        items.forEach { item ->
            val row = ItemLauncherMenuRowBinding.inflate(inflater, list, false)
            val color = if (item.destructive) destructiveColor else normalColor
            row.tvMenuLabel.setText(item.label)
            row.tvMenuLabel.setTextColor(color)
            row.ivMenuIcon.setImageResource(item.icon)
            row.ivMenuIcon.setColorFilter(color)
            row.root.setOnClickListener {
                // Menu đang mờ dần sau lần bấm trước: không chạy lệnh lần nữa.
                val current = overlay ?: return@setOnClickListener
                if (card.parent !== current) return@setOnClickListener
                dismiss()
                onSelect(item)
            }
            list.addView(row.root)
        }
        card.addView(list, FrameLayout.LayoutParams(MATCH, ViewGroup.LayoutParams.WRAP_CONTENT))
        return card
    }

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val OPEN_MS = 300L
        const val START_SCALE = 0.6f
        const val LIFT_SCALE = 1.08f
        const val FLAT_BACKDROP_ALPHA = 0.9f
    }
}
