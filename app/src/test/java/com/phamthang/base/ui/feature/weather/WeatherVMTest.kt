package com.phamthang.base.ui.feature.weather

import app.cash.turbine.test
import com.phamthang.base.MainDispatcherRule
import com.phamthang.base.domain.model.WeatherThumbnail
import com.phamthang.base.domain.repository.WeatherThumbnailRepository
import com.phamthang.launcher.domain.model.weather.WeatherCondition
import com.phamthang.launcher.domain.model.weather.WeatherDetailReport
import com.phamthang.launcher.domain.repository.WeatherDetailRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherVMTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var weatherRepository: WeatherDetailRepository
    private lateinit var thumbnailRepository: WeatherThumbnailRepository

    private val thumbnails = listOf(
        WeatherThumbnail(1, "Sunny", "https://cdn.example.com/sunny.png"),
        WeatherThumbnail(2, "Rainy", "https://cdn.example.com/rainy.png"),
    )

    @Before
    fun setUp() {
        weatherRepository = mockk()
        thumbnailRepository = mockk()
        coEvery { thumbnailRepository.getThumbnails() } returns Result.success(thumbnails)
        every { weatherRepository.hasLocationPermission() } returns false
        coEvery { weatherRepository.loadCached() } returns null
        coEvery { weatherRepository.fetchCurrentLocationWeather() } returns Result.success(null)
    }

    @Test
    fun checkPermissionAndLoad_withoutPermission_keepsNoPermission() = runTest {
        val vm = createViewModel()

        vm.uiState.test {
            assertEquals(WeatherUiState.NoPermission, awaitItem())
            vm.checkPermissionAndLoad()
            runCurrent()
            expectNoEvents()
        }

        coVerify(exactly = 0) { weatherRepository.loadCached() }
        coVerify(exactly = 0) { weatherRepository.fetchCurrentLocationWeather() }
    }

    @Test
    fun checkPermissionAndLoad_emitsCachedThenFreshReportWithMatchedHeroUrl() = runTest {
        val cachedReport = report(condition = WeatherCondition.CLEAR, temperature = 28)
        val freshReport = report(condition = WeatherCondition.RAIN, temperature = 22)
        val cachedDeferred = CompletableDeferred<WeatherDetailReport?>()
        val freshDeferred = CompletableDeferred<Result<WeatherDetailReport?>>()

        every { weatherRepository.hasLocationPermission() } returns true
        coEvery { weatherRepository.loadCached() } coAnswers { cachedDeferred.await() }
        coEvery { weatherRepository.fetchCurrentLocationWeather() } coAnswers { freshDeferred.await() }

        val vm = createViewModel()

        vm.uiState.test {
            assertEquals(WeatherUiState.NoPermission, awaitItem())

            vm.checkPermissionAndLoad()
            runCurrent()
            assertEquals(WeatherUiState.Ready(isLoading = true), awaitItem())

            cachedDeferred.complete(cachedReport)
            runCurrent()
            assertEquals(
                WeatherUiState.Ready(
                    isLoading = true,
                    report = cachedReport,
                    heroBackgroundUrl = "https://cdn.example.com/sunny.png",
                ),
                awaitItem(),
            )

            freshDeferred.complete(Result.success(freshReport))
            runCurrent()
            assertEquals(
                WeatherUiState.Ready(
                    isLoading = false,
                    report = freshReport,
                    heroBackgroundUrl = "https://cdn.example.com/rainy.png",
                ),
                awaitItem(),
            )
        }
    }

    @Test
    fun onPermissionResult_true_loadsWeatherReport() = runTest {
        val freshReport = report(condition = WeatherCondition.CLEAR, temperature = 30)
        val freshDeferred = CompletableDeferred<Result<WeatherDetailReport?>>()
        every { weatherRepository.hasLocationPermission() } returns true
        coEvery { weatherRepository.fetchCurrentLocationWeather() } coAnswers { freshDeferred.await() }

        val vm = createViewModel()

        vm.uiState.test {
            assertEquals(WeatherUiState.NoPermission, awaitItem())

            vm.onPermissionResult(granted = true)
            runCurrent()
            assertEquals(WeatherUiState.Ready(isLoading = true), awaitItem())

            freshDeferred.complete(Result.success(freshReport))
            runCurrent()
            assertEquals(
                WeatherUiState.Ready(
                    isLoading = false,
                    report = freshReport,
                    heroBackgroundUrl = "https://cdn.example.com/sunny.png",
                ),
                awaitItem(),
            )
        }
    }

    @Test
    fun onPermissionResult_false_setsNoPermission() = runTest {
        val freshReport = report(condition = WeatherCondition.CLEAR)
        every { weatherRepository.hasLocationPermission() } returns true
        coEvery { weatherRepository.fetchCurrentLocationWeather() } returns Result.success(freshReport)

        val vm = createViewModel()
        vm.checkPermissionAndLoad()
        advanceUntilIdle()

        vm.uiState.test {
            assertEquals(
                WeatherUiState.Ready(
                    isLoading = false,
                    report = freshReport,
                    heroBackgroundUrl = "https://cdn.example.com/sunny.png",
                ),
                awaitItem(),
            )

            vm.onPermissionResult(granted = false)
            assertEquals(WeatherUiState.NoPermission, awaitItem())
        }
    }

    @Test
    fun refresh_forceFalse_skipsWhenReportExistsAndRunsWhenForceTrue() = runTest {
        val freshReport = report(condition = WeatherCondition.CLEAR)
        every { weatherRepository.hasLocationPermission() } returns true
        coEvery { weatherRepository.fetchCurrentLocationWeather() } returns Result.success(freshReport)

        val vm = createViewModel()
        vm.checkPermissionAndLoad()
        advanceUntilIdle()
        coVerify(exactly = 1) { weatherRepository.fetchCurrentLocationWeather() }

        vm.refresh(force = false)
        advanceUntilIdle()
        coVerify(exactly = 1) { weatherRepository.fetchCurrentLocationWeather() }

        vm.refresh(force = true)
        advanceUntilIdle()
        coVerify(exactly = 2) { weatherRepository.fetchCurrentLocationWeather() }
    }

    @Test
    fun refresh_apiError_stopsLoadingAndRetainsCachedReport() = runTest {
        val cachedReport = report(condition = WeatherCondition.CLEAR, temperature = 26)
        val cachedDeferred = CompletableDeferred<WeatherDetailReport?>()
        val freshDeferred = CompletableDeferred<Result<WeatherDetailReport?>>()
        every { weatherRepository.hasLocationPermission() } returns true
        coEvery { weatherRepository.loadCached() } coAnswers { cachedDeferred.await() }
        coEvery { weatherRepository.fetchCurrentLocationWeather() } coAnswers { freshDeferred.await() }

        val vm = createViewModel()

        vm.uiState.test {
            assertEquals(WeatherUiState.NoPermission, awaitItem())

            vm.checkPermissionAndLoad()
            runCurrent()
            assertEquals(WeatherUiState.Ready(isLoading = true), awaitItem())

            cachedDeferred.complete(cachedReport)
            runCurrent()
            assertEquals(
                WeatherUiState.Ready(
                    isLoading = true,
                    report = cachedReport,
                    heroBackgroundUrl = "https://cdn.example.com/sunny.png",
                ),
                awaitItem(),
            )

            freshDeferred.complete(Result.failure(IOException("network error")))
            runCurrent()
            assertEquals(
                WeatherUiState.Ready(
                    isLoading = false,
                    report = cachedReport,
                    heroBackgroundUrl = "https://cdn.example.com/sunny.png",
                ),
                awaitItem(),
            )
        }
    }

    @Test
    fun loadThumbnails_arrivingAfterReport_updatesHeroBackgroundUrl() = runTest {
        val freshReport = report(condition = WeatherCondition.RAIN)
        val thumbsDeferred = CompletableDeferred<Result<List<WeatherThumbnail>>>()
        val freshDeferred = CompletableDeferred<Result<WeatherDetailReport?>>()
        every { weatherRepository.hasLocationPermission() } returns true
        coEvery { thumbnailRepository.getThumbnails() } coAnswers { thumbsDeferred.await() }
        coEvery { weatherRepository.fetchCurrentLocationWeather() } coAnswers { freshDeferred.await() }

        val vm = createViewModel()

        vm.uiState.test {
            assertEquals(WeatherUiState.NoPermission, awaitItem())

            vm.checkPermissionAndLoad()
            runCurrent()
            assertEquals(WeatherUiState.Ready(isLoading = true), awaitItem())

            freshDeferred.complete(Result.success(freshReport))
            runCurrent()
            assertEquals(
                WeatherUiState.Ready(
                    isLoading = false,
                    report = freshReport,
                    heroBackgroundUrl = null,
                ),
                awaitItem(),
            )

            thumbsDeferred.complete(Result.success(thumbnails))
            runCurrent()
            assertEquals(
                WeatherUiState.Ready(
                    isLoading = false,
                    report = freshReport,
                    heroBackgroundUrl = "https://cdn.example.com/rainy.png",
                ),
                awaitItem(),
            )
        }
    }

    private fun createViewModel() = WeatherVM(
        repository = weatherRepository,
        thumbnailRepository = thumbnailRepository,
    )

    private fun report(
        condition: WeatherCondition,
        temperature: Int = 25,
    ) = WeatherDetailReport(
        placeName = "Hanoi",
        temperature = temperature,
        condition = condition,
        conditionLabel = condition.name,
        isDay = true,
        high = 31,
        low = 20,
        hourly = emptyList(),
        daily = emptyList(),
        fetchedAtMillis = 1_700_000_000_000L,
    )
}
