package com.phamthang.launcher.domain.repository

import com.phamthang.launcher.domain.model.weather.WeatherPlace
import com.phamthang.launcher.domain.model.weather.WeatherState
import kotlinx.coroutines.flow.StateFlow

/** Dữ liệu cho widget Thời tiết. */
interface WeatherRepository {
    /** Thời tiết mới nhất (đọc từ bộ nhớ đệm khi mở launcher, rồi cập nhật khi tải xong). */
    val state: StateFlow<WeatherState>

    /** Tải lại nếu dữ liệu đã cũ (hoặc luôn tải khi [force]). */
    suspend fun refresh(force: Boolean = false): Result<Unit>

    /** Tìm thành phố theo tên; chữ quá ngắn thì trả về danh sách trống. */
    suspend fun searchPlaces(query: String): Result<List<WeatherPlace>>

    /** Chọn thành phố cố định; null = dùng vị trí máy. Tải lại ngay sau khi đổi. */
    suspend fun setPlace(place: WeatherPlace?): Result<Unit>
}
