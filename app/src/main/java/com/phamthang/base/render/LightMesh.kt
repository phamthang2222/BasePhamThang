package com.phamthang.base.render

import android.content.res.AssetManager
import com.google.android.filament.Box
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndexBuffer
import com.google.android.filament.Material
import com.google.android.filament.RenderableManager
import com.google.android.filament.Scene
import com.google.android.filament.VertexBuffer
import com.google.android.filament.VertexBuffer.AttributeType
import com.google.android.filament.VertexBuffer.VertexAttribute
import com.phamthang.base.render.effect.LightBatch
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Draws a [LightBatch] with Filament. */
class LightMesh(
    private val engine: Engine,
    private val scene: Scene,
    assets: AssetManager,
    capacity: Int
) {
    private class Frame(val vertices: VertexBuffer, val data: ByteBuffer)

    private val material: Material
    private val indices: IndexBuffer
    private val entity = EntityManager.get().create()
    private var isInScene = false

    /** The GPU may still be reading the last frames, so they take turns. */
    private val frames: List<Frame>
    private var next = 0

    init {
        val payload = assets.open(MATERIAL_PATH).use { it.readBytes() }.toDirectBuffer()
        material = Material.Builder().payload(payload, payload.remaining()).build(engine)
        indices = createIndices(capacity)
        frames = List(FRAMES) { createFrame(capacity) }
        RenderableManager.Builder(1)
            .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, frames[0].vertices, indices)
            .material(0, material.defaultInstance)
            .boundingBox(Box(0f, 0f, 0f, BOUNDS, BOUNDS, BOUNDS))
            .culling(false)
            .castShadows(false)
            .receiveShadows(false)
            .build(engine, entity)
    }

    /** Shows the shapes of [batch] in the next frame that is rendered. */
    fun show(batch: LightBatch) {
        setInScene(batch.shapeCount > 0)
        if (!isInScene) return
        val frame = frames[next]
        next = (next + 1) % frames.size
        val floats = batch.shapeCount * LightBatch.FLOATS_PER_SHAPE
        frame.data.clear()
        frame.data.asFloatBuffer().put(batch.vertices, 0, floats)
        frame.vertices.setBufferAt(engine, 0, frame.data, 0, floats * Float.SIZE_BYTES)
        val manager = engine.renderableManager
        manager.setGeometryAt(
            manager.getInstance(entity), 0, RenderableManager.PrimitiveType.TRIANGLES,
            frame.vertices, indices, 0, batch.shapeCount * INDICES_PER_SHAPE
        )
    }

    fun destroy() {
        setInScene(false)
        engine.destroyEntity(entity)
        EntityManager.get().destroy(entity)
        frames.forEach { engine.destroyVertexBuffer(it.vertices) }
        engine.destroyIndexBuffer(indices)
        engine.destroyMaterial(material)
    }

    private fun setInScene(visible: Boolean) {
        if (visible == isInScene) return
        isInScene = visible
        if (visible) scene.addEntity(entity) else scene.removeEntity(entity)
    }

    private fun createFrame(capacity: Int): Frame {
        val stride = LightBatch.FLOATS_PER_VERTEX * Float.SIZE_BYTES
        val vertices = VertexBuffer.Builder()
            .bufferCount(1)
            .vertexCount(capacity * LightBatch.VERTICES_PER_SHAPE)
            .attribute(VertexAttribute.POSITION, 0, AttributeType.FLOAT3, 0, stride)
            .attribute(VertexAttribute.UV0, 0, AttributeType.FLOAT2, 3 * Float.SIZE_BYTES, stride)
            .attribute(VertexAttribute.COLOR, 0, AttributeType.FLOAT4, 5 * Float.SIZE_BYTES, stride)
            .build(engine)
        val bytes = capacity * LightBatch.FLOATS_PER_SHAPE * Float.SIZE_BYTES
        return Frame(vertices, ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder()))
    }

    /** Two triangles per shape. */
    private fun createIndices(capacity: Int): IndexBuffer {
        val count = capacity * INDICES_PER_SHAPE
        val data = ByteBuffer.allocateDirect(count * Short.SIZE_BYTES).order(ByteOrder.nativeOrder())
        for (shape in 0 until capacity) {
            val first = shape * LightBatch.VERTICES_PER_SHAPE
            for (corner in CORNERS) data.putShort((first + corner).toShort())
        }
        data.flip()
        return IndexBuffer.Builder()
            .indexCount(count)
            .bufferType(IndexBuffer.Builder.IndexType.USHORT)
            .build(engine)
            .apply { setBuffer(engine, data) }
    }

    private fun ByteArray.toDirectBuffer(): ByteBuffer =
        ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder()).put(this).apply { flip() }

    private companion object {
        const val MATERIAL_PATH = "materials/light.filamat"
        const val FRAMES = 3
        const val INDICES_PER_SHAPE = 6
        const val BOUNDS = 20f
        val CORNERS = intArrayOf(0, 1, 2, 2, 1, 3)
    }
}
