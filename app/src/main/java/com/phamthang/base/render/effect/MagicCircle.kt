package com.phamthang.base.render.effect

import com.google.android.filament.Engine
import com.google.android.filament.Scene
import com.google.android.filament.gltfio.FilamentAsset
import com.phamthang.base.render.ModelLoader

/** A spinning magic circle that floats on an open palm. The spin itself is animated in Blender. */
class MagicCircle(
    private val engine: Engine,
    private val scene: Scene,
    private val loader: ModelLoader
) : HandEffect {

    private val model: FilamentAsset = loader.load(MODEL_PATH)
    private val transform = FloatArray(16)

    /** 0 while hidden, 1 when fully grown. */
    private var growth = 0f
    private var isInScene = false

    /** Where the circle was last seen. It shrinks away there. */
    private var lastHand: HandInSpace? = null

    override fun update(frame: EffectFrame, lights: LightBatch) {
        lastHand = frame.hand ?: lastHand
        val seconds = if (frame.hand != null) GROW_SECONDS else SHRINK_SECONDS
        growth = approach(growth, if (frame.hand != null) 1f else 0f, frame.step / seconds)
        val hand = lastHand
        setInScene(growth > 0f && hand != null)
        if (!isInScene || hand == null) return

        val animator = model.instance.animator
        for (index in 0 until animator.animationCount) {
            animator.applyAnimation(index, frame.time % animator.getAnimationDuration(index))
        }
        place(hand, radius = hand.size * RADIUS_PER_PALM * ease(growth))
    }

    private fun place(hand: HandInSpace, radius: Float) {
        val right = hand.up cross hand.normal
        listOf(right, hand.up, hand.normal).forEachIndexed { column, axis ->
            transform[column * 4] = axis.x * radius
            transform[column * 4 + 1] = axis.y * radius
            transform[column * 4 + 2] = axis.z * radius
            transform[column * 4 + 3] = 0f
        }
        transform[12] = hand.center.x
        transform[13] = hand.center.y
        transform[14] = 0f
        transform[15] = 1f
        val manager = engine.transformManager
        manager.setTransform(manager.getInstance(model.root), transform)
    }

    private fun setInScene(visible: Boolean) {
        if (visible == isInScene) return
        isInScene = visible
        if (visible) scene.addEntities(model.entities) else scene.removeEntities(model.entities)
    }

    override fun destroy() {
        setInScene(false)
        loader.unload(model)
    }

    private companion object {
        const val MODEL_PATH = "models/magic_circle.glb"
        const val RADIUS_PER_PALM = 1.35f
        const val GROW_SECONDS = 0.35f
        const val SHRINK_SECONDS = 0.2f
    }
}
