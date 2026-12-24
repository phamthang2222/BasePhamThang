package com.phamthang.launcher.presentation.home.homewidget

import android.content.Context
import android.text.format.DateFormat
import androidx.annotation.StringRes
import com.phamthang.launcher.R
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Định dạng giờ, ngày và biểu tượng thời tiết dùng chung cho các widget (theo ngôn ngữ và kiểu 12/24 giờ của máy). */
internal object WidgetFormat {

    /** Giờ và phút theo kiểu 12/24 giờ của máy, ở múi giờ [zone]. */
    fun time(context: Context, millis: Long, zone: TimeZone = TimeZone.getDefault()): String {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        return java.text.SimpleDateFormat(pattern, Locale.getDefault()).apply { timeZone = zone }.format(Date(millis))
    }

    /** Chỉ giờ, cho dự báo theo giờ (ví dụ "14" hoặc "2 PM"). */
    fun hour(context: Context, millis: Long): String {
        val skeleton = if (DateFormat.is24HourFormat(context)) "HH" else "ha"
        return format(skeleton, millis)
    }

    /** Ví dụ "Thứ Hai, 21 tháng 12". */
    fun longDate(millis: Long): String = format("EEEEdMMMM", millis)

    /** Ngày ngắn viết hoa cho Day widget, ví dụ "TUE, JUN 16". */
    fun shortUpperDate(millis: Long): String = shortDate(millis).uppercase(Locale.getDefault())

    /** Ngày ngắn cho Clock widget, ví dụ "Tue, Jun 16". */
    fun shortDate(millis: Long): String = format("EEEMMMd", millis)

    /** Tháng và ngày, ví dụ "Jun 16". */
    fun monthDay(millis: Long): String = format("MMMd", millis)

    /** Tên tháng viết hoa cho Calendar widget, ví dụ "JUNE". */
    fun monthUpper(millis: Long): String = format("MMMM", millis).uppercase(Locale.getDefault())

    /** Thứ viết hoa, ví dụ "THỨ HAI". */
    fun weekday(millis: Long): String = format("EEEE", millis).uppercase(Locale.getDefault())

    /** Ngày trong tháng, ví dụ "21". */
    fun dayOfMonth(millis: Long): String = format("d", millis)

    /** Tháng và năm theo ngôn ngữ máy. */
    fun monthYear(millis: Long): String = format("MMMMyyyy", millis)

    /** Định dạng theo [skeleton]; thứ tự ngày tháng tự đổi theo ngôn ngữ máy. */
    private fun format(skeleton: String, millis: Long): String {
        val locale = Locale.getDefault()
        val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
        return java.text.SimpleDateFormat(pattern, locale).format(Date(millis))
    }

    /** Tên thành phố của múi giờ máy, ví dụ "Asia/Ho_Chi_Minh" → "Ho Chi Minh". */
    fun zoneCity(zone: TimeZone = TimeZone.getDefault()): String =
        zone.id.substringAfterLast('/').replace('_', ' ')

    /** Biểu tượng thời tiết; trời quang có bản ngày và đêm. */
    fun emoji(condition: WeatherCondition, isDay: Boolean): String = when (condition) {
        WeatherCondition.CLEAR -> if (isDay) "☀️" else "🌙"
        WeatherCondition.PARTLY_CLOUDY -> if (isDay) "⛅" else "☁️"
        WeatherCondition.CLOUDY -> "☁️"
        WeatherCondition.FOG -> "🌫️"
        WeatherCondition.DRIZZLE -> "🌦️"
        WeatherCondition.RAIN -> "🌧️"
        WeatherCondition.SNOW -> "❄️"
        WeatherCondition.THUNDERSTORM -> "⛈️"
        WeatherCondition.UNKNOWN -> "🌡️"
    }

    /** Chữ mô tả thời tiết. */
    @StringRes
    fun conditionName(condition: WeatherCondition): Int = when (condition) {
        WeatherCondition.CLEAR -> R.string.launcher_weather_clear
        WeatherCondition.PARTLY_CLOUDY -> R.string.launcher_weather_partly_cloudy
        WeatherCondition.CLOUDY -> R.string.launcher_weather_cloudy
        WeatherCondition.FOG -> R.string.launcher_weather_fog
        WeatherCondition.DRIZZLE -> R.string.launcher_weather_drizzle
        WeatherCondition.RAIN -> R.string.launcher_weather_rain
        WeatherCondition.SNOW -> R.string.launcher_weather_snow
        WeatherCondition.THUNDERSTORM -> R.string.launcher_weather_thunderstorm
        WeatherCondition.UNKNOWN -> R.string.launcher_weather_unknown
    }
}
