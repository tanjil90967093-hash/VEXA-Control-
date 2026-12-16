package com.example

import com.example.compatibility.DeviceCompatibilityAnalyzer
import com.example.data.OverlayButtonShape
import com.example.data.OverlayIconStyle
import com.example.data.OverlayPositionPreset
import com.example.data.PowerActionMode
import com.example.data.ThemeMode
import com.example.data.VexaSettings
import com.example.volume.VolumeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `volume state percentage clamps correctly`() {
        assertEquals(0, VolumeState(current = 0, max = 15, min = 0).percentage)
        assertEquals(100, VolumeState(current = 15, max = 15, min = 0).percentage)
        assertEquals(53, VolumeState(current = 8, max = 15, min = 0).percentage)
        assertTrue(VolumeState(current = 0, max = 15, min = 0, isMuted = true).isMuted)
    }

    @Test
    fun `oem guidance covers major Android manufacturers`() {
        val xiaomi = DeviceCompatibilityAnalyzer.buildOemGuidance("Xiaomi", "Redmi")
        val samsung = DeviceCompatibilityAnalyzer.buildOemGuidance("samsung", "samsung")
        val realme = DeviceCompatibilityAnalyzer.buildOemGuidance("Realme", "Realme")
        val oppo = DeviceCompatibilityAnalyzer.buildOemGuidance("OPPO", "OPPO")
        val vivo = DeviceCompatibilityAnalyzer.buildOemGuidance("vivo", "vivo")
        val motorola = DeviceCompatibilityAnalyzer.buildOemGuidance("motorola", "motorola")
        val pixel = DeviceCompatibilityAnalyzer.buildOemGuidance("Google", "Pixel 9")

        assertTrue(xiaomi.recommendedSteps.isNotEmpty())
        assertTrue(samsung.osSkinLabel.contains("One UI"))
        assertTrue(realme.osSkinLabel.contains("ColorOS"))
        assertTrue(oppo.osSkinLabel.contains("ColorOS"))
        assertTrue(vivo.osSkinLabel.contains("Funtouch"))
        assertTrue(motorola.manufacturerName.contains("Motorola"))
        assertTrue(pixel.manufacturerName.contains("Pixel"))
    }

    @Test
    fun `default VexaSettings maintain safe touch targets and valid defaults`() {
        val defaults = VexaSettings()
        assertTrue(defaults.buttonSizeDp >= 48)
        assertTrue(defaults.muteButtonEnabled)
        assertTrue(defaults.powerButtonEnabled)
        assertEquals(PowerActionMode.WAKE_ORB, defaults.powerActionMode)
        assertTrue(defaults.wakeOrbSizeDp >= 56)
        assertTrue(defaults.wakeOrbPositionPercent in 65..90)
        assertTrue(defaults.autoDockToEdge)
        assertEquals(-1, defaults.powerOverlayX)
        assertFalse(defaults.snapToEdge)
        assertEquals(ThemeMode.DARK, defaults.themeMode)
        assertEquals(OverlayButtonShape.ROUNDED_SQUARE, defaults.buttonShape)
        assertEquals(OverlayIconStyle.ROUNDED, defaults.iconStyle)
        assertEquals(OverlayPositionPreset.CENTER_RIGHT, defaults.positionPreset)
    }
}
