package com.phamthang.base.model

import com.google.gson.annotations.SerializedName

/** DTO returned by getWeatherThumbnail API. */
data class WeatherThumbnailDto(
    @SerializedName("id")
    val id: Int = 0,
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("thumbnail")
    val thumbnail: String? = null,
)

/** Domain model for a weather hero card background. */
data class WeatherThumbnail(
    val id: Int,
    val name: String,
    val thumbnailUrl: String,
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
