package com.phamthang.base.ui.feature.dressup

import com.google.android.filament.Engine
import io.github.sceneview.model.ModelInstance

/**
 * Cho trang phục "đi theo" xương của avatar.
 *
 * Avatar và mỗi bộ đồ là các file GLB riêng, mỗi file mang 1 BẢN SAO của cùng skeleton
 * (cùng tên joint, cùng bind pose). Mỗi frame ta copy local transform của từng joint avatar
 * sang joint cùng tên của bộ đồ, rồi tính lại bone matrices cho bộ đồ. Nhờ vậy bộ đồ
 * không cần animation riêng: avatar chạy animation gì, quần áo biến dạng theo đúng như vậy.
 *
 * Gọi [apply] trong `onFrame` của SceneView (chạy SAU khi ModelNode đã áp animation
 * cho avatar và TRƯỚC khi render) nên không bị trễ 1 frame.
 */
class SkeletonSync(
    engine: Engine,
    source: ModelInstance,
    private val target: ModelInstance
) {
    private val transformManager = engine.transformManager
    private val scratch = FloatArray(16)

    /** Cặp [sourceTransformInstance, targetTransformInstance] nối tiếp nhau. */
    private val pairs: IntArray

    /** Số joint khớp được theo tên. Bằng 0 nghĩa là bộ đồ không cùng skeleton với avatar. */
    val matchedJointCount: Int get() = pairs.size / 2

    init {
        val sourceAsset = source.asset
        val sourceByName = HashMap<String, Int>()
        for (entity in source.entities) {
            val name = sourceAsset.getName(entity) ?: continue
            sourceByName.putIfAbsent(name, entity)
        }

        val targetAsset = target.asset
        val visited = HashSet<Int>()
        val list = ArrayList<Int>()
        for (skinIndex in 0 until target.skinCount) {
            for (joint in target.getJointsAt(skinIndex)) {
                if (!visited.add(joint)) continue
                val name = targetAsset.getName(joint) ?: continue
                val sourceEntity = sourceByName[name] ?: continue
                val sourceInstance = transformManager.getInstance(sourceEntity)
                val targetInstance = transformManager.getInstance(joint)
                if (sourceInstance != 0 && targetInstance != 0) {
                    list.add(sourceInstance)
                    list.add(targetInstance)
                }
            }
        }
        pairs = list.toIntArray()
    }

    fun apply() {
        if (pairs.isEmpty()) return
        var i = 0
        while (i < pairs.size) {
            transformManager.getTransform(pairs[i], scratch)
            transformManager.setTransform(pairs[i + 1], scratch)
            i += 2
        }
        target.animator.updateBoneMatrices()
    }
}
