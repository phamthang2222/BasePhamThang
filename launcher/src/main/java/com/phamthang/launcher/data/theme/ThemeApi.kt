package com.phamthang.launcher.data.theme

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Streaming
import retrofit2.http.Url

/** API danh mục theme trên server của app: một lần gọi trả về đủ category và theme cho cả 4 tab. */
interface ThemeApi {

    /** Toàn bộ category, theo đúng thứ tự hiển thị. Không có "All" vì app tự thêm. */
    @GET("api/App92_IosLauncher/getThemes")
    suspend fun getThemes(): List<ThemeCategoryDto?>

    /** Tải một ảnh theo link đầy đủ [url]; đọc dần thay vì nạp cả ảnh vào bộ nhớ. */
    @Streaming
    @GET
    suspend fun downloadImage(@Url url: String): ResponseBody

    companion object {
        const val BASE_URL = "http://139.180.209.70/"
    }
}
