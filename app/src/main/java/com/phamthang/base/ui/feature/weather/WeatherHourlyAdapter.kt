package com.phamthang.base.ui.feature.weather

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.R
import com.phamthang.base.databinding.ItemWeatherHourlyBinding
import com.phamthang.launcher.domain.model.weather.HourlyDetailPoint
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class WeatherHourlyAdapter :
    ListAdapter<HourlyDetailPoint, WeatherHourlyAdapter.HourlyViewHolder>(DiffCallback) {

    var utcOffsetSeconds: Int? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HourlyViewHolder {
        val binding = ItemWeatherHourlyBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return HourlyViewHolder(binding)
    }

    override fun onBindViewHolder(holder: HourlyViewHolder, position: Int) {
        holder.bind(getItem(position), utcOffsetSeconds)
    }

    class HourlyViewHolder(
        private val binding: ItemWeatherHourlyBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: HourlyDetailPoint, utcOffsetSeconds: Int?) {
            val context = binding.root.context
            val formatter = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
                utcOffsetSeconds?.let { offset ->
                    timeZone = TimeZone.getTimeZone("UTC").apply {
                        rawOffset = offset * 1000
                    }
                }
            }
            binding.tvTime.text = formatter.format(Date(item.timeMillis))
            binding.ivIcon.setImageResource(
                when (item.condition) {
                    WeatherCondition.CLEAR -> R.drawable.ic_weather_sunny
                    else -> R.drawable.ic_weather_partly_cloudy
                }
            )
            binding.tvTemp.text = context.getString(R.string.weather_temp_format, item.temperature)
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<HourlyDetailPoint>() {
        override fun areItemsTheSame(oldItem: HourlyDetailPoint, newItem: HourlyDetailPoint): Boolean =
            oldItem.timeMillis == newItem.timeMillis

        override fun areContentsTheSame(oldItem: HourlyDetailPoint, newItem: HourlyDetailPoint): Boolean =
            oldItem == newItem
    }
}
