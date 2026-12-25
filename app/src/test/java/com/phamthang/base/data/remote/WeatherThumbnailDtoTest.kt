package com.phamthang.base.data.remote

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.phamthang.base.domain.model.WeatherThumbnail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherThumbnailDtoTest {

    private val gson = Gson()

    @Test
    fun toDomainOrNull_trimsAndNormalizesDuplicateSlashesWhileKeepingHttpScheme() {
        val httpDto = WeatherThumbnailDto(
            id = 7,
            name = "  Sunny  ",
            thumbnail = "  http://cdn.example.com//weather///sunny.png  ",
        )
        val httpsDto = WeatherThumbnailDto(
            id = 8,
            name = "Rainy",
            thumbnail = "https://cdn.example.com//a//b///rainy.png",
        )

        assertEquals(
            WeatherThumbnail(7, "Sunny", "http://cdn.example.com/weather/sunny.png"),
            httpDto.toDomainOrNull(),
        )
        assertEquals(
            WeatherThumbnail(8, "Rainy", "https://cdn.example.com/a/b/rainy.png"),
            httpsDto.toDomainOrNull(),
        )
    }

    @Test
    fun toDomainOrNull_urlWithoutScheme_returnsTrimmedUrlUnchanged() {
        val dto = WeatherThumbnailDto(id = 1, name = "Cloudy", thumbnail = "  /relative//img.png ")
        assertEquals(
            WeatherThumbnail(1, "Cloudy", "/relative//img.png"),
            dto.toDomainOrNull(),
        )
    }

    @Test
    fun toDomainOrNull_rejectsNullOrBlankName() {
        assertNull(WeatherThumbnailDto(id = 1, name = null, thumbnail = "https://a.com/x.png").toDomainOrNull())
        assertNull(WeatherThumbnailDto(id = 1, name = "   ", thumbnail = "https://a.com/x.png").toDomainOrNull())
    }

    @Test
    fun toDomainOrNull_rejectsNullOrBlankThumbnailUrl() {
        assertNull(WeatherThumbnailDto(id = 1, name = "Sunny", thumbnail = null).toDomainOrNull())
        assertNull(WeatherThumbnailDto(id = 1, name = "Sunny", thumbnail = "\t\n ").toDomainOrNull())
    }

    @Test
    fun gsonRoundTrip_preservesSerializedNames() {
        val dto = WeatherThumbnailDto(
            id = 42,
            name = "Thunderstorm",
            thumbnail = "https://cdn.example.com/storm.png",
        )
        val json = gson.toJson(dto)
        val jsonObject = JsonParser.parseString(json).asJsonObject
        assertEquals(42, jsonObject.get("id").asInt)
        assertEquals("Thunderstorm", jsonObject.get("name").asString)
        assertEquals("https://cdn.example.com/storm.png", jsonObject.get("thumbnail").asString)

        val decoded = gson.fromJson(json, WeatherThumbnailDto::class.java)
        assertEquals(dto, decoded)
    }
}
