package com.phamthang.launcher

import android.content.Context
import com.google.gson.Gson
import com.phamthang.launcher.data.local.prefs.toDto
import com.phamthang.launcher.data.remote.weather.CurrentDto
import com.phamthang.launcher.data.remote.weather.DailyDto
import com.phamthang.launcher.data.remote.weather.ForecastDto
import com.phamthang.launcher.data.remote.weather.GeocodingDto
import com.phamthang.launcher.data.remote.weather.GeocodingPlaceDto
import com.phamthang.launcher.data.remote.weather.HourlyDto
import com.phamthang.launcher.data.remote.weather.OpenMeteoApi
import com.phamthang.launcher.data.repository.WeatherRepositoryImpl
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherPlace
import com.phamthang.launcher.domain.model.weather.WeatherReport
import com.phamthang.launcher.domain.model.weather.WeatherStatus
import com.phamthang.launcher.domain.repository.DeviceLocationProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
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

class WeatherRepositoryImplTest {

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

    private fun newRepository() = WeatherRepositoryImpl(context, api, locationProvider, gson)

    private fun seedReport(report: WeatherReport) {
        prefs.edit().putString(KEY_REPORT, gson.toJson(report.toDto())).commit()
        prefs.resetCounters()
    }

    private fun sampleReport(
        placeName: String? = "Hanoi",
        temperature: Int = 28,
        fetchedAtMillis: Long = System.currentTimeMillis(),
    ) = WeatherReport(
        placeName = placeName,
        temperature = temperature,
        condition = WeatherCondition.CLEAR,
        isDay = true,
        high = 31,
        low = 22,
        hourly = emptyList(),
        fetchedAtMillis = fetchedAtMillis,
    )

    private fun sampleForecast(temperature: Double = 26.4, weatherCode: Int = 1) = ForecastDto(
        current = CurrentDto(
            time = 1_700_000_000L,
            temperature = temperature,
            weatherCode = weatherCode,
            isDay = 1,
        ),
        hourly = HourlyDto(
            time = listOf(1_700_000_000L),
            temperature = listOf(temperature),
            weatherCode = listOf(weatherCode),
            isDay = listOf(1),
        ),
        daily = DailyDto(
            time = listOf(1_700_000_000L),
            max = listOf(30.0),
            min = listOf(20.0),
        ),
    )

    @Test
    fun refresh_freshCacheSkipsApiWhenForceFalse() = runTest {
        val fresh = sampleReport(fetchedAtMillis = System.currentTimeMillis() - 5 * 60_000L)
        seedReport(fresh)
        val repo = newRepository()

        val result = repo.refresh(force = false)

        assertTrue(result.isSuccess)
        assertEquals(WeatherStatus.READY, repo.state.value.status)
        assertEquals(fresh, repo.state.value.report)
        coVerify(exactly = 0) { api.forecast(any(), any()) }
        coVerify(exactly = 0) { locationProvider.currentLocation() }
    }

    @Test
    fun refresh_forceTrueRefetchesEvenWhenCacheFresh() = runTest {
        seedReport(sampleReport(temperature = 20, fetchedAtMillis = System.currentTimeMillis()))
        coEvery { locationProvider.currentLocation() } returns (21.0 to 105.8)
        coEvery { locationProvider.placeName(21.0, 105.8) } returns "Ha Noi"
        coEvery { api.forecast(21.0, 105.8) } returns sampleForecast(temperature = 31.2, weatherCode = 0)
        val repo = newRepository()

        val result = repo.refresh(force = true)

        assertTrue(result.isSuccess)
        assertEquals(WeatherStatus.READY, repo.state.value.status)
        assertEquals(31, repo.state.value.report?.temperature)
        assertEquals("Ha Noi", repo.state.value.report?.placeName)
        coVerify(exactly = 1) { api.forecast(21.0, 105.8) }
        assertNotNull(prefs.getString(KEY_REPORT, null))
    }

    @Test
    fun refresh_staleCacheRefetchesWhenForceFalse() = runTest {
        seedReport(sampleReport(temperature = 19, fetchedAtMillis = System.currentTimeMillis() - 31 * 60_000L))
        coEvery { locationProvider.currentLocation() } returns (10.8 to 106.7)
        coEvery { locationProvider.placeName(10.8, 106.7) } returns "Ho Chi Minh"
        coEvery { api.forecast(10.8, 106.7) } returns sampleForecast(temperature = 33.0, weatherCode = 2)
        val repo = newRepository()

        val result = repo.refresh(force = false)

        assertTrue(result.isSuccess)
        assertEquals(WeatherStatus.READY, repo.state.value.status)
        assertEquals(33, repo.state.value.report?.temperature)
        coVerify(exactly = 1) { api.forecast(10.8, 106.7) }
    }

    @Test
    fun refresh_missingLocationSetsNeedsLocationAndPreservesPriorReport() = runTest {
        val stale = sampleReport(fetchedAtMillis = System.currentTimeMillis() - 40 * 60_000L)
        seedReport(stale)
        coEvery { locationProvider.currentLocation() } returns null
        val repo = newRepository()

        val result = repo.refresh(force = false)

        assertTrue(result.isSuccess)
        assertEquals(WeatherStatus.NEEDS_LOCATION, repo.state.value.status)
        assertEquals(stale, repo.state.value.report)
        coVerify(exactly = 0) { api.forecast(any(), any()) }
    }

    @Test
    fun refresh_networkErrorSetsErrorAndPreservesPriorReport() = runTest {
        val stale = sampleReport(fetchedAtMillis = System.currentTimeMillis() - 40 * 60_000L)
        seedReport(stale)
        coEvery { locationProvider.currentLocation() } returns (21.0 to 105.8)
        coEvery { api.forecast(21.0, 105.8) } throws IOException("offline")
        val repo = newRepository()

        val result = repo.refresh(force = false)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IOException)
        assertEquals(WeatherStatus.ERROR, repo.state.value.status)
        assertEquals(stale, repo.state.value.report)
    }

    @Test
    fun setPlace_removesOldReportStoresPlaceAndRefreshesForceTrue() = runTest {
        seedReport(sampleReport(placeName = "Old City", temperature = 15))
        val place = WeatherPlace(name = "Da Nang", latitude = 16.05, longitude = 108.2, region = "Vietnam")
        coEvery { api.forecast(place.latitude, place.longitude) } returns sampleForecast(temperature = 29.0, weatherCode = 0)
        val repo = newRepository()

        val result = repo.setPlace(place)

        assertTrue(result.isSuccess)
        assertEquals(place, repo.state.value.manualPlace)
        assertEquals(WeatherStatus.READY, repo.state.value.status)
        assertEquals("Da Nang", repo.state.value.report?.placeName)
        assertEquals(29, repo.state.value.report?.temperature)
        assertNotNull(prefs.getString(KEY_PLACE, null))
        assertEquals(true, prefs.getString(KEY_PLACE, null)?.contains("Da Nang"))
        coVerify(exactly = 1) { api.forecast(place.latitude, place.longitude) }
    }

    @Test
    fun setPlace_clearsPersistedReportBeforeRefreshFailure() = runTest {
        seedReport(sampleReport(placeName = "Old City", temperature = 15))
        val place = WeatherPlace(name = "Hue", latitude = 16.46, longitude = 107.59, region = "Vietnam")
        coEvery { api.forecast(place.latitude, place.longitude) } throws IOException("no internet")
        val repo = newRepository()

        val result = repo.setPlace(place)

        assertTrue(result.isFailure)
        assertFalse(prefs.contains(KEY_REPORT))
        assertEquals(place, repo.state.value.manualPlace)
        assertNull(repo.state.value.report)
        assertEquals(WeatherStatus.ERROR, repo.state.value.status)
    }

    @Test
    fun setPlace_nullClearsStoredPlaceAndUsesDeviceLocation() = runTest {
        val oldPlace = WeatherPlace("Hanoi", 21.0, 105.8)
        prefs.edit().putString(KEY_PLACE, gson.toJson(oldPlace.toDto())).commit()
        coEvery { locationProvider.currentLocation() } returns (10.8 to 106.7)
        coEvery { locationProvider.placeName(10.8, 106.7) } returns "Saigon"
        coEvery { api.forecast(10.8, 106.7) } returns sampleForecast(temperature = 32.0)
        val repo = newRepository()

        val result = repo.setPlace(null)

        assertTrue(result.isSuccess)
        assertFalse(prefs.contains(KEY_PLACE))
        assertNull(repo.state.value.manualPlace)
        assertEquals("Saigon", repo.state.value.report?.placeName)
    }

    @Test
    fun searchPlaces_shortQuerySkipsApiAndValidQueryMapsPlaces() = runTest {
        coEvery { api.searchPlaces(name = "ha", language = any()) } returns GeocodingDto(
            results = listOf(
                GeocodingPlaceDto(
                    name = "Hanoi",
                    latitude = 21.02,
                    longitude = 105.83,
                    admin1 = "Hanoi",
                    country = "Vietnam",
                ),
            ),
        )
        val repo = newRepository()

        assertTrue(repo.searchPlaces("a").getOrThrow().isEmpty())
        coVerify(exactly = 0) { api.searchPlaces(name = any(), language = any()) }

        val places = repo.searchPlaces("  ha  ").getOrThrow()
        assertEquals(1, places.size)
        assertEquals("Hanoi", places.single().name)
        assertEquals("Vietnam", places.single().region)
    }

    @Test
    fun refresh_rethrowsCancellationException() = runTest {
        coEvery { locationProvider.currentLocation() } returns (21.0 to 105.8)
        coEvery { api.forecast(21.0, 105.8) } throws CancellationException("cancelled")
        val repo = newRepository()

        try {
            repo.refresh(force = true)
            fail("Expected CancellationException to be rethrown")
        } catch (_: CancellationException) {
            // Expected cancellation propagation.
        }
    }

    private companion object {
        const val PREFS_NAME = "launcher_weather"
        const val KEY_PLACE = "place"
        const val KEY_REPORT = "report"
    }
}
