package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherWidgetHourBinding
import com.phamthang.launcher.databinding.WidgetLauncherWeatherBinding
import com.phamthang.launcher.domain.model.weather.HourlyWeather
import com.phamthang.launcher.domain.model.weather.WeatherStatus
import com.phamthang.launcher.domain.model.home.WidgetSize
import com.phamthang.launcher.domain.model.weather.WeatherReport

/**
 * Thời tiết: nơi, nhiệt độ, trạng thái, cao/thấp. Cỡ Vừa xếp hàng trên thành hai cột và thêm dự báo theo giờ.
 * Chưa có vị trí hoặc đang tải lần đầu thì hiện thông báo ở giữa.
 */
internal class WeatherWidgetView(context: Context) : BaseWidgetContent(context) {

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

        val expanded = size != WidgetSize.SMALL
        val large = size == WidgetSize.LARGE
        applyArrangement(expanded, large)
        val place = report.placeName ?: context.getString(R.string.launcher_weather_my_location)
        binding.tvWeatherPlace.text = place
        binding.tvWeatherPlace.setCompoundDrawablesRelativeWithIntrinsicBounds(
            0, 0, if (state.manualPlace == null) R.drawable.ic_launcher_location_small else 0, 0,
        )
        binding.tvWeatherTemp.text = context.getString(R.string.launcher_weather_degrees, report.temperature)
        binding.tvWeatherIcon.text = WidgetFormat.emoji(report.condition, report.isDay)
        binding.tvWeatherCondition.setText(WidgetFormat.conditionName(report.condition))
        binding.tvWeatherRange.text = context.getString(R.string.launcher_weather_range, report.high, report.low)

        binding.weatherHourly.visibility = if (expanded && report.hourly.isNotEmpty()) View.VISIBLE else View.GONE
        if (expanded) bindHourly(snapshot)
        binding.weatherForecastList.visibility = if (large && report.hourly.isNotEmpty()) View.VISIBLE else View.GONE
        if (large) bindForecastRows(report.hourly)
        contentDescription = "$place ${binding.tvWeatherTemp.text} ${binding.tvWeatherCondition.text}"
    }

    /** Nhỏ: mọi dòng xếp dọc. Vừa/Lớn: nơi + nhiệt độ bên trái, trạng thái + cao/thấp bên phải. */
    private fun applyArrangement(expanded: Boolean, large: Boolean) {
        val topParams = binding.weatherTop.layoutParams as LinearLayout.LayoutParams
        if (large) {
            topParams.height = LinearLayout.LayoutParams.WRAP_CONTENT
            topParams.weight = 0f
        } else {
            topParams.height = 0
            topParams.weight = 1f
        }
        binding.weatherTop.layoutParams = topParams
        binding.weatherTop.orientation = if (expanded) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        val gravity = if (expanded) Gravity.END else Gravity.START
        binding.weatherSide.gravity = gravity
        listOf(binding.tvWeatherIcon, binding.tvWeatherCondition, binding.tvWeatherRange).forEach {
            (it.layoutParams as LinearLayout.LayoutParams).gravity = gravity
        }
        binding.weatherSide.requestLayout()
    }

    /** Danh sách dự báo chi tiết cho cỡ Lớn (4×4). */
    private fun bindForecastRows(hours: List<HourlyWeather>) {
        binding.weatherForecastList.removeAllViews()
        val textColor = ContextCompat.getColor(context, R.color.launcher_text)
        val secondaryColor = ContextCompat.getColor(context, R.color.launcher_text_secondary)
        val rowPad = resources.getDimensionPixelSize(R.dimen.launcher_new_dot_padding)
        hours.take(LARGE_FORECAST_ROWS).forEachIndexed { index, hour ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, rowPad, 0, rowPad)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
            }
            val timeView = TextView(context).apply {
                text = if (index == 0) {
                    context.getString(R.string.launcher_weather_now)
                } else {
                    WidgetFormat.hour(context, hour.timeMillis)
                }
                setTextColor(secondaryColor)
                textSize = 12f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val iconView = TextView(context).apply {
                text = WidgetFormat.emoji(hour.condition, hour.isDay)
                textSize = 13f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.7f)
            }
            val condView = TextView(context).apply {
                setText(WidgetFormat.conditionName(hour.condition))
                setTextColor(secondaryColor)
                textSize = 11f
                maxLines = 1
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f)
            }
            val tempView = TextView(context).apply {
                text = context.getString(R.string.launcher_weather_degrees, hour.temperature)
                setTextColor(textColor)
                textSize = 12f
                gravity = Gravity.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.8f)
            }
            row.addView(timeView)
            row.addView(iconView)
            row.addView(condView)
            row.addView(tempView)
            binding.weatherForecastList.addView(row)
        }
    }

    private companion object {
        const val LARGE_FORECAST_ROWS = 5
    }

    /** Hàng dự báo theo giờ; ô đầu tiên là "Bây giờ". */
    private fun bindHourly(snapshot: WidgetSnapshot) {
        val hours = snapshot.weather.report?.hourly.orEmpty()
        if (hourCells.isEmpty()) {
            val inflater = LayoutInflater.from(context)
            repeat(WeatherReport.HOURLY_COUNT) {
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
