package com.phamthang.launcher.presentation.home.menu

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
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
import androidx.core.animation.doOnCancel
import androidx.core.animation.doOnEnd
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherAppMenuRowBinding
import com.phamthang.launcher.databinding.LayoutLauncherWidgetMenuBinding
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.presentation.motion.LauncherMotion

/**
 * Menu nhấn giữ và menu của nút Sửa (Figma 30049:68287, 30049:81051, 30037:44399), thay cho PopupMenu:
 * màn Home phía sau vẫn rõ nét, chỉ phủ một lớp tối; app hoặc widget đang nhấn được "nhấc" lên trên lớp tối
 * nên vẫn sáng; bảng trắng có icon cho từng mục. Bảng tự đặt dưới icon nếu đủ chỗ, không thì đặt phía trên.
 *
 * Lớp phủ được thêm vào [root] (DragLayer), nên chạm ra ngoài bảng là đóng menu.
 */
internal class GlassContextMenu(private val root: FrameLayout) {

    /** Một dòng trong menu. [id] để nơi gọi biết mục nào được chọn. */
    data class Item(
        val id: Int,
        @StringRes val label: Int,
        @DrawableRes val icon: Int,
    )

    /** Vị trí của view được nhấn, tính theo [root]. */
    private class AnchorBounds(val left: Int, val top: Int, val width: Int, val height: Int)

    /** Chỗ đặt bảng, và bảng nằm phía nào của icon (để biết hướng "bung" ra). */
    private class Placement(val left: Int, val top: Int, val alignLeft: Boolean, val below: Boolean)

    /** Một lần mở menu (active hoặc đang thu gọn khi đóng). */
    private class Session(
        val layer: FrameLayout,
        val card: View,
        val liftedView: View?,
        val below: Boolean,
        var animator: Animator? = null,
    )

    private val resources = root.resources
    private var activeSession: Session? = null
    private val closingSessions = mutableListOf<Session>()

    val isShowing: Boolean get() = activeSession != null

    /**
     * Mở menu tại [anchor], thay cho menu đang mở nếu có.
     *
     * @param anchor view được nhấn (icon app hoặc nút).
     * @param lifted ảnh icon để "nhấc" lên trên lớp tối; null với nút thường (ví dụ nút Sửa).
     * @param minWidth chiều rộng tối thiểu của bảng; bảng rộng theo chữ dài nhất để không bị cắt khi máy đặt chữ to.
     */
    fun show(
        anchor: View,
        items: List<Item>,
        lifted: Drawable?,
        minWidth: Int = 0,
        onSelect: (Item) -> Unit,
    ) {
        dismiss(animate = false)
        if (items.isEmpty() || root.width == 0) return

        val card = createCard(items, onSelect)
        presentCard(anchor, lifted, card, naturalWidth(card).coerceAtLeast(minWidth))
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

        presentCard(anchor, lifted, card, naturalWidth(card))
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

        val session = Session(layer, card, liftedView, placement.below)
        root.addView(layer, FrameLayout.LayoutParams(MATCH, MATCH))
        activeSession = session
        animateOpen(session)
    }

    /** Đóng menu; [animate] = false khi bắt đầu kéo icon hoặc thay bằng menu khác. */
    fun dismiss(animate: Boolean = true) {
        if (!animate || !LauncherMotion.areAnimatorsEnabled(root.context)) {
            activeSession?.let {
                activeSession = null
                removeSession(it)
            }
            closingSessions.toList().forEach(::removeSession)
            return
        }

        val session = activeSession ?: return
        activeSession = null
        session.animator?.cancel()
        session.animator = null

        session.layer.isClickable = false
        session.layer.isFocusable = false
        session.card.isClickable = false
        closingSessions += session

        val endTranslationY = hiddenTranslationY(session.below)
        val animations = mutableListOf<Animator>(
            ObjectAnimator.ofFloat(session.layer, View.ALPHA, session.layer.alpha, 0f),
            ObjectAnimator.ofFloat(session.card, View.ALPHA, session.card.alpha, 0f),
            ObjectAnimator.ofFloat(session.card, View.SCALE_X, session.card.scaleX, END_SCALE),
            ObjectAnimator.ofFloat(session.card, View.SCALE_Y, session.card.scaleY, END_SCALE),
            ObjectAnimator.ofFloat(session.card, View.TRANSLATION_Y, session.card.translationY, endTranslationY),
        )
        session.liftedView?.let { icon ->
            animations += ObjectAnimator.ofFloat(icon, View.SCALE_X, icon.scaleX, 1f)
            animations += ObjectAnimator.ofFloat(icon, View.SCALE_Y, icon.scaleY, 1f)
        }
        var canceled = false
        val closeAnimator = AnimatorSet().apply {
            playTogether(animations)
            duration = LauncherMotion.MENU_CLOSE_MS
            interpolator = LauncherMotion.EXIT
            doOnCancel { canceled = true }
            doOnEnd { if (!canceled) removeSession(session) }
        }
        session.animator = closeAnimator
        closeAnimator.start()
    }

    private fun removeSession(session: Session) {
        val animator = session.animator
        session.animator = null
        animator?.cancel()
        closingSessions.remove(session)
        root.removeView(session.layer)
    }

    private fun hiddenTranslationY(below: Boolean): Float {
        val offset = SLIDE_OFFSET_DP * resources.displayMetrics.density
        return if (below) -offset else offset
    }

    /** Chiều rộng vừa đủ cho nội dung của [card]. */
    private fun naturalWidth(card: View): Int {
        val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        card.measure(unspecified, unspecified)
        return card.measuredWidth
    }

    /** Lớp tối phủ kín màn hình; chạm vào đâu ngoài bảng cũng đóng menu. */
    private fun createLayer(): FrameLayout = FrameLayout(root.context).apply {
        setBackgroundResource(R.color.launcher_dialog_scrim)
        isClickable = true
        isFocusable = true
        setOnClickListener { dismiss() }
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

    /** Vẽ một bản icon rõ nét đúng chỗ icon thật, nằm trên lớp tối nên vẫn sáng. */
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

    /** Nền hiện dần, bảng "bung" nảy nhẹ từ góc icon kèm trượt 8dp, icon phóng nhẹ. */
    private fun animateOpen(session: Session) {
        val layer = session.layer
        val card = session.card
        val liftedView = session.liftedView
        if (!LauncherMotion.areAnimatorsEnabled(root.context)) {
            layer.alpha = 1f
            card.alpha = 1f
            card.scaleX = 1f
            card.scaleY = 1f
            card.translationY = 0f
            liftedView?.scaleX = LIFT_SCALE
            liftedView?.scaleY = LIFT_SCALE
            return
        }

        val startTranslationY = hiddenTranslationY(session.below)
        layer.alpha = 0f
        card.alpha = 0f
        card.scaleX = START_SCALE
        card.scaleY = START_SCALE
        card.translationY = startTranslationY
        liftedView?.scaleX = 1f
        liftedView?.scaleY = 1f

        val animations = mutableListOf<Animator>(
            ObjectAnimator.ofFloat(layer, View.ALPHA, 0f, 1f).apply {
                duration = LauncherMotion.FADE_MS
            },
            ObjectAnimator.ofFloat(card, View.ALPHA, 0f, 1f).apply {
                duration = LauncherMotion.FADE_MS
            },
            ObjectAnimator.ofFloat(card, View.SCALE_X, START_SCALE, 1f).apply {
                duration = LauncherMotion.MENU_OPEN_MS
                interpolator = LauncherMotion.MENU_SPRING
            },
            ObjectAnimator.ofFloat(card, View.SCALE_Y, START_SCALE, 1f).apply {
                duration = LauncherMotion.MENU_OPEN_MS
                interpolator = LauncherMotion.MENU_SPRING
            },
            ObjectAnimator.ofFloat(card, View.TRANSLATION_Y, startTranslationY, 0f).apply {
                duration = LauncherMotion.MENU_OPEN_MS
                interpolator = LauncherMotion.MENU_SPRING
            },
        )
        liftedView?.let { icon ->
            animations += ObjectAnimator.ofFloat(icon, View.SCALE_X, 1f, LIFT_SCALE).apply {
                duration = LauncherMotion.MENU_OPEN_MS
                interpolator = LauncherMotion.MENU_SPRING
            }
            animations += ObjectAnimator.ofFloat(icon, View.SCALE_Y, 1f, LIFT_SCALE).apply {
                duration = LauncherMotion.MENU_OPEN_MS
                interpolator = LauncherMotion.MENU_SPRING
            }
        }
        val openAnimator = AnimatorSet().apply {
            playTogether(animations)
            doOnEnd { if (session.animator === this) session.animator = null }
        }
        session.animator = openAnimator
        openAnimator.start()
    }

    /** Bảng trắng chứa danh sách mục. */
    private fun createCard(items: List<Item>, onSelect: (Item) -> Unit): View {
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

    private fun onRowClick(card: View, item: Item, onSelect: (Item) -> Unit) {
        onCardAction(card) { onSelect(item) }
    }

    private fun onCardAction(card: View, action: () -> Unit) {
        // Menu đang đóng sau lần bấm trước: không chạy lệnh lần nữa.
        val current = activeSession ?: return
        if (current.card !== card) return
        dismiss(animate = true)
        action()
    }

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val START_SCALE = 0.78f
        const val END_SCALE = 0.84f
        const val LIFT_SCALE = 1.08f
        const val SLIDE_OFFSET_DP = 8f
        const val DISABLED_SIZE_ALPHA = 0.30f
    }
}
