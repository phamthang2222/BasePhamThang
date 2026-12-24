package com.phamthang.launcher.domain.repository

/** Vị trí gần đúng của máy để xem thời tiết. */
internal interface DeviceLocationProvider {
    /** Đã được cấp quyền vị trí chưa. */
    fun hasPermission(): Boolean

    /** Toạ độ (vĩ độ, kinh độ); null nếu chưa có quyền hoặc máy chưa có vị trí nào. */
    suspend fun currentLocation(): Pair<Double, Double>?

    /** Tên thành phố của toạ độ; null nếu máy không tra được. */
    suspend fun placeName(latitude: Double, longitude: Double): String?
}
