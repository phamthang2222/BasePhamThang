package com.phamthang.base.render

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.render.effect.design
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
        assertEquals(Effect.entries.map { "${it.design.file}.glb" }.sorted(), files.map(File::getName).sorted())
        for (file in files) {
            val emission = GlbMaterials.readEmission(file.readBytes())
            assertTrue(file.name, emission.isNotEmpty() && emission.values.all { it > 0f })
        }
    }

    @Test
    fun `every model has a shape for every gesture`() {
        for (file in folder.listFiles { file -> file.extension == "glb" }.orEmpty()) {
            // The names of the objects are in the JSON at the start of the file.
            val text = file.readText(Charsets.ISO_8859_1)
            for (gesture in HandGesture.entries) {
                assertTrue("${file.name} $gesture", "\"name\":\"${gesture.name.lowercase()}" in text)
            }
        }
    }
}
