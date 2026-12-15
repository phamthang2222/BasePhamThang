package com.phamthang.base.model.outfit

import com.esotericsoftware.spine.SkeletonData
import com.esotericsoftware.spine.Skin

/** Builds the runtime Spine skin for a set of worn items. Pure, no Android dependency. */
object OutfitSkinBuilder {

    fun build(data: SkeletonData, baseSkinName: String?, items: Collection<OutfitItem>): Skin {
        val skin = Skin("outfit")
        baseSkinName?.let { data.findSkin(it) }?.let { skin.addSkin(it) }
        items.forEach { addItem(skin, data, it) }
        return skin
    }

    private fun addItem(target: Skin, data: SkeletonData, item: OutfitItem) {
        val source = data.findSkin(item.sourceSkin) ?: return
        val slotNames = item.slots
        if (slotNames == null) {
            target.addSkin(source)
            return
        }
        // Skin-specific bones/constraints must come along, or weighted meshes on them won't show.
        for (bone in source.bones) if (!target.bones.contains(bone, true)) target.bones.add(bone)
        for (constraint in source.constraints) {
            if (!target.constraints.contains(constraint, true)) target.constraints.add(constraint)
        }
        val slotIndexes = slotNames.mapNotNull { data.findSlot(it)?.index }.toSet()
        for (entry in source.attachments) {
            if (entry.slotIndex in slotIndexes) target.setAttachment(entry.slotIndex, entry.name, entry.attachment)
        }
    }
}
