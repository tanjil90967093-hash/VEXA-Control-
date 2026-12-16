package com.example.data

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    AUTO("Auto")
}

enum class OverlayButtonShape(val label: String) {
    CIRCLE("Circle"),
    ROUNDED_SQUARE("Rounded"),
    PILL("Pill"),
    SHARP("Sharp")
}

enum class OverlayIconStyle(val label: String) {
    ROUNDED("Rounded"),
    OUTLINED("Outlined"),
    CHEVRON("Chevron"),
    MINIMAL("Minimal")
}

enum class OverlayPositionPreset(val label: String) {
    TOP_LEFT("Top Left"),
    TOP_RIGHT("Top Right"),
    CENTER_LEFT("Mid Left"),
    CENTER_RIGHT("Mid Right"),
    BOTTOM_LEFT("Bottom Left"),
    BOTTOM_RIGHT("Bottom Right"),
    CUSTOM("Custom Drag")
}

enum class PowerActionMode(val label: String) {
    WAKE_ORB("AOD Wake Orb"),
    LOCK_SCREEN("Deep Sleep Lock")
}

data class VexaSettings(
    val overlayX: Int = 24,
    val overlayY: Int = 340,
    val powerOverlayX: Int = -1,
    val powerOverlayY: Int = -1,
    val positionPreset: OverlayPositionPreset = OverlayPositionPreset.CENTER_RIGHT,
    val buttonSizeDp: Int = 52,
    val opacity: Float = 0.92f,
    val buttonColorArgb: Long = 0xFF00E5C3L,
    val backgroundColorArgb: Long = 0xFF111620L,
    val buttonShape: OverlayButtonShape = OverlayButtonShape.ROUNDED_SQUARE,
    val borderRadiusDp: Int = 16,
    val iconStyle: OverlayIconStyle = OverlayIconStyle.ROUNDED,
    val animationsEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val floatingVisible: Boolean = true,
    val volumeUpEnabled: Boolean = true,
    val volumeDownEnabled: Boolean = true,
    val muteButtonEnabled: Boolean = true,
    val powerButtonEnabled: Boolean = true,
    val powerActionMode: PowerActionMode = PowerActionMode.WAKE_ORB,
    val wakeOrbPositionPercent: Int = 82,
    val wakeOrbSizeDp: Int = 72,
    val requireBiometricOnWakeOrb: Boolean = false,
    val waveToWakeEnabled: Boolean = false,
    val liftShakeToWakeEnabled: Boolean = false,
    val autoDockToEdge: Boolean = true,
    val snapToEdge: Boolean = false,
    val showSystemVolumeUi: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true
)

object VexaColorPresets {
    val buttonColors: List<Pair<String, Long>> = listOf(
        "Electric Cyan" to 0xFF00E5C3L,
        "Cobalt Blue" to 0xFF4F8BFFL,
        "Emerald" to 0xFF10B981L,
        "Amber Signal" to 0xFFF59E0BL,
        "Titanium White" to 0xFFF1F5F9L,
        "Crimson" to 0xFFEF4444L
    )

    val backgroundColors: List<Pair<String, Long>> = listOf(
        "Obsidian" to 0xFF111620L,
        "Pure Black" to 0xFF05070AL,
        "Slate Navy" to 0xFF1E293BL,
        "Deep Teal" to 0xFF0B2926L,
        "Graphite" to 0xFF27272AL,
        "Frosted Light" to 0xFFE2E8F0L
    )
}
