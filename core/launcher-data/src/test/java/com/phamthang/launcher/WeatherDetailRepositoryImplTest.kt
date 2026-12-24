package com.phamthang.launcher

import android.content.Context
import com.google.gson.Gson
import com.phamthang.launcher.data.local.prefs.toDto
import com.phamthang.launcher.data.remote.weather.AirQualityDto
import com.phamthang.launcher.data.remote.weather.CurrentAirQualityDto
import com.phamthang.launcher.data.remote.weather.CurrentDetailDto
import com.phamthang.launcher.data.remote.weather.DailyDetailDto
import com.phamthang.launcher.data.remote.weather.ForecastDetailDto
import com.phamthang.launcher.data.remote.weather.HourlyDetailDto
import com.phamthang.launcher.data.remote.weather.OpenMeteoApi
import com.phamthang.launcher.data.repository.WeatherDetailRepositoryImpl
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherDetailReport
import com.phamthang.launcher.domain.repository.DeviceLocationProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class WeatherDetailRepositoryImplTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var prefs: FakeSharedPreferences
    private lateinit var context: Context
    private lateinit var api: OpenMeteoApi
    private lateinit var locationProvider: DeviceLocationProvider
    private val gson = Gson()

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        context = mockk {
            every { getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) } returns prefs
        }
        api = mockk()
        locationProvider = mockk()
    }

    private fun newRepository() = WeatherDetailRepositoryImpl(context, api, locationProvider, gson)

    private fun sampleForecastDetail() = ForecastDetailDto(
        utcOffsetSeconds = 25_200,
        current = CurrentDetailDto(
            time = 1_700_000_000L,
            temperature = 27.4,
            relativeHumidity = 70,
            apparentTemperature = 29.1,
            isDay = 1,
            precipitation = 0.0,
            rain = 0.0,
            weatherCode = 2,
            cloudCover = 40,
            surfacePressure = 1012.5,
            windSpeed = 12.0,
            windDirection = 180,
            windGusts = 20.0,
        ),
        hourly = HourlyDetailDto(
            time = listOf(1_700_000_000L),
            temperature = listOf(27.0),
            weatherCode = listOf(2),
            isDay = listOf(1),
            precipitationProbability = listOf(10),
            visibility = listOf(10_000.0),
            dewPoint = listOf(21.0),
            uvIndex = listOf(5.0),
        ),
        daily = DailyDetailDto(
            time = listOf(1_700_000_000L),
            weatherCode = listOf(2),
            temperatureMax = listOf(31.0),
            temperatureMin = listOf(23.0),
            sunrise = listOf(1_699_990_000L),
            sunset = listOf(1_700_030_000L),
            uvIndexMax = listOf(7.0),
            precipitationProbabilityMax = listOf(20),
        ),
    )

    private fun sampleAirQuality() = AirQualityDto(
        current = CurrentAirQualityDto(
            time = 1_700_000_000L,
            usAqi = 42,
            pm25 = 11.2,
            pm10 = 18.4,
            ozone = 50.0,
            sulphurDioxide = 4.1,
            carbonMonoxide = 210.0,
            nitrogenDioxide = 15.3,
            uvIndex = 6.2,
        ),
    )

    @Test
    fun hasLocationPermission_delegatesToProvider() {
        every { locationProvider.hasPermission() } returns false
        assertFalse(newRepository().hasLocationPermission())

        every { locationProvider.hasPermission() } returns true
        assertTrue(newRepository().hasLocationPermission())
    }

    @Test
    fun fetchCurrentLocationWeather_noPermissionReturnsSuccessNullWithoutApiCall() = runTest {
        every { locationProvider.hasPermission() } returns false
        val repo = newRepository()

        val result = repo.fetchCurrentLocationWeather()

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
        coVerify(exactly = 0) { locationProvider.currentLocation() }
        coVerify(exactly = 0) { api.forecastDetail(latitude = any(), longitude = any()) }
        coVerify(exactly = 0) { api.airQuality(latitude = any(), longitude = any()) }
    }

    @Test
    fun fetchCurrentLocationWeather_nullLocationReturnsSuccessNullWithoutApiCall() = runTest {
        every { locationProvider.hasPermission() } returns true
        coEvery { locationProvider.currentLocation() } returns null
        val repo = newRepository()

        val result = repo.fetchCurrentLocationWeather()

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
        coVerify(exactly = 0) { api.forecastDetail(latitude = any(), longitude = any()) }
        coVerify(exactly = 0) { api.airQuality(latitude = any(), longitude = any()) }
    }

    @Test
    fun fetchCurrentLocationWeather_runsAllThreeCallsInParallelAndCachesReport() = runTest {
        every { locationProvider.hasPermission() } returns true
        coEvery { locationProvider.currentLocation() } returns (21.02 to 105.83)

        val forecastStarted = CompletableDeferred<Unit>()
        val airStarted = CompletableDeferred<Unit>()
        val placeStarted = CompletableDeferred<Unit>()

        coEvery { api.forecastDetail(latitude = 21.02, longitude = 105.83) } coAnswers {
            forecastStarted.complete(Unit)
            airStarted.await()
            placeStarted.await()
            sampleForecastDetail()
        }
        coEvery { api.airQuality(latitude = 21.02, longitude = 105.83) } coAnswers {
            airStarted.complete(Unit)
            forecastStarted.await()
            sampleAirQuality()
        }
        coEvery { locationProvider.placeName(21.02, 105.83) } coAnswers {
            placeStarted.complete(Unit)
            forecastStarted.await()
            "Hanoi"
        }

        val repo = newRepository()
        val result = repo.fetchCurrentLocationWeather()

        assertTrue(result.isSuccess)
        val report = result.getOrNull()
        assertNotNull(report)
        assertEquals("Hanoi", report?.placeName)
        assertEquals(27, report?.temperature)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, report?.condition)
        assertEquals(42, report?.airQuality?.usAqi)
        assertEquals(report, repo.loadCached())
    }

    @Test
    fun fetchCurrentLocationWeather_airQualityAndPlaceFailuresStillReturnReport() = runTest {
        every { locationProvider.hasPermission() } returns true
        coEvery { locationProvider.currentLocation() } returns (21.02 to 105.83)
        coEvery { api.forecastDetail(latitude = 21.02, longitude = 105.83) } returns sampleForecastDetail()
        coEvery { api.airQuality(latitude = 21.02, longitude = 105.83) } throws IOException("aq down")
        coEvery { locationProvider.placeName(21.02, 105.83) } throws RuntimeException("geocoder error")
        val repo = newRepository()

        val result = repo.fetchCurrentLocationWeather()

        assertTrue(result.isSuccess)
        val report = result.getOrNull()
        assertNotNull(report)
        assertNull(report?.airQuality)
        assertNull(report?.placeName)
        assertEquals(27, report?.temperature)
        assertEquals(report, repo.loadCached())
    }

    @Test
    fun fetchCurrentLocationWeather_forecastFailureReturnsFailure() = runTest {
        every { locationProvider.hasPermission() } returns true
        coEvery { locationProvider.currentLocation() } returns (21.02 to 105.83)
        coEvery { api.forecastDetail(latitude = 21.02, longitude = 105.83) } throws IOException("offline")
        coEvery { api.airQuality(latitude = 21.02, longitude = 105.83) } returns sampleAirQuality()
        coEvery { locationProvider.placeName(21.02, 105.83) } returns "Hanoi"
        val repo = newRepository()

        val result = repo.fetchCurrentLocationWeather()

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IOException)
    }

    @Test
    fun loadCached_corruptedJsonReturnsNullAndValidJsonReturnsReport() = runTest {
        prefs.edit().putString(KEY_REPORT, "{not valid json").commit()
        val repo = newRepository()
        assertNull(repo.loadCached())

        val valid = WeatherDetailReport(
            placeName = "Saigon",
            temperature = 32,
            condition = WeatherCondition.CLEAR,
            conditionLabel = "Clear Sky",
            isDay = true,
            high = 34,
            low = 26,
            hourly = emptyList(),
            daily = emptyList(),
            fetchedAtMillis = 123_456L,
        )
        prefs.edit().putString(KEY_REPORT, gson.toJson(valid.toDto())).commit()
        assertEquals(valid, repo.loadCached())
    }

    @Test
    fun fetchCurrentLocationWeather_rethrowsCancellationException() = runTest {
        every { locationProvider.hasPermission() } returns true
        coEvery { locationProvider.currentLocation() } returns (21.02 to 105.83)
        coEvery { api.forecastDetail(latitude = 21.02, longitude = 105.83) } throws CancellationException("cancelled")
        coEvery { api.airQuality(latitude = 21.02, longitude = 105.83) } returns sampleAirQuality()
        coEvery { locationProvider.placeName(21.02, 105.83) } returns "Hanoi"
        val repo = newRepository()

        try {
            repo.fetchCurrentLocationWeather()
            fail("Expected CancellationException to be rethrown")
        } catch (_: CancellationException) {
            // Expected cancellation propagation.
        }
    }

    private companion object {
        const val PREFS_NAME = "weather_detail_cache"
        const val KEY_REPORT = "weather_detail_report"
    }
}
