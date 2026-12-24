package com.phamthang.launcher

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.phamthang.launcher.data.local.file.ThemeJsonCache
import com.phamthang.launcher.data.local.prefs.AppBadgeConfigDto
import com.phamthang.launcher.data.local.prefs.AppLibraryConfigDto
import com.phamthang.launcher.data.local.prefs.WeatherDetailCacheDto
import com.phamthang.launcher.data.local.prefs.WeatherPlaceCacheDto
import com.phamthang.launcher.data.local.prefs.WeatherReportCacheDto
import com.phamthang.launcher.data.local.prefs.WidgetThemeJson
import com.phamthang.launcher.data.local.prefs.toDto
import com.phamthang.launcher.data.remote.theme.ThemeCategoryDto
import com.phamthang.launcher.data.remote.theme.ThemeDto
import com.phamthang.launcher.domain.model.badge.AppBadgeConfig
import com.phamthang.launcher.domain.model.badge.BadgeCounter
import com.phamthang.launcher.domain.model.badge.NotificationBucket
import com.phamthang.launcher.domain.model.library.AppLibraryConfig
import com.phamthang.launcher.domain.model.library.CustomLibraryFolder
import com.phamthang.launcher.domain.model.theme.WidgetColors
import com.phamthang.launcher.domain.model.theme.WidgetThemeRef
import com.phamthang.launcher.domain.model.weather.AirQualityReport
import com.phamthang.launcher.domain.model.weather.DailyDetailPoint
import com.phamthang.launcher.domain.model.weather.HourlyDetailPoint
import com.phamthang.launcher.domain.model.weather.HourlyWeather
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherDetailReport
import com.phamthang.launcher.domain.model.weather.WeatherPlace
import com.phamthang.launcher.domain.model.weather.WeatherReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Round-trip and legacy-compatibility tests for all 6 Gson persistence/cache sites. */
class GsonSerializationRoundTripTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val gson = Gson()

    @Test
    fun weatherDetailCacheDto_roundTrips_handlesLegacyMissingOptionals_andRejectsMissingCondition() {
        val report = WeatherDetailReport(
            placeName = "Hà Nội",
            temperature = 29,
            condition = WeatherCondition.PARTLY_CLOUDY,
            conditionLabel = "Partly Cloudy",
            isDay = true,
            high = 32,
            low = 24,
            hourly = listOf(
                HourlyDetailPoint(
                    timeMillis = 1_700_000_000_000L,
                    temperature = 29,
                    condition = WeatherCondition.CLEAR,
                    isDay = true,
                    precipitationProbability = 15,
                ),
            ),
            daily = listOf(
                DailyDetailPoint(
                    timeMillis = 1_700_000_000_000L,
                    condition = WeatherCondition.RAIN,
                    temperatureMax = 32,
                    temperatureMin = 24,
                    precipitationProbability = 60,
                    sunriseMillis = 1_699_990_000_000L,
                    sunsetMillis = 1_700_030_000_000L,
                    uvIndexMax = 8.5,
                ),
            ),
            airQuality = AirQualityReport(
                usAqi = 55,
                pm25 = 12.3,
                pm10 = 20.1,
                ozone = 44.0,
                sulphurDioxide = 3.2,
                carbonMonoxide = 190.0,
                nitrogenDioxide = 14.0,
                uvIndex = 6.0,
            ),
            uvIndex = 6.0,
            surfacePressureHpa = 1011.2,
            relativeHumidityPercent = 68,
            rainMmPerHour = 0.5,
            visibilityMeters = 9000.0,
            precipitationMm = 1.2,
            windSpeedKmh = 14.0,
            windGustsKmh = 22.0,
            windDirectionCompass = "SE",
            windDirectionDegrees = 135,
            apparentTemperature = 31,
            sunriseMillis = 1_699_990_000_000L,
            sunsetMillis = 1_700_030_000_000L,
            cloudCoverPercent = 50,
            dewPointCelsius = 22.5,
            utcOffsetSeconds = 25_200,
            fetchedAtMillis = 1_700_000_123_000L,
        )

        val decoded = gson.fromJson(gson.toJson(report.toDto()), WeatherDetailCacheDto::class.java)?.toDomain()
        assertEquals(report, decoded)

        val legacyMinimalJson = """
            {
              "temperature": 25,
              "condition": "CLEAR",
              "conditionLabel": "Clear Sky",
              "isDay": false,
              "high": 27,
              "low": 20,
              "hourly": [null, {"timeMillis": 1000, "temperature": 25, "condition": "CLEAR", "isDay": false}],
              "daily": [null, {"timeMillis": 1000, "condition": "FOG", "temperatureMax": 27, "temperatureMin": 20}],
              "fetchedAtMillis": 9999
            }
        """.trimIndent()
        val legacy = gson.fromJson(legacyMinimalJson, WeatherDetailCacheDto::class.java)?.toDomain()
        assertEquals(25, legacy?.temperature)
        assertNull(legacy?.placeName)
        assertNull(legacy?.airQuality)
        assertEquals(1, legacy?.hourly?.size)
        assertEquals(1, legacy?.daily?.size)

        val missingConditionJson = """
            {
              "temperature": 25,
              "conditionLabel": "Clear Sky",
              "isDay": true,
              "high": 27,
              "low": 20,
              "hourly": [],
              "daily": [],
              "fetchedAtMillis": 9999
            }
        """.trimIndent()
        assertNull(gson.fromJson(missingConditionJson, WeatherDetailCacheDto::class.java)?.toDomain())
    }

    @Test
    fun weatherCacheDtos_roundTripPlaceReportAndHourly() {
        val place = WeatherPlace(name = "Đà Nẵng", latitude = 16.0544, longitude = 108.2022, region = "Việt Nam")
        val decodedPlace = gson.fromJson(gson.toJson(place.toDto()), WeatherPlaceCacheDto::class.java)?.toDomain()
        assertEquals(place, decodedPlace)

        val placeWithoutRegion = gson.fromJson(
            """{"name":"Hue","latitude":16.46,"longitude":107.59}""",
            WeatherPlaceCacheDto::class.java,
        )?.toDomain()
        assertEquals(WeatherPlace("Hue", 16.46, 107.59, null), placeWithoutRegion)
        assertNull(gson.fromJson("""{"name":"Bad"}""", WeatherPlaceCacheDto::class.java)?.toDomain())

        val report = WeatherReport(
            placeName = "Đà Nẵng",
            temperature = 30,
            condition = WeatherCondition.THUNDERSTORM,
            isDay = false,
            high = 32,
            low = 25,
            hourly = listOf(
                HourlyWeather(1_700_000_000_000L, 29, WeatherCondition.RAIN, false),
            ),
            fetchedAtMillis = 1_700_000_005_000L,
        )
        val decodedReport = gson.fromJson(gson.toJson(report.toDto()), WeatherReportCacheDto::class.java)?.toDomain()
        assertEquals(report, decodedReport)

        val reportWithUnknownCondition = """
            {"temperature":30,"condition":"SOLAR_FLARE","isDay":true,"high":32,"low":25,"hourly":[],"fetchedAtMillis":1}
        """.trimIndent()
        assertNull(gson.fromJson(reportWithUnknownCondition, WeatherReportCacheDto::class.java)?.toDomain())
    }

    @Test
    fun appLibraryConfigDto_roundTripsUnicode_andFiltersNullOrDeletedRefs() {
        val config = AppLibraryConfig(
            customFolders = listOf(
                CustomLibraryFolder("f1", "Giải trí"),
                CustomLibraryFolder("empty", "Công việc"),
            ),
            appFolderOverrides = mapOf(
                "com.game/Main" to "custom:f1",
                "com.social/Main" to "SOCIAL",
            ),
        )
        val roundTripped = gson.fromJson(gson.toJson(config.toDto()), AppLibraryConfigDto::class.java).toDomain()
        assertEquals(config, roundTripped)

        val dirtyJson = """
            {
              "customFolders": [null, {"id": "f1", "name": "  Tiếng Việt  "}, {"id": "", "name": "NoId"}],
              "appFolderOverrides": {
                "com.valid/App": "custom:f1",
                "com.deleted/App": "custom:removed",
                "com.nullVal/App": null,
                "": "custom:f1"
              }
            }
        """.trimIndent()
        val cleaned = gson.fromJson(dirtyJson, AppLibraryConfigDto::class.java).toDomain()
        assertEquals(listOf(CustomLibraryFolder("f1", "Tiếng Việt")), cleaned.customFolders)
        assertEquals(mapOf("com.valid/App" to "custom:f1"), cleaned.appFolderOverrides)
    }

    @Test
    fun appBadgeConfigDto_roundTripsAllBuckets_andFiltersUnknownOrBlankEntries() {
        val allBucketsConfig = AppBadgeConfig(enabled = false, buckets = BadgeCounter.ALL_BUCKETS)
        val decodedAll = gson.fromJson(gson.toJson(allBucketsConfig.toDto()), AppBadgeConfigDto::class.java).toDomain()
        assertEquals(allBucketsConfig, decodedAll)
        assertEquals(
            setOf(
                NotificationBucket.REAL_TIME,
                NotificationBucket.CONVERSATIONS,
                NotificationBucket.NOTIFICATIONS,
                NotificationBucket.SILENT,
            ),
            decodedAll.buckets,
        )

        val mapJson = """
            {
              "com.chat": {"enabled": true, "buckets": ["REAL_TIME", "UNKNOWN_BUCKET", null]},
              "com.nullCfg": null,
              "   ": {"enabled": false, "buckets": ["SILENT"]},
              "com.missingBuckets": {"enabled": false}
            }
        """.trimIndent()
        val type = object : TypeToken<Map<String, AppBadgeConfigDto?>>() {}.type
        val parsedMap: Map<String, AppBadgeConfigDto?> = gson.fromJson(mapJson, type)
        val cleaned = parsedMap.mapNotNull { (pkg, dto) ->
            if (pkg.isBlank() || dto == null) null else pkg to dto.toDomain()
        }.toMap()
        assertEquals(
            mapOf(
                "com.chat" to AppBadgeConfig(enabled = true, buckets = setOf(NotificationBucket.REAL_TIME)),
                "com.missingBuckets" to AppBadgeConfig(enabled = false, buckets = BadgeCounter.ALL_BUCKETS),
            ),
            cleaned,
        )
    }

    @Test
    fun themeJsonCache_roundTripsWithNullElement_andHandlesMissingOrTruncatedJson() {
        val cacheFile = File(tempFolder.root, "themes/catalog.json")
        val cache = ThemeJsonCache(cacheFile, gson)
        assertTrue(cache.read().isEmpty())

        val categories = listOf(
            null,
            ThemeCategoryDto(
                id = "cat1",
                name = "Minimal",
                themes = listOf(ThemeDto(id = "t1", name = "Dark")),
            ),
        )
        assertTrue(cache.write(categories).isSuccess)
        val loaded = cache.read()
        assertEquals(2, loaded.size)
        assertNull(loaded[0])
        assertEquals("cat1", loaded[1]?.id)
        assertEquals(1, loaded[1]?.themes?.single()?.version)

        cacheFile.writeText("""[{"id":"cat1","themes":[{"id":"cut""")
        assertTrue(cache.read().isEmpty())
    }

    @Test
    fun widgetThemeJson_preservesLegacyKeys_andDropsMissingThemeId() {
        val expected = mapOf(
            "widget:weather:1" to WidgetThemeRef(
                themeId = "ocean",
                version = 4,
                colors = WidgetColors(
                    primary = 0xFF112233.toInt(),
                    secondary = 0xFF445566.toInt(),
                    accent = 0xFF778899.toInt(),
                    onAccent = 0xFFFFFFFF.toInt(),
                    surface = 0x80000000.toInt(),
                ),
            ),
        )
        val encoded = WidgetThemeJson.encode(expected, gson)
        assertEquals(expected, WidgetThemeJson.decode(encoded, gson))

        val legacyJson = """
            {
              "widget:clock:1": {
                "themeId": "classic",
                "version": 2,
                "primary": 11,
                "secondary": 22,
                "accent": 33,
                "onAccent": 44,
                "surface": 55
              },
              "widget:missingId:2": {
                "version": 1,
                "primary": 1
              },
              "widget:nullEntry:3": null
            }
        """.trimIndent()
        val decoded = WidgetThemeJson.decode(legacyJson, gson)
        assertEquals(
            mapOf("widget:clock:1" to WidgetThemeRef("classic", 2, WidgetColors(11, 22, 33, 44, 55))),
            decoded,
        )
    }
}
