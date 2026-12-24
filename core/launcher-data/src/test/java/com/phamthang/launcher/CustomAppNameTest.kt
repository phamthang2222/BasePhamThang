package com.phamthang.launcher

import com.phamthang.launcher.domain.repository.CustomAppNameRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomAppNameTest {

    @Test
    fun maxNameLength_isTwenty() {
        assertEquals(20, CustomAppNameRepository.MAX_NAME_LENGTH)
    }

    @Test
    fun normalizeOverride_trimsWhitespaceAndCapsAtMaxLength() {
        assertEquals(
            "My Camera",
            CustomAppNameRepository.normalizeOverride("  My Camera  ", "Camera"),
        )
        assertEquals(
            "12345678901234567890",
            CustomAppNameRepository.normalizeOverride("1234567890123456789012345", "Camera"),
        )
        assertEquals(
            "1234567890123456789",
            CustomAppNameRepository.normalizeOverride("1234567890123456789 extra", "Camera"),
        )
    }

    @Test
    fun normalizeOverride_revertsToNullWhenEmptyOrMatchesOriginal() {
        assertNull(CustomAppNameRepository.normalizeOverride("", "Camera"))
        assertNull(CustomAppNameRepository.normalizeOverride("   \t\n  ", "Camera"))
        assertNull(CustomAppNameRepository.normalizeOverride("Camera", "Camera"))
        assertNull(CustomAppNameRepository.normalizeOverride("  Camera  ", "Camera"))
        assertNull(
            CustomAppNameRepository.normalizeOverride(
                "Very Long Official Application Name",
                "Very Long Official Application Name",
            ),
        )
    }

    @Test
    fun resolveLabel_prefersOverrideAndFallsBackToOriginal() {
        val overrides = mapOf("com.example/.Cam" to "Snap")

        assertEquals(
            "Snap",
            CustomAppNameRepository.resolveLabel("com.example/.Cam", "Camera", overrides),
        )
        assertEquals(
            "Maps",
            CustomAppNameRepository.resolveLabel("com.example/.Maps", "Maps", overrides),
        )
        assertEquals(
            "Camera",
            CustomAppNameRepository.resolveLabel("com.example/.Cam", "Camera", emptyMap()),
        )
    }
}
