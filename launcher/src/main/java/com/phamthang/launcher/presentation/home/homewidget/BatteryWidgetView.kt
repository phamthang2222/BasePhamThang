package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.WidgetLauncherBatteryBinding
import com.phamthang.launcher.domain.model.home.WidgetSize

/**
 * Pin của máy theo Figma:
 * - Nhỏ (2x2): vòng xanh + tia sét trên chữ % ở giữa.
 * - Vừa (4x2): vòng xanh có tia sét lớn bên trái, chữ "Battery" + % lớn bên phải.
 * - Lớn (4x4): tiêu đề "Battery" + pill trạng thái ("Charging"/"Full"/"Not charging") trên đầu, vòng % lớn ở giữa.
 */
internal class BatteryWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherBatteryBinding.inflate(LayoutInflater.from(context), this, true)

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val battery = snapshot.battery
        val known = battery.level >= 0
        val percent = if (known) context.getString(R.string.launcher_battery_percent, battery.level) else "--"
        binding.batteryRing.setLevel(battery.level.coerceAtLeast(0), battery.charging)

        if (sizeChanged || binding.batteryRoot.tag != size) {
            binding.batteryRoot.tag = size
            applyArrangement(size)
        }

        val isChargingActive = battery.charging && !battery.isFull
        when (size) {
            WidgetSize.SMALL -> {
                binding.tvBatteryPercent.text = percent
                binding.tvBatteryPercent.setTextSize(TypedValue.COMPLEX_UNIT_SP, SMALL_PERCENT_SP)
                binding.ivBatteryBoltSmall.visibility = if (battery.charging) View.VISIBLE else View.GONE
            }

            WidgetSize.MEDIUM -> {
                binding.ivBatteryBoltMedium.visibility = if (battery.charging) View.VISIBLE else View.GONE
                binding.tvBatteryLevel.text = percent
            }

            WidgetSize.LARGE -> {
                binding.tvBatteryPercent.text = percent
                binding.tvBatteryPercent.setTextSize(TypedValue.COMPLEX_UNIT_SP, LARGE_PERCENT_SP)
                val statusRes = when {
                    battery.isFull -> R.string.launcher_battery_full
                    isChargingActive -> R.string.launcher_battery_charging
                    else -> R.string.launcher_battery_not_charging
                }
                binding.tvBatteryPillStatus.setText(statusRes)
                binding.ivBatteryPillBolt.visibility = if (battery.charging) View.VISIBLE else View.GONE
                binding.batteryStatusPill.setBackgroundResource(
                    if (battery.charging) {
                        R.drawable.bg_widget_battery_pill_charging
                    } else {
                        R.drawable.bg_widget_battery_pill_idle
                    },
                )
                binding.tvBatteryPillStatus.setTextColor(
                    if (battery.charging) COLOR_PILL_CHARGING else COLOR_PILL_IDLE,
                )
            }
        }

        contentDescription = context.getString(R.string.launcher_widget_battery) + " " + percent
    }

    private fun applyArrangement(size: WidgetSize) {
        val isLarge = size == WidgetSize.LARGE
        val isMedium = size == WidgetSize.MEDIUM
        binding.batteryRoot.orientation = if (isLarge) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        binding.batteryLargeHeader.visibility = if (isLarge) View.VISIBLE else View.GONE

        val bodyParams = binding.batteryBody.layoutParams as LinearLayout.LayoutParams
        val ringParams = binding.batteryRingContainer.layoutParams as LinearLayout.LayoutParams
        if (isLarge) {
            bodyParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            bodyParams.height = 0
            bodyParams.weight = 1f
            bodyParams.topMargin = resources.getDimensionPixelSize(R.dimen.launcher_widget_padding_small)
            ringParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            ringParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            ringParams.weight = 1f
        } else {
            bodyParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            bodyParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            bodyParams.weight = 0f
            bodyParams.topMargin = 0
            ringParams.width = if (isMedium) 0 else LinearLayout.LayoutParams.MATCH_PARENT
            ringParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            ringParams.weight = 1f
        }
        binding.batteryBody.layoutParams = bodyParams
        binding.batteryRingContainer.layoutParams = ringParams

        binding.batteryInnerStack.visibility = if (isMedium) View.GONE else View.VISIBLE
        binding.ivBatteryBoltSmall.visibility = if (size == WidgetSize.SMALL) View.VISIBLE else View.GONE
        binding.ivBatteryBoltMedium.visibility = if (isMedium) View.VISIBLE else View.GONE
        binding.batteryInfo.visibility = if (isMedium) View.VISIBLE else View.GONE
    }

    private companion object {
        const val SMALL_PERCENT_SP = 24f
        const val LARGE_PERCENT_SP = 32f
        val COLOR_PILL_CHARGING = Color.parseColor("#89F59A")
        val COLOR_PILL_IDLE = Color.parseColor("#9FB0A8")
    }
}
