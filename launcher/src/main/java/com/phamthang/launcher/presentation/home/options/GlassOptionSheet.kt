package com.phamthang.launcher.presentation.home.options

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherOptionTileBinding
import com.phamthang.launcher.databinding.ViewLauncherOptionSheetBinding
import com.phamthang.launcher.presentation.glass.HomeBlurController
import com.phamthang.launcher.presentation.glass.OverlayStyle

/**
 * Bảng tuỳ chọn kính trượt lên từ dưới, dùng chung cho Lưới, Hiệu ứng chuyển trang và Thêm widget:
 * tiêu đề, dòng gợi ý, nhóm nút tuỳ chọn (ví dụ Nhỏ / Vừa) và hàng ô xem trước cuộn ngang.
 */
internal class GlassOptionSheet(
    private val root: FrameLayout,
    private val blurController: HomeBlurController,
) {

    /**
     * Một lựa chọn: [createPreview] tạo view xem trước kích thước [previewWidth]x[previewHeight] (px).
     * [selected] = đang dùng, được viền xanh.
     */
    data class Option(
        val id: String,
        val label: CharSequence,
        val previewWidth: Int,
        val previewHeight: Int,
        val selected: Boolean = false,
        val createPreview: (Context) -> View,
    )

    /** Nhóm nút phía trên hàng lựa chọn; đổi nút thì [optionsFor] dựng lại hàng lựa chọn. */
    data class Segments(
        val labels: List<CharSequence>,
        val selected: Int,
        val optionsFor: (Int) -> List<Option>,
    )

    private var binding: ViewLauncherOptionSheetBinding? = null

    val isShowing: Boolean get() = binding != null

    /**
     * Mở bảng, thay cho bảng đang mở nếu có. Chọn xong bảng tự đóng rồi mới gọi [onSelect].
     *
     * @param bottomInset phần đáy bị thanh điều hướng che (px).
     * @param segments có thì hàng lựa chọn lấy từ đây, bỏ qua [options].
     */
    fun show(
        title: CharSequence,
        hint: CharSequence?,
        bottomInset: Int,
        options: List<Option>,
        onSelect: (Option) -> Unit,
        segments: Segments? = null,
    ) {
        if (isShowing) dismiss(animate = false)
        val context = root.context
        val view = ViewLauncherOptionSheetBinding.inflate(LayoutInflater.from(context), root, false)
        OverlayStyle.applyScrim(view.sheetBackdrop, blurController)
        OverlayStyle.applyCard(view.sheetCard, blurController)
        (view.sheetCard.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin += bottomInset
        view.root.setOnClickListener { dismiss() }
        view.sheetTitle.text = title
        view.sheetHint.text = hint
        view.sheetHint.visibility = if (hint.isNullOrEmpty()) View.GONE else View.VISIBLE

        val select: (Option) -> Unit = { option ->
            // Bảng đang đóng sau lần chọn trước: bỏ qua lần bấm thứ hai.
            if (binding === view) {
                dismiss()
                onSelect(option)
            }
        }
        if (segments != null) {
            bindSegments(view, segments, segments.selected, select)
            fillOptions(view, segments.optionsFor(segments.selected), select)
        } else {
            fillOptions(view, options, select)
        }

        root.addView(view.root)
        binding = view
        blurController.setBlurred(this, true)

        view.root.alpha = 0f
        view.root.animate().alpha(1f).setDuration(FADE_MS).start()
        view.sheetCard.translationY = root.height / SLIDE_FRACTION
        view.sheetCard.animate().translationY(0f).setDuration(SLIDE_MS)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    /** Đóng bảng; [animate] = false khi cần thay ngay bằng bảng khác. */
    fun dismiss(animate: Boolean = true) {
        val view = binding ?: return
        binding = null
        blurController.setBlurred(this, false)
        view.root.isClickable = false
        if (animate) {
            view.root.animate().alpha(0f).setDuration(FADE_MS).withEndAction { root.removeView(view.root) }.start()
        } else {
            root.removeView(view.root)
        }
    }

    /** Vẽ nhóm nút và đánh dấu nút [selected]; bấm nút khác thì vẽ lại cả nhóm và hàng lựa chọn. */
    private fun bindSegments(
        sheet: ViewLauncherOptionSheetBinding,
        segments: Segments,
        selected: Int,
        onSelect: (Option) -> Unit,
    ) {
        val context = root.context
        val container = sheet.sheetSegments
        container.removeAllViews()
        container.visibility = View.VISIBLE
        val paddingH = context.resources.getDimensionPixelSize(R.dimen.launcher_segment_padding)
        segments.labels.forEachIndexed { index, label ->
            val button = TextView(context).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(ContextCompat.getColor(context, R.color.launcher_text))
                textSize = SEGMENT_TEXT_SP
                setPadding(paddingH, 0, paddingH, 0)
                minWidth = context.resources.getDimensionPixelSize(R.dimen.launcher_segment_min_width)
                if (index == selected) setBackgroundResource(R.drawable.bg_launcher_segment_selected)
                isSelected = index == selected
                setOnClickListener {
                    if (index == selected) return@setOnClickListener
                    bindSegments(sheet, segments, index, onSelect)
                    fillOptions(sheet, segments.optionsFor(index), onSelect)
                }
            }
            container.addView(
                button,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    context.resources.getDimensionPixelSize(R.dimen.launcher_segment_height),
                ),
            )
        }
    }

    /** Dựng lại hàng ô xem trước từ [options]. */
    private fun fillOptions(sheet: ViewLauncherOptionSheetBinding, options: List<Option>, onSelect: (Option) -> Unit) {
        val context = root.context
        val inflater = LayoutInflater.from(context)
        sheet.sheetItems.removeAllViews()
        options.forEach { option ->
            val tile = ItemLauncherOptionTileBinding.inflate(inflater, sheet.sheetItems, false)
            val preview = option.createPreview(context)
            tile.tilePreview.addView(preview, FrameLayout.LayoutParams(option.previewWidth, option.previewHeight))
            tile.tilePreview.foreground = if (option.selected) {
                ContextCompat.getDrawable(context, R.drawable.bg_launcher_option_selected)
            } else {
                null
            }
            tile.tileName.text = option.label
            tile.tileName.maxWidth = option.previewWidth + tile.tilePreview.paddingLeft + tile.tilePreview.paddingRight
            tile.root.contentDescription = option.label
            tile.root.isSelected = option.selected
            tile.root.setOnClickListener { onSelect(option) }
            sheet.sheetItems.addView(tile.root)
        }
    }

    private companion object {
        const val FADE_MS = 160L
        const val SLIDE_MS = 260L
        const val SLIDE_FRACTION = 3f
        const val SEGMENT_TEXT_SP = 13f
    }
}
