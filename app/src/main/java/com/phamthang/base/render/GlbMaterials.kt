package com.phamthang.base.render

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reads from a .glb file what Filament does not tell. */
object GlbMaterials {

    private const val HEADER_BYTES = 12
    private const val CHUNK_HEADER_BYTES = 8

    /** The emission strength of each material, by name. It is 1 where the file does not say. */
    fun readEmission(glb: ByteArray): Map<String, Float> {
        // The first chunk of the file is a JSON description of everything in it.
        val length = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN).getInt(HEADER_BYTES)
        val json = String(glb, HEADER_BYTES + CHUNK_HEADER_BYTES, length, Charsets.UTF_8)
        val materials = JsonParser.parseString(json).asJsonObject.getAsJsonArray("materials") ?: return emptyMap()
        return materials.map { it.asJsonObject }.associate { material ->
            material.get("name")?.asString.orEmpty() to (material.emissionStrength() ?: 1f)
        }
    }

    private fun JsonObject.emissionStrength(): Float? = getAsJsonObject("extensions")
        ?.getAsJsonObject("KHR_materials_emissive_strength")
        ?.get("emissiveStrength")
        ?.asFloat
}
