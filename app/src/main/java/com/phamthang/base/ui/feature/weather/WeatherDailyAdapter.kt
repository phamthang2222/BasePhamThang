package com.phamthang.base.ui.feature.weather

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.R
import com.phamthang.base.databinding.ItemWeatherDailyBinding
import com.phamthang.launcher.domain.model.weather.DailyDetailPoint
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WeatherDailyAdapter :
    ListAdapter<DailyDetailPoint, WeatherDailyAdapter.DailyViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DailyViewHolder {
        val binding = ItemWeatherDailyBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return DailyViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DailyViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class DailyViewHolder(
        private val binding: ItemWeatherDailyBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: DailyDetailPoint) {
            val context = binding.root.context
            val dayFormatter = SimpleDateFormat("EEE", Locale.getDefault())
            binding.tvDay.text = dayFormatter.format(Date(item.timeMillis))
            binding.ivIcon.setImageResource(
                when (item.condition) {
                    WeatherCondition.CLEAR -> R.drawable.ic_weather_sunny
                    else -> R.drawable.ic_weather_partly_cloudy
                }
            )
            binding.tvPrecip.text = context.getString(
                R.string.weather_percent_format,
                item.precipitationProbability ?: 0
            )
            val maxStr = context.getString(R.string.weather_temp_format, item.temperatureMax)
            val minStr = context.getString(R.string.weather_temp_format, item.temperatureMin)
            binding.tvTempRange.text = context.getString(
                R.string.weather_daily_range_format,
                maxStr,
                minStr
            )
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<DailyDetailPoint>() {
        override fun areItemsTheSame(oldItem: DailyDetailPoint, newItem: DailyDetailPoint): Boolean =
            oldItem.timeMillis == newItem.timeMillis

        override fun areContentsTheSame(oldItem: DailyDetailPoint, newItem: DailyDetailPoint): Boolean =
            oldItem == newItem
    }
}
