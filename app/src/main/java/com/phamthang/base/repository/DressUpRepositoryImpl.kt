package com.phamthang.base.repository

import android.content.Context
import android.graphics.Bitmap
import com.esotericsoftware.spine.Skeleton
import com.esotericsoftware.spine.SkeletonData
import com.esotericsoftware.spine.android.AndroidSkeletonDrawable
import com.esotericsoftware.spine.android.SkeletonRenderer
import com.phamthang.base.extention.logDebug
import com.phamthang.base.model.outfit.DressUpCharacter
import com.phamthang.base.model.outfit.DressUpCharacterSpec
import com.phamthang.base.model.outfit.OutfitCatalog
import com.phamthang.base.model.outfit.OutfitItem
import com.phamthang.base.model.outfit.OutfitSkinBuilder
import com.phamthang.base.model.outfit.OutfitSource
import com.phamthang.base.model.outfit.slotGroupItemId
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
    private val cache = mutableMapOf<DressUpCharacterSpec, DressUpCharacter>()

    override suspend fun loadCharacter(spec: DressUpCharacterSpec): Result<DressUpCharacter> = mutex.withLock {
        cache[spec]?.let { return@withLock Result.success(it) }
        withContext(Dispatchers.IO) {
            runCatching {
                val drawable = AndroidSkeletonDrawable.fromAsset(spec.atlasPath, spec.skeletonPath, context)
                val catalog = buildCatalog(drawable.skeletonData, spec.source)
                val thumbnails = renderThumbnails(drawable.skeletonData, catalog)
                DressUpCharacter(spec, drawable, catalog, thumbnails).also { cache[spec] = it }
            }
        }
    }

    private fun buildCatalog(data: SkeletonData, source: OutfitSource): OutfitCatalog {
        val skinNames = data.skins.map { it.name }.filter { it != DEFAULT_SKIN }
        val items = when (source) {
            is OutfitSource.SkinPerItem -> skinNames.mapNotNull { name ->
                source.prefixes.entries.firstOrNull { name.startsWith(it.value) }?.let { (category, prefix) ->
                    OutfitItem(id = name, label = name.removePrefix(prefix), category = category, sourceSkin = name)
                }
            }

            is OutfitSource.SlotGroups -> skinNames.flatMap { name ->
                val usedSlots = slotNamesUsedBy(data, name)
                source.groups.mapNotNull { (category, slots) ->
                    // Only offer the part if this character actually draws something there.
                    if (usedSlots.none { it in slots }) return@mapNotNull null
                    OutfitItem(
                        id = slotGroupItemId(name, category),
                        label = name,
                        category = category,
                        sourceSkin = name,
                        slots = slots
                    )
                }
            }
        }
        return OutfitCatalog(items.groupBy { it.category })
    }

    private fun slotNamesUsedBy(data: SkeletonData, skinName: String): Set<String> {
        val skin = data.findSkin(skinName) ?: return emptySet()
        return skin.attachments.map { data.slots[it.slotIndex].name }.toSet()
    }

    /** Renders each item alone on a throwaway skeleton so the main one is untouched. */
    private fun renderThumbnails(data: SkeletonData, catalog: OutfitCatalog): Map<String, Bitmap> {
        val renderer = SkeletonRenderer()
        val skeleton = Skeleton(data)
        val size = Constants.Spine.THUMBNAIL_SIZE_PX
        return catalog.items.values.flatten().associate { item ->
            skeleton.setSkin(OutfitSkinBuilder.build(data, null, listOf(item)))
            skeleton.setToSetupPose()
            skeleton.update(0f)
            skeleton.updateWorldTransform(Skeleton.Physics.update)
            item.id to renderer.renderToBitmap(size, size, Constants.Spine.THUMBNAIL_BG, skeleton)
        }
    }

    private companion object {
        const val DEFAULT_SKIN = "default"
    }
}
