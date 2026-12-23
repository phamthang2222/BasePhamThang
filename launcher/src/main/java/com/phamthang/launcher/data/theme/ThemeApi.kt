package com.phamthang.launcher.data.theme

import retrofit2.http.GET

/** API danh mục theme trên server của app: một lần gọi trả về đủ category và theme cho cả 4 tab. */
interface ThemeApi {

    /** Toàn bộ category, theo đúng thứ tự hiển thị. Không có "All" vì app tự thêm. */
    @GET("api/App92_IosLauncher/getThemes")
    suspend fun getThemes(): List<ThemeCategoryDto?>

    companion object {
        const val BASE_URL = "http://139.180.209.70/"
    }
}
