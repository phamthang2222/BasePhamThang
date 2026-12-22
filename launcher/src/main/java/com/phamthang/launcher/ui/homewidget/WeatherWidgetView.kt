package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherWidgetHourBinding
import com.phamthang.launcher.databinding.WidgetLauncherWeatherBinding
import com.phamthang.launcher.model.WeatherStatus
import com.phamthang.launcher.model.WidgetSize
import com.phamthang.launcher.utils.WeatherMapper

/**
 * Thời tiết: nơi, nhiệt độ, trạng thái, cao/thấp. Cỡ Vừa xếp hàng trên thành hai cột và thêm dự báo theo giờ.
 * Chưa có vị trí hoặc đang tải lần đầu thì hiện thông báo ở giữa.
 */
class WeatherWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherWeatherBinding.inflate(LayoutInflater.from(context), this, true)
    private val hourCells = mutableListOf<ItemLauncherWidgetHourBinding>()

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val state = snapshot.weather
        val report = state.report
        if (report == null) {
            binding.weatherContent.visibility = View.INVISIBLE
            binding.tvWeatherMessage.visibility = View.VISIBLE
            binding.tvWeatherMessage.setText(
                when (state.status) {
                    WeatherStatus.NEEDS_LOCATION -> R.string.launcher_weather_needs_location
                    WeatherStatus.ERROR -> R.string.launcher_weather_failed
                    else -> R.string.launcher_weather_loading
                }
            )
            contentDescription = binding.tvWeatherMessage.text
            return
        }
        binding.weatherContent.visibility = View.VISIBLE
        binding.tvWeatherMessage.visibility = View.GONE

        val medium = size == WidgetSize.MEDIUM
        applyArrangement(medium)
        val place = report.placeName ?: context.getString(R.string.launcher_weather_my_location)
        binding.tvWeatherPlace.text = place
        binding.tvWeatherPlace.setCompoundDrawablesRelativeWithIntrinsicBounds(
            0, 0, if (state.manualPlace == null) R.drawable.ic_launcher_location_small else 0, 0,
        )
        binding.tvWeatherTemp.text = context.getString(R.string.launcher_weather_degrees, report.temperature)
        binding.tvWeatherIcon.text = WidgetFormat.emoji(report.condition, report.isDay)
        binding.tvWeatherCondition.setText(WidgetFormat.conditionName(report.condition))
        binding.tvWeatherRange.text = context.getString(R.string.launcher_weather_range, report.high, report.low)

        binding.weatherHourly.visibility = if (medium && report.hourly.isNotEmpty()) View.VISIBLE else View.GONE
        if (medium) bindHourly(snapshot)
        contentDescription = "$place ${binding.tvWeatherTemp.text} ${binding.tvWeatherCondition.text}"
    }

    /** Nhỏ: mọi dòng xếp dọc. Vừa: nơi + nhiệt độ bên trái, trạng thái + cao/thấp bên phải. */
    private fun applyArrangement(medium: Boolean) {
        binding.weatherTop.orientation = if (medium) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        val gravity = if (medium) Gravity.END else Gravity.START
        binding.weatherSide.gravity = gravity
        listOf(binding.tvWeatherIcon, binding.tvWeatherCondition, binding.tvWeatherRange).forEach {
            (it.layoutParams as LinearLayout.LayoutParams).gravity = gravity
        }
        binding.weatherSide.requestLayout()
    }

    /** Hàng dự báo theo giờ; ô đầu tiên là "Bây giờ". */
    private fun bindHourly(snapshot: WidgetSnapshot) {
        val hours = snapshot.weather.report?.hourly.orEmpty()
        if (hourCells.isEmpty()) {
            val inflater = LayoutInflater.from(context)
            repeat(WeatherMapper.HOURLY_COUNT) {
                val cell = ItemLauncherWidgetHourBinding.inflate(inflater, binding.weatherHourly, false)
                binding.weatherHourly.addView(cell.root)
                hourCells.add(cell)
            }
        }
        hourCells.forEachIndexed { index, cell ->
            val hour = hours.getOrNull(index)
            cell.root.visibility = if (hour == null) View.INVISIBLE else View.VISIBLE
            if (hour == null) return@forEachIndexed
            cell.tvHourTime.text = if (index == 0) {
                context.getString(R.string.launcher_weather_now)
            } else {
                WidgetFormat.hour(context, hour.timeMillis)
            }
            cell.tvHourIcon.text = WidgetFormat.emoji(hour.condition, hour.isDay)
            cell.tvHourTemp.text = context.getString(R.string.launcher_weather_degrees, hour.temperature)
        }
    }
}
