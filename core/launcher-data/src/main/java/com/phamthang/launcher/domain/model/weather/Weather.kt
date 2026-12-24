package com.phamthang.launcher.domain.model.weather

/** Nhóm thời tiết rút gọn từ mã WMO của Open-Meteo, đủ để chọn biểu tượng và chữ mô tả. */
enum class WeatherCondition {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    DRIZZLE,
    RAIN,
    SNOW,
    THUNDERSTORM,
    UNKNOWN;

    companion object {
        /** Bảng mã WMO: https://open-meteo.com/en/docs (mục "WMO Weather interpretation codes"). */
        fun fromWmo(code: Int): WeatherCondition = when (code) {
            0 -> CLEAR
            1, 2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            51, 53, 55, 56, 57 -> DRIZZLE
            61, 63, 65, 66, 67, 80, 81, 82 -> RAIN
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 99 -> THUNDERSTORM
            else -> UNKNOWN
        }
    }
}

/** Một nơi để xem thời tiết: thành phố người dùng chọn hoặc vị trí của máy. */
data class WeatherPlace(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    /** Tỉnh/bang và quốc gia, chỉ để hiện trong danh sách tìm kiếm. */
    val region: String? = null,
)

/** Dự báo cho một giờ, hiện ở widget Thời tiết cỡ Vừa. */
data class HourlyWeather(
    val timeMillis: Long,
    val temperature: Int,
    val condition: WeatherCondition,
    val isDay: Boolean,
)

/** Thời tiết đã đổi sang mô hình của launcher (độ C, làm tròn). */
data class WeatherReport(
    /** Tên nơi; null nếu là vị trí máy mà không tra được tên. */
    val placeName: String?,
    val temperature: Int,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val high: Int,
    val low: Int,
    val hourly: List<HourlyWeather>,
    val fetchedAtMillis: Long,
) {
    companion object {
        /** Số giờ hiện trên widget Vừa (kể cả giờ hiện tại). */
        const val HOURLY_COUNT = 6
    }
}

/** Tình trạng dữ liệu thời tiết, để widget chọn hiện số liệu hay thông báo. */
enum class WeatherStatus {
    /** Đang tải lần đầu (chưa có dữ liệu cũ). */
    LOADING,

    /** Có số liệu mới trong [WeatherState.report]. */
    READY,

    /** Chưa chọn thành phố và chưa có quyền vị trí (hoặc không lấy được vị trí). */
    NEEDS_LOCATION,

    /** Tải lỗi; [WeatherState.report] có thể vẫn còn dữ liệu cũ. */
    ERROR,
}

/** Mọi thứ widget Thời tiết cần: tình trạng, số liệu gần nhất và nơi đang xem. */
data class WeatherState(
    val status: WeatherStatus = WeatherStatus.LOADING,
    val report: WeatherReport? = null,
    /** Thành phố người dùng chọn; null = dùng vị trí máy. */
    val manualPlace: WeatherPlace? = null,
)
