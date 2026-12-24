package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.ItemLauncherWidgetWorldClockBinding
import com.phamthang.launcher.databinding.WidgetLauncherClockBinding
import com.phamthang.launcher.domain.model.home.WidgetSize
import java.util.TimeZone
import kotlin.math.abs

/** Đồng hồ số: giờ và ngày theo máy; cỡ Vừa/Lớn thêm giờ ở các thành phố lớn. */
internal class ClockWidgetView(context: Context) : BaseWidgetContent(context) {

    private val binding = WidgetLauncherClockBinding.inflate(LayoutInflater.from(context), this, true)
    private val worldRows = mutableListOf<Pair<WorldCity, ItemLauncherWidgetWorldClockBinding>>()

    override fun onRender(snapshot: WidgetSnapshot, size: WidgetSize, sizeChanged: Boolean) {
        val now = snapshot.nowMillis
        binding.tvClockPlace.text = WidgetFormat.zoneCity()
        binding.tvClockTime.text = WidgetFormat.time(context, now)
        binding.tvClockDate.text = WidgetFormat.shortUpperDate(now)

        val expanded = size != WidgetSize.SMALL
        val large = size == WidgetSize.LARGE
        binding.tvClockPlace.visibility = if (expanded) View.VISIBLE else View.GONE
        if (sizeChanged || binding.clockRoot.orientation != orientationFor(large)) {
            applyArrangement(large)
        }
        binding.clockWorld.visibility = if (expanded) View.VISIBLE else View.GONE
        if (!expanded) return
        if (worldRows.isEmpty()) buildWorldRows()
        val local = TimeZone.getDefault()
        val visibleCount = if (large) LARGE_WORLD_ROWS else MEDIUM_WORLD_ROWS
        worldRows.forEachIndexed { index, (city, row) ->
            row.root.visibility = if (index < visibleCount) View.VISIBLE else View.GONE
            if (index >= visibleCount) return@forEachIndexed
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

    private fun orientationFor(large: Boolean): Int =
        if (large) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL

    private fun applyArrangement(large: Boolean) {
        binding.clockRoot.orientation = orientationFor(large)
        val mainParams = binding.clockMain.layoutParams as LinearLayout.LayoutParams
        val worldParams = binding.clockWorld.layoutParams as LinearLayout.LayoutParams
        val gap = resources.getDimensionPixelSize(R.dimen.launcher_widget_padding_small)
        if (large) {
            mainParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            mainParams.height = LinearLayout.LayoutParams.WRAP_CONTENT
            mainParams.weight = 0f
            binding.clockMain.gravity = Gravity.START
            worldParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            worldParams.height = 0
            worldParams.weight = 1f
            worldParams.marginStart = 0
            worldParams.topMargin = gap
        } else {
            mainParams.width = 0
            mainParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            mainParams.weight = 1f
            binding.clockMain.gravity = Gravity.CENTER_VERTICAL
            worldParams.width = 0
            worldParams.height = LinearLayout.LayoutParams.MATCH_PARENT
            worldParams.weight = 1f
            worldParams.marginStart = gap
            worldParams.topMargin = 0
        }
        binding.clockMain.layoutParams = mainParams
        binding.clockWorld.layoutParams = worldParams
    }

    /** Tạo các dòng giờ thế giới, bỏ qua thành phố trùng múi giờ của máy. */
    private fun buildWorldRows() {
        val localId = TimeZone.getDefault().id
        val inflater = LayoutInflater.from(context)
        WORLD_CITIES.filter { it.zoneId != localId }.take(LARGE_WORLD_ROWS).forEach { city ->
            val row = ItemLauncherWidgetWorldClockBinding.inflate(inflater, binding.clockWorld, false)
            row.tvWorldCity.setText(city.nameRes)
            binding.clockWorld.addView(row.root)
            worldRows.add(city to row)
        }
    }

    /** Thành phố trong danh sách giờ thế giới. */
    private data class WorldCity(val zoneId: String, val nameRes: Int)

    private companion object {
        const val MEDIUM_WORLD_ROWS = 3
        const val LARGE_WORLD_ROWS = 4
        const val MILLIS_PER_HOUR = 3_600_000

        val WORLD_CITIES = listOf(
            WorldCity("Europe/London", R.string.launcher_city_london),
            WorldCity("America/New_York", R.string.launcher_city_new_york),
            WorldCity("Asia/Tokyo", R.string.launcher_city_tokyo),
            WorldCity("Asia/Ho_Chi_Minh", R.string.launcher_city_ho_chi_minh),
            WorldCity("Europe/Paris", R.string.launcher_city_london),
        ).distinctBy { it.zoneId }
    }
}
