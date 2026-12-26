package com.phamthang.base.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the real files, so an export that the app cannot use fails here and not on a phone. */
class GlbMaterialsTest {

    private val folder = File("src/main/assets/models")

    @Test
    fun `reads the emission that was set in Blender`() {
        val emission = GlbMaterials.readEmission(File(folder, "magic_circle.glb").readBytes())
        assertEquals(setOf("gold", "amber"), emission.keys)
        assertEquals(2.2f, emission.getValue("gold"), 0.001f)
    }

    @Test
    fun `every material in every model glows`() {
        val files = folder.listFiles { file -> file.extension == "glb" }.orEmpty()
        assertEquals(4, files.size)
        for (file in files) {
            val emission = GlbMaterials.readEmission(file.readBytes())
            assertTrue(file.name, emission.isNotEmpty() && emission.values.all { it > 0f })
        }
    }
}
