package com.phamthang.base.render

import com.google.android.filament.Engine
import com.google.android.filament.Scene
import com.google.android.filament.gltfio.FilamentAsset
import com.phamthang.base.domain.hand.PalmPose

/** A spinning magic circle that floats on an open palm. The spin itself is animated in Blender. */
class MagicCircle(
    private val engine: Engine,
    private val scene: Scene,
    private val loader: ModelLoader
) {
    private val model: FilamentAsset = loader.load(MODEL_PATH)
    private val transform = FloatArray(16)

    /** 0 while hidden, 1 when fully grown. */
    private var growth = 0f
    private var isInScene = false
    private var lastPalm: PalmPose? = null

    /**
     * @param seconds time since the effect started
     * @param step time since the previous call, in seconds
     * @param palm the open palm, or null to let the circle shrink away where it was last seen
     */
    fun update(seconds: Float, step: Float, palm: PalmPose?, space: ViewSpace) {
        if (palm != null) lastPalm = palm
        val change = step / if (palm != null) GROW_SECONDS else -SHRINK_SECONDS
        growth = (growth + change).coerceIn(0f, 1f)
        val target = lastPalm
        setInScene(growth > 0f && target != null)
        if (!isInScene || target == null) return

        val animator = model.instance.animator
        for (index in 0 until animator.animationCount) {
            animator.applyAnimation(index, seconds % animator.getAnimationDuration(index))
        }
        val eased = growth * growth * (3 - 2 * growth)
        place(target, space, target.size * RADIUS_PER_PALM * eased)
    }

    private fun place(palm: PalmPose, space: ViewSpace, relativeRadius: Float) {
        val radius = relativeRadius * space.height
        val right = palm.up cross palm.normal
        listOf(right, palm.up, palm.normal).forEachIndexed { column, axis ->
            transform[column * 4] = axis.x * radius
            transform[column * 4 + 1] = axis.y * radius
            transform[column * 4 + 2] = axis.z * radius
            transform[column * 4 + 3] = 0f
        }
        transform[12] = (palm.centerX - 0.5f) * space.width
        transform[13] = (0.5f - palm.centerY) * space.height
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

    fun destroy() {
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

/** Size of the visible area at the distance where effects are placed. */
data class ViewSpace(val width: Float, val height: Float)
