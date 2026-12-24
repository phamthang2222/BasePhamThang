package com.phamthang.launcher.data.local.prefs

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import com.phamthang.launcher.domain.model.theme.WidgetThemeRef
import com.phamthang.launcher.domain.model.theme.WidgetColors

/** Chuyển theme của từng widget trên Home (key widget -> theme) thành chuỗi JSON để lưu, và ngược lại. */
internal object WidgetThemeJson {

    private val defaultGson: Gson by lazy { Gson() }

    fun encode(themes: Map<String, WidgetThemeRef>, gson: Gson = defaultGson): String = gson.toJson(
        themes.mapValues { (_, ref) ->
            WidgetThemeRefDto(
                themeId = ref.themeId,
                version = ref.version,
                primary = ref.colors.primary,
                secondary = ref.colors.secondary,
                accent = ref.colors.accent,
                onAccent = ref.colors.onAccent,
                surface = ref.colors.surface,
            )
        },
    )

    /** Chuỗi trống hoặc hỏng thì coi như chưa widget nào có theme. */
    fun decode(json: String?, gson: Gson = defaultGson): Map<String, WidgetThemeRef> = runCatching {
        val type = object : TypeToken<Map<String, WidgetThemeRefDto?>>() {}.type
        val saved: Map<String, WidgetThemeRefDto?> = gson.fromJson(json, type) ?: return emptyMap()
        buildMap {
            saved.forEach { (key, dto) ->
                val themeId = dto?.themeId ?: return@forEach
                val colors = WidgetColors(dto.primary, dto.secondary, dto.accent, dto.onAccent, dto.surface)
                put(key, WidgetThemeRef(themeId, dto.version, colors))
            }
        }
    }.getOrDefault(emptyMap())

    /** Dạng lưu của [WidgetThemeRef]; tên field được giữ cố định để bản lưu cũ vẫn đọc được. */
    private data class WidgetThemeRefDto(
        @SerializedName("themeId") val themeId: String? = null,
        @SerializedName("version") val version: Int = 0,
        @SerializedName("primary") val primary: Int = 0,
        @SerializedName("secondary") val secondary: Int = 0,
        @SerializedName("accent") val accent: Int = 0,
        @SerializedName("onAccent") val onAccent: Int = 0,
        @SerializedName("surface") val surface: Int = 0,
    )
}
