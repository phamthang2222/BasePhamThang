package com.phamthang.base.domain.logic

import com.phamthang.base.domain.model.WeatherThumbnail
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherDetailReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherThumbnailMatcherTest {

    private val fullCatalog = listOf(
        WeatherThumbnail(1, "Sunny", "https://cdn.example.com/sunny.png"),
        WeatherThumbnail(2, "Partly Cloudy", "https://cdn.example.com/partly_cloudy.png"),
        WeatherThumbnail(3, "Cloudy", "https://cdn.example.com/cloudy.png"),
        WeatherThumbnail(4, "Windy", "https://cdn.example.com/windy.png"),
        WeatherThumbnail(5, "Sun Showers", "https://cdn.example.com/sun_showers.png"),
        WeatherThumbnail(6, "Rainy", "https://cdn.example.com/rainy.png"),
        WeatherThumbnail(7, "Blowing Snow", "https://cdn.example.com/blowing_snow.png"),
        WeatherThumbnail(8, "Snow Showers", "https://cdn.example.com/snow_showers.png"),
        WeatherThumbnail(9, "Snowy", "https://cdn.example.com/snowy.png"),
        WeatherThumbnail(10, "Thunderstorm", "https://cdn.example.com/thunderstorm.png"),
        WeatherThumbnail(11, "Scattered Storms", "https://cdn.example.com/scattered_storms.png"),
    )

    @Test
    fun matchUrl_emptyList_returnsNull() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.CLEAR),
            thumbnails = emptyList(),
        )
        assertNull(result)
    }

    @Test
    fun matchUrl_clearCalm_returnsSunny() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.CLEAR, windSpeedKmh = 29.9),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/sunny.png", result)
    }

    @Test
    fun matchUrl_clearWindyAtOrAbove30_returnsWindy() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.CLEAR, windSpeedKmh = 30.0),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/windy.png", result)
    }

    @Test
    fun matchUrl_clearWindyWithoutWindyAsset_fallsBackToSunny() {
        val catalogWithoutWindy = fullCatalog.filterNot { it.name == "Windy" }
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.CLEAR, windSpeedKmh = 40.0),
            thumbnails = catalogWithoutWindy,
        )
        assertEquals("https://cdn.example.com/sunny.png", result)
    }

    @Test
    fun matchUrl_partlyCloudy_returnsPartlyCloudy() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.PARTLY_CLOUDY),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/partly_cloudy.png", result)
    }

    @Test
    fun matchUrl_cloudyCalm_returnsCloudy() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.CLOUDY, windSpeedKmh = 34.9),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/cloudy.png", result)
    }

    @Test
    fun matchUrl_cloudyWindyAtOrAbove35_returnsWindy() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.CLOUDY, windSpeedKmh = 35.0),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/windy.png", result)
    }

    @Test
    fun matchUrl_fogCalm_returnsCloudy() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.FOG, windSpeedKmh = 10.0),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/cloudy.png", result)
    }

    @Test
    fun matchUrl_fogWindyAtOrAbove35_returnsWindy() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.FOG, windSpeedKmh = 35.0),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/windy.png", result)
    }

    @Test
    fun matchUrl_fogWindyWithoutWindyAsset_fallsBackToCloudy() {
        val catalogWithoutWindy = fullCatalog.filterNot { it.name == "Windy" }
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.FOG, windSpeedKmh = 45.0),
            thumbnails = catalogWithoutWindy,
        )
        assertEquals("https://cdn.example.com/cloudy.png", result)
    }

    @Test
    fun matchUrl_drizzleDay_returnsSunShowers() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.DRIZZLE, isDay = true),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/sun_showers.png", result)
    }

    @Test
    fun matchUrl_drizzleDayWithoutSunShowers_fallsBackToRainy() {
        val catalog = fullCatalog.filterNot { it.name == "Sun Showers" }
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.DRIZZLE, isDay = true),
            thumbnails = catalog,
        )
        assertEquals("https://cdn.example.com/rainy.png", result)
    }

    @Test
    fun matchUrl_drizzleNight_returnsRainy() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.DRIZZLE, isDay = false),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/rainy.png", result)
    }

    @Test
    fun matchUrl_rain_returnsRainy() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.RAIN),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/rainy.png", result)
    }

    @Test
    fun matchUrl_snowWindy_returnsBlowingSnow() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.SNOW, windSpeedKmh = 30.0, rainMmPerHour = 0.5),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/blowing_snow.png", result)
    }

    @Test
    fun matchUrl_snowLightRain_returnsSnowShowers() {
        val atLowerBound = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.SNOW, windSpeedKmh = 5.0, rainMmPerHour = 0.01),
            thumbnails = fullCatalog,
        )
        val atUpperBound = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.SNOW, windSpeedKmh = 5.0, rainMmPerHour = 1.5),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/snow_showers.png", atLowerBound)
        assertEquals("https://cdn.example.com/snow_showers.png", atUpperBound)
    }

    @Test
    fun matchUrl_snowHeavy_returnsSnowy() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.SNOW, windSpeedKmh = 10.0, rainMmPerHour = 2.0),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/snowy.png", result)
    }

    @Test
    fun matchUrl_snowCalmDry_returnsSnowy() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.SNOW, windSpeedKmh = 0.0, rainMmPerHour = 0.0),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/snowy.png", result)
    }

    @Test
    fun matchUrl_thunderstorm_returnsThunderstormOrScatteredStorms() {
        val primary = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.THUNDERSTORM),
            thumbnails = fullCatalog,
        )
        val secondary = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.THUNDERSTORM),
            thumbnails = fullCatalog.filterNot { it.name == "Thunderstorm" },
        )
        assertEquals("https://cdn.example.com/thunderstorm.png", primary)
        assertEquals("https://cdn.example.com/scattered_storms.png", secondary)
    }

    @Test
    fun matchUrl_unknown_returnsPartlyCloudy() {
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.UNKNOWN),
            thumbnails = fullCatalog,
        )
        assertEquals("https://cdn.example.com/partly_cloudy.png", result)
    }

    @Test
    fun matchUrl_normalizesCaseSpacesUnderscoresAndHyphens() {
        val irregularCatalog = listOf(
            WeatherThumbnail(1, "  partly_CLOUDY - ", "https://cdn.example.com/norm_partly.png"),
            WeatherThumbnail(2, "SUN__Showers", "https://cdn.example.com/norm_sun_showers.png"),
        )
        assertEquals(
            "https://cdn.example.com/norm_partly.png",
            WeatherThumbnailMatcher.matchUrl(report(WeatherCondition.PARTLY_CLOUDY), irregularCatalog),
        )
        assertEquals(
            "https://cdn.example.com/norm_sun_showers.png",
            WeatherThumbnailMatcher.matchUrl(report(WeatherCondition.DRIZZLE, isDay = true), irregularCatalog),
        )
    }

    @Test
    fun matchUrl_preferredMissing_fallsBackToPartlyCloudy() {
        val onlyFallbackAndOther = listOf(
            WeatherThumbnail(1, "Snowy", "https://cdn.example.com/snowy.png"),
            WeatherThumbnail(2, "Partly Cloudy", "https://cdn.example.com/partly_cloudy.png"),
        )
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.RAIN),
            thumbnails = onlyFallbackAndOther,
        )
        assertEquals("https://cdn.example.com/partly_cloudy.png", result)
    }

    @Test
    fun matchUrl_preferredAndFallbackMissing_fallsBackToFirstItem() {
        val unrelated = listOf(
            WeatherThumbnail(1, "Custom First", "https://cdn.example.com/first.png"),
            WeatherThumbnail(2, "Custom Second", "https://cdn.example.com/second.png"),
        )
        val result = WeatherThumbnailMatcher.matchUrl(
            report = report(condition = WeatherCondition.RAIN),
            thumbnails = unrelated,
        )
        assertEquals("https://cdn.example.com/first.png", result)
    }

    private fun report(
        condition: WeatherCondition,
        isDay: Boolean = true,
        windSpeedKmh: Double? = null,
        rainMmPerHour: Double? = null,
    ) = WeatherDetailReport(
        placeName = "Hanoi",
        temperature = 26,
        condition = condition,
        conditionLabel = condition.name,
        isDay = isDay,
        high = 30,
        low = 21,
        hourly = emptyList(),
        daily = emptyList(),
        windSpeedKmh = windSpeedKmh,
        rainMmPerHour = rainMmPerHour,
        fetchedAtMillis = 1_700_000_000_000L,
    )
}
