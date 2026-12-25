package com.phamthang.base.domain.logic

import com.phamthang.base.domain.model.WeatherThumbnail
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherDetailReport
import java.util.Locale

/** Maps current [WeatherDetailReport] to the best matching thumbnail URL from the API list. */
object WeatherThumbnailMatcher {

    fun matchUrl(report: WeatherDetailReport, thumbnails: List<WeatherThumbnail>): String? {
        if (thumbnails.isEmpty()) return null
        val byName = thumbnails.associateBy { normalize(it.name) }
        val candidates = preferredNames(report) + listOf(FALLBACK_NAME)
        for (candidate in candidates) {
            val hit = byName[normalize(candidate)]
            if (hit != null) return hit.thumbnailUrl
        }
        return thumbnails.firstOrNull()?.thumbnailUrl
    }

    private fun preferredNames(report: WeatherDetailReport): List<String> {
        val wind = report.windSpeedKmh ?: 0.0
        val rain = report.rainMmPerHour ?: 0.0
        return when (report.condition) {
            WeatherCondition.CLEAR -> if (wind >= WINDY_CLEAR_KMH) listOf("Windy", "Sunny") else listOf("Sunny")
            WeatherCondition.PARTLY_CLOUDY -> listOf("Partly Cloudy")
            WeatherCondition.CLOUDY, WeatherCondition.FOG -> {
                if (wind >= WINDY_CLOUDY_KMH) listOf("Windy", "Cloudy") else listOf("Cloudy")
            }
            WeatherCondition.DRIZZLE -> if (report.isDay) listOf("Sun Showers", "Rainy") else listOf("Rainy")
            WeatherCondition.RAIN -> listOf("Rainy")
            WeatherCondition.SNOW -> when {
                wind >= WINDY_CLEAR_KMH -> listOf("Blowing Snow", "Snowy")
                rain in 0.01..1.5 -> listOf("Snow Showers", "Snowy")
                else -> listOf("Snowy")
            }
            WeatherCondition.THUNDERSTORM -> listOf("Thunderstorm", "Scattered Storms")
            WeatherCondition.UNKNOWN -> listOf(FALLBACK_NAME)
        }
    }

    private fun normalize(value: String): String =
        value.trim().lowercase(Locale.US).replace(Regex("[\\s_-]+"), "")

    private const val WINDY_CLEAR_KMH = 30.0
    private const val WINDY_CLOUDY_KMH = 35.0
    private const val FALLBACK_NAME = "Partly Cloudy"
}
