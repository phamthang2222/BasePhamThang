package com.phamthang.base.repository

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.phamthang.base.model.WeatherThumbnail
import com.phamthang.base.model.WeatherThumbnailDto
import com.phamthang.base.model.toDomainOrNull
import com.phamthang.base.retrofit.WeatherApiService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WeatherThumbnailRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val weatherApiService: WeatherApiService,
) : WeatherThumbnailRepository {

    private val gson = Gson()
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    @Volatile
    private var memoryCache: List<WeatherThumbnail> = emptyList()

    override suspend fun getThumbnails(): Result<List<WeatherThumbnail>> = withContext(Dispatchers.IO) {
        Log.d(TAG, "Fetching weather thumbnails from WeatherApiService...")
        runCatching {
            val remote = weatherApiService.getWeatherThumbnails()
            val mapped = remote.mapNotNull { it.toDomainOrNull() }
            Log.d(TAG, "API returned remote=${remote.size}, mapped=${mapped.size}: ${mapped.joinToString { "${it.name}->${it.thumbnailUrl}" }}")
            if (mapped.isNotEmpty()) {
                memoryCache = mapped
                saveToPrefs(remote)
                mapped
            } else {
                loadFallbackCache()
            }
        }.recoverCatching { throwable ->
            Log.e(TAG, "API fetch failed, trying cache", throwable)
            val cached = loadFallbackCache()
            Log.d(TAG, "Fallback cache size=${cached.size}")
            if (cached.isNotEmpty()) cached else throw throwable
        }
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
        const val TAG = "WeatherHeroBg"
        const val PREFS_NAME = "weather_thumbnail_cache"
        const val KEY_THUMBNAILS = "thumbnails_json"
    }
}
