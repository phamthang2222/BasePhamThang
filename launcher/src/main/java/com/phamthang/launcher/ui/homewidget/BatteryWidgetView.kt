package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.WidgetLauncherBatteryBinding
import com.phamthang.launcher.model.WidgetSize

/** Pin của máy; cỡ Vừa thêm tên máy, phần trăm lớn và trạng thái sạc bên phải; cỡ Lớn xếp dọc. */
class BatteryWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherBatteryBinding.inflate(LayoutInflater.from(context), this, true)

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val battery = snapshot.battery
        val known = battery.level >= 0
        val percent = if (known) context.getString(R.string.launcher_battery_percent, battery.level) else "--"
        binding.batteryRing.setLevel(battery.level.coerceAtLeast(0), battery.charging)
        binding.tvBatteryPercent.text = if (battery.charging) "⚡$percent" else percent

        val expanded = size != WidgetSize.SMALL
        val large = size == WidgetSize.LARGE
        if (sizeChanged || binding.batteryRoot.orientation != orientationFor(large)) {
            applyArrangement(large)
        }
        binding.batteryInfo.visibility = if (expanded) View.VISIBLE else View.GONE
        binding.tvBatteryPercent.visibility = if (expanded) View.GONE else View.VISIBLE
        if (expanded) {
            binding.tvBatteryLevel.text = percent
            binding.tvBatteryStatus.setText(
                if (battery.charging) R.string.launcher_battery_charging else R.string.launcher_battery_not_charging
            )
        }
        contentDescription = context.getString(R.string.launcher_widget_battery) + " " + percent
    }

    private fun orientationFor(large: Boolean): Int =
        if (large) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL

    private fun applyArrangement(large: Boolean) {
        binding.batteryRoot.orientation = orientationFor(large)
        val ringParams = binding.batteryRingContainer.layoutParams as LinearLayout.LayoutParams
        val infoParams = binding.batteryInfo.layoutParams as LinearLayout.LayoutParams
        val gap = resources.getDimensionPixelSize(R.dimen.launcher_widget_padding_small)
        if (large) {
            ringParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            ringParams.height = 0
            ringParams.weight = 1.6f
            infoParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            infoParams.height = LinearLayout.LayoutParams.WRAP_CONTENT
            infoParams.weight = 0f
            infoParams.marginStart = 0
            infoParams.topMargin = gap
            binding.batteryInfo.gravity = Gravity.CENTER_HORIZONTAL
        } else {
            ringParams.width = 0
            ringParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            ringParams.weight = 1f
            infoParams.width = 0
            infoParams.height = LinearLayout.LayoutParams.WRAP_CONTENT
            infoParams.weight = 1.3f
            infoParams.marginStart = gap
            infoParams.topMargin = 0
            binding.batteryInfo.gravity = Gravity.START
        }
        binding.batteryRingContainer.layoutParams = ringParams
        binding.batteryInfo.layoutParams = infoParams
    }
}
