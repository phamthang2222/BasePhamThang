package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.doAfterTextChanged
import com.phamthang.launcher.R
import com.phamthang.launcher.databinding.DialogLauncherWeatherPlaceBinding
import com.phamthang.launcher.domain.model.weather.WeatherPlace
import com.phamthang.launcher.presentation.home.state.PlaceSearchState

/**
 * Hộp thoại chọn vị trí cho widget Thời tiết: "Dùng vị trí hiện tại" hoặc gõ tên thành phố để tìm.
 * Kết quả tìm do ViewModel cung cấp qua [update].
 */
internal class WeatherPlaceDialog(
    private val context: Context,
    private val onSearch: (String) -> Unit,
    private val onPick: (WeatherPlace) -> Unit,
    private val onUseDeviceLocation: () -> Unit,
    private val onClosed: () -> Unit,
) {
    private var dialog: AlertDialog? = null
    private var binding: DialogLauncherWeatherPlaceBinding? = null
    private var places: List<WeatherPlace> = emptyList()
    private var adapter: ArrayAdapter<String>? = null

    val isShowing: Boolean get() = dialog?.isShowing == true

    /** Mở hộp thoại; không làm gì nếu đang mở. */
    fun show() {
        if (isShowing) return
        val view = DialogLauncherWeatherPlaceBinding.inflate(LayoutInflater.from(context))
        adapter = object : ArrayAdapter<String>(context, android.R.layout.simple_list_item_2, android.R.id.text1) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = super.getView(position, convertView, parent)
                val place = places.getOrNull(position)
                row.findViewById<TextView>(android.R.id.text1)?.text = place?.name
                row.findViewById<TextView>(android.R.id.text2)?.text = place?.region.orEmpty()
                return row
            }
        }.also { view.lvPlaces.adapter = it }
        view.lvPlaces.setOnItemClickListener { _, _, position, _ ->
            places.getOrNull(position)?.let { place ->
                onPick(place)
                dismiss()
            }
        }
        view.btnUseDeviceLocation.setOnClickListener {
            onUseDeviceLocation()
            dismiss()
        }
        view.edtPlaceSearch.doAfterTextChanged { onSearch(it?.toString().orEmpty()) }
        binding = view
        dialog = AlertDialog.Builder(context)
            .setTitle(R.string.launcher_weather_choose_place)
            .setView(view.root)
            .setNegativeButton(R.string.launcher_cancel, null)
            .setOnDismissListener {
                binding = null
                dialog = null
                onClosed()
            }
            .show()
    }

    /** Đóng hộp thoại; [onClosed] được gọi sau đó. */
    fun dismiss() {
        dialog?.dismiss()
    }

    /** Hiện kết quả tìm và dòng trạng thái (đang tìm, lỗi, không có kết quả). */
    fun update(state: PlaceSearchState) {
        val view = binding ?: return
        places = state.results
        adapter?.let { list ->
            list.clear()
            list.addAll(state.results.map { it.name })
            list.notifyDataSetChanged()
        }
        val status = when {
            state.isLoading -> context.getString(R.string.launcher_weather_searching)
            state.failed -> context.getString(R.string.launcher_weather_search_failed)
            state.query.length >= MIN_QUERY && state.results.isEmpty() -> context.getString(R.string.launcher_no_results)
            else -> null
        }
        view.tvPlaceStatus.text = status
        view.tvPlaceStatus.visibility = if (status == null) View.GONE else View.VISIBLE
    }

    private companion object {
        const val MIN_QUERY = 2
    }
}
