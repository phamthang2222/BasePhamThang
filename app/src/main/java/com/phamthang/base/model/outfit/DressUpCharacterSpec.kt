package com.phamthang.base.model.outfit

import androidx.annotation.StringRes
import com.phamthang.base.R

/** How wearable items are cut out of a Spine file. */
sealed interface OutfitSource {

    /**
     * Each skin is one item, its category given by the skin-name prefix
     * (e.g. "hair/brown" -> HAIR). Used by side-view "mix-and-match".
     */
    data class SkinPerItem(val prefixes: Map<OutfitCategory, String>) : OutfitSource

    /**
     * Each skin is a whole character; an item is that character's attachments on a
     * group of slots (its hair, its top...). Lets parts of different characters be mixed.
     * Used by front-view "chibi-stickers".
     */
    data class SlotGroups(val groups: Map<OutfitCategory, Set<String>>) : OutfitSource
}

/**
 * Spine 4.2 sample characters (Esoteric Software, Spine Runtimes License - evaluation only).
 * A real character = one more entry here, assets in assets/spine/.
 */
enum class DressUpCharacterSpec(
    @StringRes val titleRes: Int,
    val atlasPath: String,
    val skeletonPath: String,
    /** Skin always worn underneath the items (body...), null if the default skin is enough. */
    val baseSkinName: String?,
    val idleAnimation: String,
    /** Played once after each outfit change, then back to idle. */
    val changeAnimation: String?,
    val source: OutfitSource,
    /** Item ids worn at start; categories not listed take their first item. */
    val defaultItemIds: List<String>
) {
    SIDE_VIEW(
        titleRes = R.string.dress_up_character_side,
        atlasPath = "spine/mix-and-match.atlas",
        skeletonPath = "spine/mix-and-match-pro.skel",
        baseSkinName = "skin-base",
        idleAnimation = "idle",
        changeAnimation = "dress-up",
        source = OutfitSource.SkinPerItem(
            mapOf(
                OutfitCategory.CLOTHES to "clothes/",
                OutfitCategory.LEGS to "legs/",
                OutfitCategory.HAIR to "hair/",
                OutfitCategory.ACCESSORIES to "accessories/",
                OutfitCategory.EYES to "eyes/",
                OutfitCategory.EYELIDS to "eyelids/",
                OutfitCategory.NOSE to "nose/"
            )
        ),
        defaultItemIds = listOf(
            "clothes/dress-blue", "legs/boots-pink", "hair/long-blue-with-scarf",
            "eyes/violet", "eyelids/girly", "nose/short"
        )
    ),

    FRONT_VIEW(
        titleRes = R.string.dress_up_character_front,
        atlasPath = "spine/chibi-stickers.atlas",
        skeletonPath = "spine/chibi-stickers.skel",
        baseSkinName = null,
        idleAnimation = "movement/idle-front",
        changeAnimation = "emotes/hooray",
        source = OutfitSource.SlotGroups(
            mapOf(
                OutfitCategory.HAIR to setOf(
                    "back-hair", "back-hair-long", "hair-side-r", "hair-side-l", "hair-front",
                    "hair-decoration", "strawberries-decoration",
                    "hat-border-back", "hat-border", "hat-top"
                ),
                OutfitCategory.FACE to setOf(
                    "head-base", "ear-r", "ear-l", "blush-r", "blush-l", "beard", "mouth",
                    "eye-r", "eye-sparkle-r", "eye-l", "eye-sparkle-l",
                    "eyebrow-r", "eyebrow-l", "face-cover"
                ),
                OutfitCategory.CLOTHES to setOf(
                    "body", "collar", "body-decoration", "belt",
                    "arm-r", "arm-l", "glove-r", "glove-l",
                    "arm-decoration-r", "arm-decoration-l", "bracelet-r", "bracelet-l",
                    "arm-shoulder-decoration-r", "arm-shoulder-decoration-l"
                ),
                OutfitCategory.LEGS to setOf(
                    "skirt", "leg-r", "leg-l", "leg-decoration-r", "leg-decoration-l"
                ),
                OutfitCategory.ACCESSORIES to setOf(
                    "glasses", "glasses-side-l", "glasses-side-r", "glasses-shadow", "shield", "sword"
                )
            )
        ),
        defaultItemIds = listOf(
            OutfitCategory.HAIR, OutfitCategory.FACE, OutfitCategory.CLOTHES, OutfitCategory.LEGS
        ).map { slotGroupItemId("misaki", it) }
    );

    companion object {
        fun slotGroupItemId(skinName: String, category: OutfitCategory) = "$skinName|${category.name}"
    }
}
