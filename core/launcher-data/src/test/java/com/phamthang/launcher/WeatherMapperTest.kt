package com.phamthang.launcher

import com.google.gson.Gson
import com.phamthang.launcher.data.remote.weather.ForecastDto
import com.phamthang.launcher.data.remote.weather.GeocodingDto
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.data.mapper.WeatherMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherMapperTest {

    private val gson = Gson()

    // 2026-12-21 10:00 UTC = 1766311200
    private val tenOClock = 1_766_311_200L
    private val now = (tenOClock + 25 * 60) * 1000L

    private val forecastJson = """
        {
          "latitude": 21.0, "longitude": 105.8, "utc_offset_seconds": 25200,
          "current": {"time": ${tenOClock + 1500}, "interval": 900, "temperature_2m": 18.6, "weather_code": 61, "is_day": 1},
          "hourly": {
            "time": [${tenOClock - 3600}, $tenOClock, ${tenOClock + 3600}, ${tenOClock + 7200}],
            "temperature_2m": [17.2, 18.4, null, 20.5],
            "weather_code": [3, 61, 2, 0],
            "is_day": [1, 1, 1, 0]
          },
          "daily": {"time": [1766275200, 1766361600], "temperature_2m_max": [22.4, 24.0], "temperature_2m_min": [15.5, 16.0]}
        }
    """.trimIndent()

    @Test
    fun toReport_mapsCurrentDailyAndHourly() {
        val dto = gson.fromJson(forecastJson, ForecastDto::class.java)
        val report = WeatherMapper.toReport(dto, "Hà Nội", now)

        requireNotNull(report)
        assertEquals("Hà Nội", report.placeName)
        assertEquals(19, report.temperature)
        assertEquals(WeatherCondition.RAIN, report.condition)
        assertTrue(report.isDay)
        assertEquals(22, report.high)
        assertEquals(16, report.low)
        // Bỏ giờ đã qua (9h) và giờ thiếu nhiệt độ (11h).
        assertEquals(listOf(tenOClock * 1000L, (tenOClock + 7200) * 1000L), report.hourly.map { it.timeMillis })
        assertEquals(WeatherCondition.CLEAR, report.hourly[1].condition)
        assertFalse(report.hourly[1].isDay)
    }

    @Test
    fun toReport_withoutCurrentTemperature_returnsNull() {
        val dto = gson.fromJson("""{"current": {"weather_code": 1}}""", ForecastDto::class.java)
        assertNull(WeatherMapper.toReport(dto, null, now))
    }

    @Test
    fun toReport_withoutDaily_usesCurrentForHighAndLow() {
        val dto = gson.fromJson("""{"current": {"temperature_2m": 30.2, "weather_code": 0, "is_day": 0}}""", ForecastDto::class.java)
        val report = requireNotNull(WeatherMapper.toReport(dto, null, now))
        assertEquals(30, report.high)
        assertEquals(30, report.low)
        assertFalse(report.isDay)
        assertTrue(report.hourly.isEmpty())
    }

    @Test
    fun fromWmo_groupsCodes() {
        assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromWmo(0))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WeatherCondition.fromWmo(2))
        assertEquals(WeatherCondition.FOG, WeatherCondition.fromWmo(48))
        assertEquals(WeatherCondition.DRIZZLE, WeatherCondition.fromWmo(55))
        assertEquals(WeatherCondition.RAIN, WeatherCondition.fromWmo(81))
        assertEquals(WeatherCondition.SNOW, WeatherCondition.fromWmo(86))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromWmo(99))
        assertEquals(WeatherCondition.UNKNOWN, WeatherCondition.fromWmo(42))
    }

    @Test
    fun toPlaces_skipsIncompleteResultsAndBuildsRegion() {
        val json = """
            {"results": [
              {"name": "Hanoi", "latitude": 21.02, "longitude": 105.84, "admin1": "Hanoi", "country": "Vietnam"},
              {"name": "Broken"},
              {"name": "Da Nang", "latitude": 16.06, "longitude": 108.22, "admin1": "Da Nang", "country": "Vietnam"}
            ]}
        """.trimIndent()
        val places = WeatherMapper.toPlaces(gson.fromJson(json, GeocodingDto::class.java))
        assertEquals(listOf("Hanoi", "Da Nang"), places.map { it.name })
        assertEquals("Vietnam", places[0].region)
        assertTrue(WeatherMapper.toPlaces(gson.fromJson("{}", GeocodingDto::class.java)).isEmpty())
    }
}
