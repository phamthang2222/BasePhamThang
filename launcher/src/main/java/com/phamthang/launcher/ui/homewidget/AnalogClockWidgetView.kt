package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import com.phamthang.launcher.databinding.WidgetLauncherAnalogBinding
import com.phamthang.launcher.model.WidgetSize

/** Đồng hồ kim; cỡ Vừa thêm thứ, ngày và tháng bên phải. */
class AnalogClockWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherAnalogBinding.inflate(LayoutInflater.from(context), this, true)

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val now = snapshot.nowMillis
        binding.analogFace.timeMillis = now
        binding.analogFace.contentDescription = WidgetFormat.time(context, now)
        val medium = size == WidgetSize.MEDIUM
        binding.analogDateColumn.visibility = if (medium) View.VISIBLE else View.GONE
        if (medium) {
            binding.tvAnalogWeekday.text = WidgetFormat.weekday(now)
            binding.tvAnalogDay.text = WidgetFormat.dayOfMonth(now)
            binding.tvAnalogMonth.text = WidgetFormat.monthYear(now)
        }
    }
}
