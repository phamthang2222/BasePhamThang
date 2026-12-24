package com.phamthang.launcher.data.local.file

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.IOException
import com.phamthang.launcher.data.remote.theme.ThemeCategoryDto

/**
 * Lưu bản JSON theme tải thành công gần nhất vào [file] để mất mạng vẫn mở được danh sách.
 * Lưu DTO thay vì model của app, nên khi app hiểu thêm key mới thì bản lưu cũ vẫn dùng được.
 */
internal class ThemeJsonCache(
    fileProvider: () -> File,
    private val gson: Gson,
) {
    constructor(file: File, gson: Gson) : this({ file }, gson)

    private val file: File by lazy(fileProvider)

    /** Đọc bản đã lưu; danh sách rỗng nếu chưa từng lưu hoặc file bị hỏng. */
    fun read(): List<ThemeCategoryDto?> = runCatching {
        if (!file.exists()) return@runCatching emptyList()
        val type = object : TypeToken<List<ThemeCategoryDto?>>() {}.type
        gson.fromJson<List<ThemeCategoryDto?>?>(file.readText(), type).orEmpty()
    }.getOrDefault(emptyList())

    /** Ghi ra file tạm rồi mới đổi tên, để app bị tắt giữa chừng không làm hỏng bản cũ. */
    fun write(categories: List<ThemeCategoryDto?>): Result<Unit> = runCatching {
        file.parentFile?.mkdirs()
        val temp = File(file.path + TEMP_SUFFIX)
        temp.writeText(gson.toJson(categories))
        if (!temp.renameTo(file)) throw IOException("Cannot replace theme cache")
    }

    private companion object {
        const val TEMP_SUFFIX = ".tmp"
    }
}
