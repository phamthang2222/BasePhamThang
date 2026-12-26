package com.phamthang.base.render

import com.google.android.filament.Engine
import com.google.android.filament.Scene
import com.google.android.filament.gltfio.FilamentAsset
import kotlin.math.cos
import kotlin.math.sin

/** The spinning magic circle. The spin itself is animated in Blender. */
class MagicCircle(
    private val engine: Engine,
    private val scene: Scene,
    private val loader: ModelLoader
) {
    private val model: FilamentAsset = loader.load(MODEL_PATH)
    private val transform = FloatArray(16)

    init {
        scene.addEntities(model.entities)
    }

    fun update(seconds: Float) {
        val animator = model.instance.animator
        for (index in 0 until animator.animationCount) {
            animator.applyAnimation(index, seconds % animator.getAnimationDuration(index))
        }
        sway(seconds)
    }

    /** Swings the circle left and right so its depth is visible. */
    private fun sway(seconds: Float) {
        val angle = MAX_SWAY * sin(seconds * SWAY_SPEED)
        val c = cos(angle)
        val s = sin(angle)
        transform.fill(0f)
        transform[0] = c
        transform[2] = -s
        transform[5] = 1f
        transform[8] = s
        transform[10] = c
        transform[15] = 1f
        val manager = engine.transformManager
        manager.setTransform(manager.getInstance(model.root), transform)
    }

    fun destroy() {
        scene.removeEntities(model.entities)
        loader.unload(model)
    }

    private companion object {
        const val MODEL_PATH = "models/magic_circle.glb"
        const val MAX_SWAY = 0.6f
        const val SWAY_SPEED = 0.9f
    }
}
