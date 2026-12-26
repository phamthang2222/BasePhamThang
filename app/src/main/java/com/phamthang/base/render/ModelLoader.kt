package com.phamthang.base.render

import android.content.res.AssetManager
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.FilamentInstance
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import java.nio.ByteBuffer
import java.nio.ByteOrder

class LoadedModel(
    val asset: FilamentAsset,
    /** Each copy can be placed and animated on its own. */
    val copies: List<FilamentInstance>,
    /** The emission strength of each material, by name, as it was set in Blender. */
    val emission: Map<String, Float>
)

/** Loads the .glb models exported from the Blender files in tools/blender. */
class ModelLoader(engine: Engine, private val assets: AssetManager) {

    private val materials = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materials, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)

    fun load(path: String, copies: Int): LoadedModel {
        val bytes = assets.open(path).use { it.readBytes() }
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes)
        buffer.rewind()
        val instances = arrayOfNulls<FilamentInstance>(copies)
        val asset = requireNotNull(assetLoader.createInstancedAsset(buffer, instances)) { "Cannot read $path" }
        resourceLoader.loadResources(asset)
        asset.releaseSourceData()
        return LoadedModel(asset, instances.filterNotNull(), GlbMaterials.readEmission(bytes))
    }

    fun unload(model: LoadedModel) = assetLoader.destroyAsset(model.asset)

    fun destroy() {
        resourceLoader.destroy()
        assetLoader.destroy()
        materials.destroyMaterials()
        materials.destroy()
    }
}
