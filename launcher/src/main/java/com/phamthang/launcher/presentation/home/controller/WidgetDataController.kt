package com.phamthang.launcher.presentation.home.controller

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.home.HomeWidget
import com.phamthang.launcher.domain.model.home.WidgetKind
import com.phamthang.launcher.presentation.navigation.LauncherNavigator
import com.phamthang.launcher.presentation.home.state.LauncherUiState
import com.phamthang.launcher.presentation.home.LauncherViewModel
import com.phamthang.launcher.presentation.home.state.PlaceSearchState
import com.phamthang.launcher.presentation.home.homewidget.WeatherPlaceDialog

/**
 * Lo phần "widget lấy dữ liệu từ đâu": xin quyền Lịch, chọn thành phố hoặc xin quyền vị trí cho Thời tiết,
 * và mở đúng app hoặc màn hình khi chạm vào widget.
 *
 * Phải tạo trong onCreate vì có đăng ký xin quyền (Android bắt buộc đăng ký trước khi Activity STARTED).
 */
internal class WidgetDataController(
    private val activity: ComponentActivity,
    private val viewModel: LauncherViewModel,
    private val externalApps: ExternalAppLauncher,
    private val navigator: LauncherNavigator,
    private val currentState: () -> LauncherUiState.Ready?,
    private val onPickPhoto: (String) -> Unit = {},
) {
    private var weatherPlaceDialog: WeatherPlaceDialog? = null

    /** Quyền vị trí gần đúng cho widget Thời tiết. */
    private val locationPermission =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                viewModel.setWeatherPlace(null)
            } else {
                externalApps.showToast(R.string.launcher_weather_location_denied)
            }
        }

    /** Quyền đọc lịch cho widget Lịch. */
    private val calendarPermission =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refreshCalendar() }

    /** Chạm vào widget khi không ở chế độ sửa. */
    fun open(widget: HomeWidget) {
        when (widget.kind) {
            WidgetKind.CLOCK, WidgetKind.ANALOG_CLOCK -> externalApps.openAlarms()
            WidgetKind.WEATHER -> navigator.openWeather(activity)
            WidgetKind.CALENDAR ->
                if (currentState()?.calendar?.hasPermission == true) externalApps.openCalendarToday() else requestCalendar()
            WidgetKind.BATTERY -> externalApps.openBatterySettings()
            WidgetKind.PHOTO -> onPickPhoto(widget.key)
            WidgetKind.APP_SUGGESTIONS -> Unit
        }
    }

    /** Vừa thêm widget: nếu còn thiếu thành phố hoặc quyền thì hỏi luôn để widget có dữ liệu. */
    fun requestMissingData(kind: WidgetKind) {
        val state = currentState() ?: return
        when {
            kind == WidgetKind.WEATHER && state.weather.manualPlace == null && !hasLocationPermission() ->
                showWeatherPlaceDialog()
            kind == WidgetKind.CALENDAR && !state.calendar.hasPermission -> requestCalendar()
        }
    }

    /** Hộp thoại "Dùng vị trí hiện tại" hoặc gõ tên thành phố. */
    fun showWeatherPlaceDialog() {
        if (weatherPlaceDialog?.isShowing == true) return
        val dialog = WeatherPlaceDialog(
            context = activity,
            onSearch = viewModel::searchWeatherPlaces,
            onPick = viewModel::setWeatherPlace,
            onUseDeviceLocation = ::useDeviceLocation,
            onClosed = {
                weatherPlaceDialog = null
                viewModel.clearPlaceSearch()
            },
        )
        weatherPlaceDialog = dialog
        dialog.show()
        dialog.update(currentState()?.placeSearch ?: PlaceSearchState())
    }

    /** Có kết quả tìm thành phố mới: đưa vào hộp thoại nếu đang mở. */
    fun onPlaceSearchChanged(search: PlaceSearchState) {
        weatherPlaceDialog?.update(search)
    }

    /** Chọn "Dùng vị trí hiện tại": có quyền rồi thì dùng luôn, chưa có thì xin. */
    private fun useDeviceLocation() {
        if (hasLocationPermission()) {
            viewModel.setWeatherPlace(null)
        } else {
            locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    private fun requestCalendar() = calendarPermission.launch(Manifest.permission.READ_CALENDAR)

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
}
