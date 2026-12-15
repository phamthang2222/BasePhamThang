package com.phamthang.base.model.outfit

import android.graphics.Bitmap
import androidx.annotation.StringRes
import com.esotericsoftware.spine.android.AndroidSkeletonDrawable
import com.phamthang.base.R

/**
 * One dress-up slot. Each slot maps to a folder of Spine skins in the editor
 * (e.g. skins named "hair/brown", "hair/pink" belong to [HAIR]).
 * Only one skin per slot is worn at a time; [optional] slots can be left empty.
 */
enum class OutfitCategory(
    val skinPrefix: String,
    @StringRes val titleRes: Int,
    val optional: Boolean
) {
    CLOTHES("clothes/", R.string.outfit_category_clothes, false),
    LEGS("legs/", R.string.outfit_category_legs, false),
    HAIR("hair/", R.string.outfit_category_hair, false),
    ACCESSORIES("accessories/", R.string.outfit_category_accessories, true),
    EYES("eyes/", R.string.outfit_category_eyes, false),
    EYELIDS("eyelids/", R.string.outfit_category_eyelids, false),
    NOSE("nose/", R.string.outfit_category_nose, false);

    companion object {
        fun fromSkinName(skinName: String): OutfitCategory? =
            entries.firstOrNull { skinName.startsWith(it.skinPrefix) }
    }
}

data class OutfitItem(
    val skinName: String,
    val category: OutfitCategory
)

data class OutfitCatalog(
    /** Skin that is always worn (body, head...). */
    val baseSkinName: String,
    val items: Map<OutfitCategory, List<OutfitItem>>
)

/** A worn outfit: at most one skin name per category. */
typealias Outfit = Map<OutfitCategory, String?>

/**
 * Loaded Spine character ready to be rendered.
 * [drawable] holds the skeleton, atlas and animation state; [thumbnails] maps skin name to preview.
 */
data class DressUpCharacter(
    val drawable: AndroidSkeletonDrawable,
    val catalog: OutfitCatalog,
    val thumbnails: Map<String, Bitmap>
)
