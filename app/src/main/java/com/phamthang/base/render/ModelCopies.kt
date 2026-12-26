package com.phamthang.base.render

import android.opengl.Matrix
import com.google.android.filament.Engine
import com.google.android.filament.Scene
import com.google.android.filament.gltfio.FilamentInstance
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.render.effect.EffectModel
import com.phamthang.base.render.effect.Joint

/** Copies of one model from Blender. They share their shape, so a copy costs little memory. */
class ModelCopies(
    private val engine: Engine,
    private val scene: Scene,
    private val loader: ModelLoader,
    path: String,
    count: Int
) {
    private val model = loader.load(path, count)
    private val unused = ArrayDeque(model.copies)

    /**
     * Hands out the next copy.
     *
     * @param part shows only the objects whose name starts with this
     */
    fun take(part: String): EffectModel = Copy(unused.removeFirst(), part)

    fun destroy() {
        model.copies.forEach { scene.removeEntities(it.entities) }
        loader.unload(model)
    }

    /** A bone of a shape that can bend. Unbent, all of them stand above each other. */
    private class Bone(val entity: Int, val rest: FloatArray) {
        val height: Float get() = rest[13]
    }

    private inner class Copy(private val instance: FilamentInstance, part: String) : EffectModel {

        private val entities = instance.entities
            .filter { model.asset.getName(it).orEmpty().startsWith(part) }
            .toIntArray()
        private val materials = instance.materialInstances
            .map { it to (model.emission[it.name] ?: 1f) }
        private val bones = instance.entities
            .filter { model.asset.getName(it).orEmpty().startsWith("$part$BONE") }
            .map { Bone(it, restOf(it)) }
        private val headHeight = bones.maxOfOrNull(Bone::height) ?: 0f
        private val transform = FloatArray(16)
        private val boneTransform = FloatArray(16)
        private var isInScene = false

        override fun show(
            center: Vec3, right: Vec3, up: Vec3, normal: Vec3, radius: Float, brightness: Float, phase: Float
        ) {
            setInScene(true)
            val animator = instance.animator
            for (index in 0 until animator.animationCount) {
                animator.applyAnimation(index, phase.mod(animator.getAnimationDuration(index)))
            }
            setBrightness(brightness)
            setColumn(0, right, radius)
            setColumn(1, up, radius)
            setColumn(2, normal, radius)
            setColumn(3, center, 1f)
            transform[15] = 1f
            val manager = engine.transformManager
            manager.setTransform(manager.getInstance(instance.root), transform)
        }

        override fun showAlong(size: Float, brightness: Float, spine: (behindHead: Float) -> Joint) {
            setInScene(true)
            setBrightness(brightness)
            val manager = engine.transformManager
            manager.openLocalTransformTransaction()
            for (bone in bones) {
                val joint = spine((headHeight - bone.height) * size)
                val scale = size * joint.scale
                setColumn(0, joint.back, scale)
                setColumn(1, joint.forward, scale)
                setColumn(2, joint.back cross joint.forward, scale)
                // Turns the shape around the bone, and not around its own middle.
                setColumn(3, joint.position - joint.forward * (bone.height * scale), 1f)
                transform[15] = 1f
                Matrix.multiplyMM(boneTransform, 0, transform, 0, bone.rest, 0)
                manager.setTransform(manager.getInstance(bone.entity), boneTransform)
            }
            manager.commitLocalTransformTransaction()
            instance.animator.updateBoneMatrices()
        }

        private fun restOf(entity: Int): FloatArray {
            val manager = engine.transformManager
            return manager.getTransform(manager.getInstance(entity), FloatArray(16))
        }

        private fun setBrightness(brightness: Float) {
            for ((material, emission) in materials) {
                material.setParameter("emissiveStrength", emission * brightness)
            }
        }

        override fun hide() = setInScene(false)

        private fun setColumn(column: Int, value: Vec3, scale: Float) {
            transform[column * 4] = value.x * scale
            transform[column * 4 + 1] = value.y * scale
            transform[column * 4 + 2] = value.z * scale
        }

        private fun setInScene(visible: Boolean) {
            if (visible == isInScene) return
            isInScene = visible
            if (visible) scene.addEntities(entities) else scene.removeEntities(entities)
        }
    }

    private companion object {
        /** Follows the name of the part in the names of its bones. */
        const val BONE = "_bone_"
    }
}
