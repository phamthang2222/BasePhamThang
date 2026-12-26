package com.phamthang.base.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture

/** What it takes to show an effect. */
class EffectDesign(
    /** Name of the Blender file, without its extension. */
    val file: String,
    /** How many times [newForms] asks for a model. */
    val modelCount: Int,
    /** Creates the forms for one hand. */
    val newForms: (NewModel) -> Map<HandGesture, EffectForm>
)

val Effect.design: EffectDesign
    get() = when (this) {
        Effect.LIGHTNING -> EffectDesign("lightning", LIGHTNING_MODELS) { lightningForms(newModel = it) }
        Effect.ENERGY -> EffectDesign("energy", ENERGY_MODELS) { energyForms(newModel = it) }
        Effect.STARS -> EffectDesign("stars", STAR_MODELS) { starForms(newModel = it) }
        Effect.MAGIC_CIRCLE -> EffectDesign("magic_circle", CIRCLE_MODELS) { magicCircleForms(it) }
        Effect.FIRE -> EffectDesign("fire", FIRE_MODELS) { fireForms(newModel = it) }
        Effect.ICE -> EffectDesign("ice", ICE_MODELS) { iceForms(newModel = it) }
        Effect.MUSIC -> EffectDesign("music", MUSIC_MODELS) { musicForms(newModel = it) }
        Effect.SWORDS -> EffectDesign("swords", SWORD_MODELS) { swordForms(newModel = it) }
        Effect.WATER -> EffectDesign("water", WATER_MODELS) { waterForms(newModel = it) }
        Effect.DRAGON -> EffectDesign("dragon", DRAGON_MODELS) { dragonForms(newModel = it) }
    }
