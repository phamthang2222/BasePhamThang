package com.phamthang.base.repository

import android.content.Context
import android.graphics.Bitmap
import com.esotericsoftware.spine.Skeleton
import com.esotericsoftware.spine.SkeletonData
import com.esotericsoftware.spine.android.AndroidSkeletonDrawable
import com.esotericsoftware.spine.android.SkeletonRenderer
import com.phamthang.base.model.outfit.DressUpCharacter
import com.phamthang.base.model.outfit.OutfitCatalog
import com.phamthang.base.model.outfit.OutfitCategory
import com.phamthang.base.model.outfit.OutfitItem
import com.phamthang.base.utils.Constants
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

class DressUpRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : DressUpRepository {

    private val mutex = Mutex()
    private var cached: DressUpCharacter? = null

    override suspend fun loadCharacter(): Result<DressUpCharacter> = mutex.withLock {
        cached?.let { return@withLock Result.success(it) }
        withContext(Dispatchers.IO) {
            runCatching {
                val drawable = AndroidSkeletonDrawable.fromAsset(
                    Constants.Spine.DRESS_UP_ATLAS,
                    Constants.Spine.DRESS_UP_SKELETON,
                    context
                )
                val catalog = buildCatalog(drawable.skeletonData)
                val thumbnails = renderThumbnails(drawable.skeletonData, catalog)
                DressUpCharacter(drawable, catalog, thumbnails).also { cached = it }
            }
        }
    }

    private fun buildCatalog(data: SkeletonData): OutfitCatalog {
        val items = data.skins
            .mapNotNull { skin ->
                OutfitCategory.fromSkinName(skin.name)?.let { OutfitItem(skin.name, it) }
            }
            .groupBy { it.category }
        return OutfitCatalog(baseSkinName = Constants.Spine.DRESS_UP_BASE_SKIN, items = items)
    }

    /** Renders each skin alone on a throwaway skeleton so the main one is untouched. */
    private fun renderThumbnails(data: SkeletonData, catalog: OutfitCatalog): Map<String, Bitmap> {
        val renderer = SkeletonRenderer()
        val skeleton = Skeleton(data)
        val size = Constants.Spine.THUMBNAIL_SIZE_PX
        return catalog.items.values.flatten().associate { item ->
            skeleton.setSkin(item.skinName)
            skeleton.setToSetupPose()
            skeleton.update(0f)
            skeleton.updateWorldTransform(Skeleton.Physics.update)
            item.skinName to renderer.renderToBitmap(size, size, Constants.Spine.THUMBNAIL_BG, skeleton)
        }
    }
}
