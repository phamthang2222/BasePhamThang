package com.phamthang.base.model.outfit

import android.graphics.Bitmap
import androidx.annotation.StringRes
import com.esotericsoftware.spine.android.AndroidSkeletonDrawable
import com.phamthang.base.R

/** One dress-up slot shown as a tab. Only one item per category is worn at a time. */
enum class OutfitCategory(
    @StringRes val titleRes: Int,
    /** Optional categories can be left empty (tap the worn item again to take it off). */
    val optional: Boolean
) {
    CLOTHES(R.string.outfit_category_clothes, false),
    LEGS(R.string.outfit_category_legs, false),
    HAIR(R.string.outfit_category_hair, false),
    FACE(R.string.outfit_category_face, false),
    ACCESSORIES(R.string.outfit_category_accessories, true),
    EYES(R.string.outfit_category_eyes, false),
    EYELIDS(R.string.outfit_category_eyelids, false),
    NOSE(R.string.outfit_category_nose, false)
}

/**
 * A wearable item.
 * @param sourceSkin Spine skin the item comes from.
 * @param slots null = the whole skin is the item; otherwise only the skin's attachments on these slots.
 */
data class OutfitItem(
    val id: String,
    val label: String,
    val category: OutfitCategory,
    val sourceSkin: String,
    val slots: Set<String>? = null
)

data class OutfitCatalog(val items: Map<OutfitCategory, List<OutfitItem>>) {
    private val byId: Map<String, OutfitItem> = items.values.flatten().associateBy { it.id }
    fun find(id: String?): OutfitItem? = id?.let { byId[it] }
}

/** A worn outfit: at most one item id per category. */
typealias Outfit = Map<OutfitCategory, String?>

/** A loaded Spine character ready to render. [thumbnails] maps item id to preview. */
data class DressUpCharacter(
    val spec: DressUpCharacterSpec,
    val drawable: AndroidSkeletonDrawable,
    val catalog: OutfitCatalog,
    val thumbnails: Map<String, Bitmap>
)
