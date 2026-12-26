package com.phamthang.base.render

import android.content.res.AssetManager
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Loads the .glb models exported from Blender. */
class ModelLoader(engine: Engine, private val assets: AssetManager) {

    private val materials = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materials, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)

    fun load(path: String): FilamentAsset {
        val bytes = assets.open(path).use { it.readBytes() }
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes)
        buffer.rewind()
        val model = requireNotNull(assetLoader.createAsset(buffer)) { "Cannot read model $path" }
        resourceLoader.loadResources(model)
        model.releaseSourceData()
        return model
    }

    fun unload(model: FilamentAsset) = assetLoader.destroyAsset(model)

    fun destroy() {
        resourceLoader.destroy()
        assetLoader.destroy()
        materials.destroyMaterials()
        materials.destroy()
    }
}
