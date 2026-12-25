package com.phamthang.base.data.repository

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.phamthang.base.data.remote.WeatherApiService
import com.phamthang.base.data.remote.WeatherThumbnailDto
import com.phamthang.base.data.remote.toDomainOrNull
import com.phamthang.base.domain.model.WeatherThumbnail
import com.phamthang.base.domain.repository.WeatherThumbnailRepository
import com.phamthang.launcher.common.IoDispatcher
import com.phamthang.launcher.common.LauncherGson
import com.phamthang.launcher.common.suspendRunCatching
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

class WeatherThumbnailRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val weatherApiService: WeatherApiService,
    @param:LauncherGson private val gson: Gson,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : WeatherThumbnailRepository {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    @Volatile
    private var memoryCache: List<WeatherThumbnail> = emptyList()

    override suspend fun getThumbnails(): Result<List<WeatherThumbnail>> =
        withContext(ioDispatcher) {
            val result = suspendRunCatching {
                val remote = weatherApiService.getWeatherThumbnails()
                val mapped = remote.mapNotNull { it.toDomainOrNull() }
                if (mapped.isNotEmpty()) {
                    memoryCache = mapped
                    saveToPrefs(remote)
                    mapped
                } else {
                    loadFallbackCache()
                }
            }
            result.fold(
                onSuccess = { Result.success(it) },
                onFailure = { throwable ->
                    val cached = loadFallbackCache()
                    if (cached.isNotEmpty()) Result.success(cached) else Result.failure(throwable)
                },
            )
        }

    private fun saveToPrefs(dtos: List<WeatherThumbnailDto>) {
        runCatching {
            prefs.edit().putString(KEY_THUMBNAILS, gson.toJson(dtos)).apply()
        }
    }

    private fun loadFallbackCache(): List<WeatherThumbnail> {
        if (memoryCache.isNotEmpty()) return memoryCache
        val raw = prefs.getString(KEY_THUMBNAILS, null) ?: return emptyList()
        return runCatching {
            val type = object : TypeToken<List<WeatherThumbnailDto>>() {}.type
            val list: List<WeatherThumbnailDto> = gson.fromJson(raw, type) ?: emptyList()
            list.mapNotNull { it.toDomainOrNull() }.also { memoryCache = it }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val PREFS_NAME = "weather_thumbnail_cache"
        const val KEY_THUMBNAILS = "thumbnails_json"
    }
}
