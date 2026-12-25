package com.phamthang.base.data.remote

import com.google.gson.annotations.SerializedName
import com.phamthang.base.domain.model.WeatherThumbnail

/** DTO returned by getWeatherThumbnail API. */
data class WeatherThumbnailDto(
    @SerializedName("id")
    val id: Int = 0,
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("thumbnail")
    val thumbnail: String? = null,
)

fun WeatherThumbnailDto.toDomainOrNull(): WeatherThumbnail? {
    val cleanName = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val rawUrl = thumbnail?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return WeatherThumbnail(
        id = id,
        name = cleanName,
        thumbnailUrl = normalizeHttpUrl(rawUrl),
    )
}

private fun normalizeHttpUrl(url: String): String {
    val schemeEnd = url.indexOf("://")
    if (schemeEnd < 0) return url
    val scheme = url.substring(0, schemeEnd + 3)
    val rest = url.substring(schemeEnd + 3).replace(Regex("/+"), "/")
    return scheme + rest
}
