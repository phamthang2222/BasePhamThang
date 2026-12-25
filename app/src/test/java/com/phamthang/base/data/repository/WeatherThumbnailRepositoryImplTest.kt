package com.phamthang.base.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.phamthang.base.data.remote.WeatherApiService
import com.phamthang.base.data.remote.WeatherThumbnailDto
import com.phamthang.base.domain.model.WeatherThumbnail
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherThumbnailRepositoryImplTest {

    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences
    private lateinit var editor: SharedPreferences.Editor
    private lateinit var apiService: WeatherApiService
    private val gson = Gson()

    @Before
    fun setUp() {
        context = mockk()
        prefs = mockk()
        editor = mockk(relaxed = true)
        apiService = mockk()

        every { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) } returns prefs
        every { prefs.edit() } returns editor
        every { editor.putString(any(), any()) } returns editor
        every { prefs.getString(KEY_THUMBNAILS, null) } returns null
    }

    @Test
    fun getThumbnails_remoteSuccess_persistsJsonAndReturnsMappedList() = runTest {
        val remoteDtos = listOf(
            WeatherThumbnailDto(1, " Sunny ", "https://cdn.example.com//sunny.png"),
            WeatherThumbnailDto(2, "   ", "https://cdn.example.com/ignored.png"),
            WeatherThumbnailDto(3, "Rainy", "https://cdn.example.com/rainy.png"),
        )
        coEvery { apiService.getWeatherThumbnails() } returns remoteDtos

        val repo = createRepository(StandardTestDispatcher(testScheduler))
        val result = repo.getThumbnails()

        assertTrue(result.isSuccess)
        assertEquals(
            listOf(
                WeatherThumbnail(1, "Sunny", "https://cdn.example.com/sunny.png"),
                WeatherThumbnail(3, "Rainy", "https://cdn.example.com/rainy.png"),
            ),
            result.getOrNull(),
        )
        verify(exactly = 1) { editor.putString(KEY_THUMBNAILS, gson.toJson(remoteDtos)) }
        verify(exactly = 1) { editor.apply() }
    }

    @Test
    fun getThumbnails_remoteEmpty_fallsBackToPrefsCache() = runTest {
        val cachedDtos = listOf(WeatherThumbnailDto(10, "Cloudy", "https://cdn.example.com/cloudy.png"))
        every { prefs.getString(KEY_THUMBNAILS, null) } returns gson.toJson(cachedDtos)
        coEvery { apiService.getWeatherThumbnails() } returns emptyList()

        val repo = createRepository(StandardTestDispatcher(testScheduler))
        val result = repo.getThumbnails()

        assertTrue(result.isSuccess)
        assertEquals(
            listOf(WeatherThumbnail(10, "Cloudy", "https://cdn.example.com/cloudy.png")),
            result.getOrNull(),
        )
        verify(exactly = 0) { editor.putString(any(), any()) }
    }

    @Test
    fun getThumbnails_remoteAllInvalid_fallsBackToPrefsCache() = runTest {
        val cachedDtos = listOf(WeatherThumbnailDto(11, "Snowy", "https://cdn.example.com/snowy.png"))
        every { prefs.getString(KEY_THUMBNAILS, null) } returns gson.toJson(cachedDtos)
        coEvery { apiService.getWeatherThumbnails() } returns listOf(
            WeatherThumbnailDto(1, "", "https://cdn.example.com/a.png"),
            WeatherThumbnailDto(2, "Valid", null),
        )

        val repo = createRepository(StandardTestDispatcher(testScheduler))
        val result = repo.getThumbnails()

        assertTrue(result.isSuccess)
        assertEquals(
            listOf(WeatherThumbnail(11, "Snowy", "https://cdn.example.com/snowy.png")),
            result.getOrNull(),
        )
        verify(exactly = 0) { editor.putString(any(), any()) }
    }

    @Test
    fun getThumbnails_remoteError_fallsBackToMemoryCache() = runTest {
        val remoteDtos = listOf(WeatherThumbnailDto(1, "Sunny", "https://cdn.example.com/sunny.png"))
        coEvery { apiService.getWeatherThumbnails() } returns remoteDtos

        val repo = createRepository(StandardTestDispatcher(testScheduler))
        assertTrue(repo.getThumbnails().isSuccess)

        coEvery { apiService.getWeatherThumbnails() } throws IOException("offline")
        val fallback = repo.getThumbnails()

        assertTrue(fallback.isSuccess)
        assertEquals(
            listOf(WeatherThumbnail(1, "Sunny", "https://cdn.example.com/sunny.png")),
            fallback.getOrNull(),
        )
        verify(exactly = 0) { prefs.getString(KEY_THUMBNAILS, null) }
    }

    @Test
    fun getThumbnails_remoteError_fallsBackToPrefsCache() = runTest {
        val cachedDtos = listOf(WeatherThumbnailDto(5, "Windy", "https://cdn.example.com/windy.png"))
        every { prefs.getString(KEY_THUMBNAILS, null) } returns gson.toJson(cachedDtos)
        coEvery { apiService.getWeatherThumbnails() } throws IOException("timeout")

        val repo = createRepository(StandardTestDispatcher(testScheduler))
        val result = repo.getThumbnails()

        assertTrue(result.isSuccess)
        assertEquals(
            listOf(WeatherThumbnail(5, "Windy", "https://cdn.example.com/windy.png")),
            result.getOrNull(),
        )
    }

    @Test
    fun getThumbnails_remoteErrorWithEmptyCache_returnsFailure() = runTest {
        val error = IOException("server error")
        coEvery { apiService.getWeatherThumbnails() } throws error

        val repo = createRepository(StandardTestDispatcher(testScheduler))
        val result = repo.getThumbnails()

        assertTrue(result.isFailure)
        assertSame(error, result.exceptionOrNull())
    }

    @Test
    fun getThumbnails_remoteErrorWithCorruptPrefsCache_returnsFailure() = runTest {
        val error = IOException("server error")
        every { prefs.getString(KEY_THUMBNAILS, null) } returns "{not valid json"
        coEvery { apiService.getWeatherThumbnails() } throws error

        val repo = createRepository(StandardTestDispatcher(testScheduler))
        val result = repo.getThumbnails()

        assertTrue(result.isFailure)
        assertSame(error, result.exceptionOrNull())
    }

    @Test
    fun getThumbnails_cancellationException_isRethrown() = runTest {
        val cachedDtos = listOf(WeatherThumbnailDto(5, "Windy", "https://cdn.example.com/windy.png"))
        every { prefs.getString(KEY_THUMBNAILS, null) } returns gson.toJson(cachedDtos)
        val cancellation = CancellationException("cancelled")
        coEvery { apiService.getWeatherThumbnails() } throws cancellation

        val repo = createRepository(StandardTestDispatcher(testScheduler))
        try {
            repo.getThumbnails()
            fail("Expected CancellationException to be rethrown")
        } catch (e: CancellationException) {
            assertEquals(cancellation.message, e.message)
        }
        verify(exactly = 0) { prefs.getString(any(), any()) }
        verify(exactly = 0) { editor.putString(any(), any()) }
    }

    private fun createRepository(dispatcher: kotlinx.coroutines.CoroutineDispatcher) =
        WeatherThumbnailRepositoryImpl(
            context = context,
            weatherApiService = apiService,
            gson = gson,
            ioDispatcher = dispatcher,
        )

    private companion object {
        const val PREFS_NAME = "weather_thumbnail_cache"
        const val KEY_THUMBNAILS = "thumbnails_json"
    }
}
