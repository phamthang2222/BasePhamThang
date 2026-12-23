package com.phamthang.base.repository

import com.phamthang.base.model.WeatherThumbnail

/** Repository supplying weather hero background thumbnails from API with local cache. */
interface WeatherThumbnailRepository {
    suspend fun getThumbnails(): Result<List<WeatherThumbnail>>
}
