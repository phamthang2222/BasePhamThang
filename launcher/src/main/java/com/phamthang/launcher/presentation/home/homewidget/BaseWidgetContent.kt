package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.home.WidgetSize

/** Nội dung bên trong thẻ kính của một widget. */
interface HomeWidgetContent {
    /** Vẽ lại theo dữ liệu [snapshot] ở cỡ [size]. */
    fun render(snapshot: WidgetSnapshot, size: WidgetSize, widgetKey: String? = null)
}

/**
 * Lớp cơ sở cho nội dung widget: co giãn mọi chữ theo chiều cao widget (so với
 * [R.dimen.launcher_widget_reference_height]) để widget trông cân đối trên mọi lưới (4x5 tới 5x7).
 */
abstract class BaseWidgetContent(context: Context) : FrameLayout(context), HomeWidgetContent {

    private var appliedScale = 1f
    private val referenceHeight = resources.getDimension(R.dimen.launcher_widget_reference_height)

    protected var currentSize: WidgetSize = WidgetSize.SMALL
        private set

    protected var currentWidgetKey: String? = null
        private set

    final override fun render(snapshot: WidgetSnapshot, size: WidgetSize, widgetKey: String?) {
        val sizeChanged = size != currentSize
        currentSize = size
        currentWidgetKey = widgetKey
        onRender(snapshot, size, sizeChanged)
        applyTextScale(this, appliedScale)
    }

    /** Lớp con đổ dữ liệu vào view. [sizeChanged] = true khi vừa đổi giữa Nhỏ và Vừa, cần xếp lại bố cục. */
    protected abstract fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (h <= 0) return
        val scale = (h / referenceHeight).coerceIn(MIN_SCALE, MAX_SCALE)
        if (scale == appliedScale) return
        appliedScale = scale
        // Đang trong lượt layout: đổi cỡ chữ ở lượt sau.
        post { applyTextScale(this, appliedScale) }
    }

    /** Đổi cỡ mọi chữ bên trong [view]; cỡ gốc được nhớ trong tag để nhân tỉ lệ nhiều lần không bị cộng dồn. */
    private fun applyTextScale(view: View, scale: Float) {
        if (view is TextView) {
            val base = view.getTag(R.id.launcher_widget_text_size) as? Float
                ?: view.textSize.also { view.setTag(R.id.launcher_widget_text_size, it) }
            val target = base * scale
            if (view.textSize != target) view.setTextSize(TypedValue.COMPLEX_UNIT_PX, target)
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) applyTextScale(view.getChildAt(i), scale)
        }
    }

    private companion object {
        const val MIN_SCALE = 0.62f
        const val MAX_SCALE = 1.2f
    }
}
