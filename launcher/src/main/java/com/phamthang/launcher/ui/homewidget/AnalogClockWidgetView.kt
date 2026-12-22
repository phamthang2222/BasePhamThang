package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.WidgetLauncherAnalogBinding
import com.phamthang.launcher.model.WidgetSize

/** Đồng hồ kim; cỡ Vừa thêm thứ, ngày và tháng bên phải; cỡ Lớn xếp mặt đồng hồ phía trên. */
class AnalogClockWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherAnalogBinding.inflate(LayoutInflater.from(context), this, true)

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val now = snapshot.nowMillis
        binding.analogFace.timeMillis = now
        binding.analogFace.contentDescription = WidgetFormat.time(context, now)
        val expanded = size != WidgetSize.SMALL
        val large = size == WidgetSize.LARGE
        if (sizeChanged || binding.analogRoot.orientation != orientationFor(large)) {
            applyArrangement(large)
        }
        binding.analogDateColumn.visibility = if (expanded) View.VISIBLE else View.GONE
        if (expanded) {
            binding.tvAnalogWeekday.text = WidgetFormat.weekday(now)
            binding.tvAnalogDay.text = WidgetFormat.dayOfMonth(now)
            binding.tvAnalogMonth.text = WidgetFormat.monthYear(now)
        }
    }

    private fun orientationFor(large: Boolean): Int =
        if (large) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL

    private fun applyArrangement(large: Boolean) {
        binding.analogRoot.orientation = orientationFor(large)
        val faceParams = binding.analogFace.layoutParams as LinearLayout.LayoutParams
        val dateParams = binding.analogDateColumn.layoutParams as LinearLayout.LayoutParams
        val gap = resources.getDimensionPixelSize(R.dimen.launcher_widget_padding_small)
        if (large) {
            faceParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            faceParams.height = 0
            faceParams.weight = 1.6f
            dateParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            dateParams.height = LinearLayout.LayoutParams.WRAP_CONTENT
            dateParams.weight = 0f
            dateParams.marginStart = 0
            dateParams.topMargin = gap
            binding.analogDateColumn.gravity = Gravity.CENTER_HORIZONTAL
        } else {
            faceParams.width = 0
            faceParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            faceParams.weight = 1f
            dateParams.width = 0
            dateParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            dateParams.weight = 1f
            dateParams.marginStart = gap
            dateParams.topMargin = 0
            binding.analogDateColumn.gravity = Gravity.CENTER_VERTICAL
        }
        binding.analogFace.layoutParams = faceParams
        binding.analogDateColumn.layoutParams = dateParams
    }
}
