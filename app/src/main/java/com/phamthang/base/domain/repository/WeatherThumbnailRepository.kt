package com.phamthang.base.domain.repository

import com.phamthang.base.domain.model.WeatherThumbnail

/** Repository supplying weather hero background thumbnails from API with local cache. */
interface WeatherThumbnailRepository {
    suspend fun getThumbnails(): Result<List<WeatherThumbnail>>
}
