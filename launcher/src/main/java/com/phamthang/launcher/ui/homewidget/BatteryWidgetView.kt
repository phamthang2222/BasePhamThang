package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.WidgetLauncherBatteryBinding
import com.phamthang.launcher.model.WidgetSize

/** Pin của máy; cỡ Vừa thêm tên máy, phần trăm lớn và trạng thái sạc. */
class BatteryWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherBatteryBinding.inflate(LayoutInflater.from(context), this, true)

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val battery = snapshot.battery
        val known = battery.level >= 0
        val percent = if (known) context.getString(R.string.launcher_battery_percent, battery.level) else "--"
        binding.batteryRing.setLevel(battery.level.coerceAtLeast(0), battery.charging)
        binding.tvBatteryPercent.text = if (battery.charging) "⚡$percent" else percent

        val medium = size == WidgetSize.MEDIUM
        binding.batteryInfo.visibility = if (medium) View.VISIBLE else View.GONE
        binding.tvBatteryPercent.visibility = if (medium) View.GONE else View.VISIBLE
        if (medium) {
            binding.tvBatteryLevel.text = percent
            binding.tvBatteryStatus.setText(
                if (battery.charging) R.string.launcher_battery_charging else R.string.launcher_battery_not_charging
            )
        }
        contentDescription = context.getString(R.string.launcher_widget_battery) + " " + percent
    }
}
