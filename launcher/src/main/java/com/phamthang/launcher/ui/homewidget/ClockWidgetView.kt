package com.phamthang.launcher.ui.homewidget

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherWidgetWorldClockBinding
import com.phamthang.launcher.databinding.WidgetLauncherClockBinding
import com.phamthang.launcher.model.WidgetSize
import java.util.TimeZone
import kotlin.math.abs

/** Đồng hồ số: giờ và ngày theo máy; cỡ Vừa thêm giờ ở ba thành phố lớn. */
class ClockWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherClockBinding.inflate(LayoutInflater.from(context), this, true)
    private val worldRows = mutableListOf<Pair<WorldCity, ItemLauncherWidgetWorldClockBinding>>()

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val now = snapshot.nowMillis
        binding.tvClockPlace.text = WidgetFormat.zoneCity()
        binding.tvClockTime.text = WidgetFormat.time(context, now)
        binding.tvClockDate.text = WidgetFormat.longDate(now)

        val medium = size == WidgetSize.MEDIUM
        binding.clockWorld.visibility = if (medium) View.VISIBLE else View.GONE
        if (!medium) return
        if (worldRows.isEmpty()) buildWorldRows()
        val local = TimeZone.getDefault()
        worldRows.forEach { (city, row) ->
            val zone = TimeZone.getTimeZone(city.zoneId)
            row.tvWorldTime.text = WidgetFormat.time(context, now, zone)
            val diffHours = (zone.getOffset(now) - local.getOffset(now)) / MILLIS_PER_HOUR
            row.tvWorldOffset.text = when {
                diffHours == 0 -> context.getString(R.string.launcher_clock_same_time)
                diffHours > 0 -> context.getString(R.string.launcher_clock_ahead, diffHours)
                else -> context.getString(R.string.launcher_clock_behind, abs(diffHours))
            }
        }
    }

    /** Tạo các dòng giờ thế giới, bỏ qua thành phố trùng múi giờ của máy. */
    private fun buildWorldRows() {
        val localId = TimeZone.getDefault().id
        val inflater = LayoutInflater.from(context)
        WORLD_CITIES.filter { it.zoneId != localId }.take(WORLD_ROWS).forEach { city ->
            val row = ItemLauncherWidgetWorldClockBinding.inflate(inflater, binding.clockWorld, false)
            row.tvWorldCity.setText(city.nameRes)
            binding.clockWorld.addView(row.root)
            worldRows.add(city to row)
        }
    }

    /** Thành phố trong danh sách giờ thế giới. */
    private data class WorldCity(val zoneId: String, val nameRes: Int)

    private companion object {
        const val WORLD_ROWS = 3
        const val MILLIS_PER_HOUR = 3_600_000

        val WORLD_CITIES = listOf(
            WorldCity("Europe/London", R.string.launcher_city_london),
            WorldCity("America/New_York", R.string.launcher_city_new_york),
            WorldCity("Asia/Tokyo", R.string.launcher_city_tokyo),
            WorldCity("Asia/Ho_Chi_Minh", R.string.launcher_city_ho_chi_minh),
        )
    }
}
