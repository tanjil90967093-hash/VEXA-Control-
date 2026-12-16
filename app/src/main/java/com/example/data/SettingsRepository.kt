package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

private object DataStoreRegistry {
    private val instances = ConcurrentHashMap<String, DataStore<Preferences>>()

    fun getOrCreate(context: Context): DataStore<Preferences> {
        val appContext = context.applicationContext ?: context
        val file = appContext.preferencesDataStoreFile("vexa_control_prefs")
        val key = runCatching { file.canonicalPath }.getOrElse { file.absolutePath }
        return instances[key] ?: synchronized(this) {
            instances.getOrPut(key) {
                PreferenceDataStoreFactory.create(
                    produceFile = { file }
                )
            }
        }
    }
}

class SettingsRepository(private val context: Context) {

    private val dataStore: DataStore<Preferences> = DataStoreRegistry.getOrCreate(context)

    private object Keys {
        val OVERLAY_X = intPreferencesKey("overlay_x")
        val OVERLAY_Y = intPreferencesKey("overlay_y")
        val POWER_OVERLAY_X = intPreferencesKey("power_overlay_x")
        val POWER_OVERLAY_Y = intPreferencesKey("power_overlay_y")
        val POSITION_PRESET = stringPreferencesKey("position_preset")
        val BUTTON_SIZE_DP = intPreferencesKey("button_size_dp")
        val OPACITY = floatPreferencesKey("opacity")
        val BUTTON_COLOR_ARGB = longPreferencesKey("button_color_argb")
        val BACKGROUND_COLOR_ARGB = longPreferencesKey("background_color_argb")
        val BUTTON_SHAPE = stringPreferencesKey("button_shape")
        val BORDER_RADIUS_DP = intPreferencesKey("border_radius_dp")
        val ICON_STYLE = stringPreferencesKey("icon_style")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FLOATING_VISIBLE = booleanPreferencesKey("floating_visible")
        val VOLUME_UP_ENABLED = booleanPreferencesKey("volume_up_enabled")
        val VOLUME_DOWN_ENABLED = booleanPreferencesKey("volume_down_enabled")
        val MUTE_BUTTON_ENABLED = booleanPreferencesKey("mute_button_enabled")
        val POWER_BUTTON_ENABLED = booleanPreferencesKey("power_button_enabled")
        val POWER_ACTION_MODE = stringPreferencesKey("power_action_mode")
        val WAKE_ORB_POSITION_PERCENT = intPreferencesKey("wake_orb_position_percent")
        val WAKE_ORB_SIZE_DP = intPreferencesKey("wake_orb_size_dp")
        val REQUIRE_BIOMETRIC_ON_WAKE_ORB = booleanPreferencesKey("require_biometric_on_wake_orb")
        val WAVE_TO_WAKE_ENABLED = booleanPreferencesKey("wave_to_wake_enabled")
        val LIFT_SHAKE_TO_WAKE_ENABLED = booleanPreferencesKey("lift_shake_to_wake_enabled")
        val AUTO_DOCK_TO_EDGE = booleanPreferencesKey("auto_dock_to_edge")
        val SNAP_TO_EDGE = booleanPreferencesKey("snap_to_edge")
        val SHOW_SYSTEM_VOLUME_UI = booleanPreferencesKey("show_system_volume_ui")
        val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
    }

    val settingsFlow: Flow<VexaSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            VexaSettings(
                overlayX = prefs[Keys.OVERLAY_X] ?: 24,
                overlayY = prefs[Keys.OVERLAY_Y] ?: 340,
                powerOverlayX = prefs[Keys.POWER_OVERLAY_X] ?: -1,
                powerOverlayY = prefs[Keys.POWER_OVERLAY_Y] ?: -1,
                positionPreset = prefs[Keys.POSITION_PRESET]?.let {
                    runCatching { OverlayPositionPreset.valueOf(it) }.getOrNull()
                } ?: OverlayPositionPreset.CENTER_RIGHT,
                buttonSizeDp = (prefs[Keys.BUTTON_SIZE_DP] ?: 52).coerceIn(48, 76),
                opacity = (prefs[Keys.OPACITY] ?: 0.92f).coerceIn(0.35f, 1.0f),
                buttonColorArgb = prefs[Keys.BUTTON_COLOR_ARGB] ?: 0xFF00E5C3L,
                backgroundColorArgb = prefs[Keys.BACKGROUND_COLOR_ARGB] ?: 0xFF111620L,
                buttonShape = prefs[Keys.BUTTON_SHAPE]?.let {
                    runCatching { OverlayButtonShape.valueOf(it) }.getOrNull()
                } ?: OverlayButtonShape.ROUNDED_SQUARE,
                borderRadiusDp = (prefs[Keys.BORDER_RADIUS_DP] ?: 16).coerceIn(0, 32),
                iconStyle = prefs[Keys.ICON_STYLE]?.let {
                    runCatching { OverlayIconStyle.valueOf(it) }.getOrNull()
                } ?: OverlayIconStyle.ROUNDED,
                animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
                themeMode = prefs[Keys.THEME_MODE]?.let {
                    runCatching { ThemeMode.valueOf(it) }.getOrNull()
                } ?: ThemeMode.DARK,
                floatingVisible = prefs[Keys.FLOATING_VISIBLE] ?: true,
                volumeUpEnabled = prefs[Keys.VOLUME_UP_ENABLED] ?: true,
                volumeDownEnabled = prefs[Keys.VOLUME_DOWN_ENABLED] ?: true,
                muteButtonEnabled = prefs[Keys.MUTE_BUTTON_ENABLED] ?: true,
                powerButtonEnabled = prefs[Keys.POWER_BUTTON_ENABLED] ?: true,
                powerActionMode = prefs[Keys.POWER_ACTION_MODE]?.let {
                    runCatching { PowerActionMode.valueOf(it) }.getOrNull()
                } ?: PowerActionMode.WAKE_ORB,
                wakeOrbPositionPercent = (prefs[Keys.WAKE_ORB_POSITION_PERCENT] ?: 82).coerceIn(65, 90),
                wakeOrbSizeDp = (prefs[Keys.WAKE_ORB_SIZE_DP] ?: 72).coerceIn(56, 96),
                requireBiometricOnWakeOrb = prefs[Keys.REQUIRE_BIOMETRIC_ON_WAKE_ORB] ?: false,
                waveToWakeEnabled = prefs[Keys.WAVE_TO_WAKE_ENABLED] ?: false,
                liftShakeToWakeEnabled = prefs[Keys.LIFT_SHAKE_TO_WAKE_ENABLED] ?: false,
                autoDockToEdge = prefs[Keys.AUTO_DOCK_TO_EDGE] ?: true,
                snapToEdge = prefs[Keys.SNAP_TO_EDGE] ?: false,
                showSystemVolumeUi = prefs[Keys.SHOW_SYSTEM_VOLUME_UI] ?: true,
                hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK_ENABLED] ?: true
            )
        }

    suspend fun updateOverlayPosition(x: Int, y: Int, preset: OverlayPositionPreset = OverlayPositionPreset.CUSTOM) {
        dataStore.edit { prefs ->
            prefs[Keys.OVERLAY_X] = x
            prefs[Keys.OVERLAY_Y] = y
            prefs[Keys.POSITION_PRESET] = preset.name
        }
    }

    suspend fun updatePowerOverlayPosition(x: Int, y: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.POWER_OVERLAY_X] = x
            prefs[Keys.POWER_OVERLAY_Y] = y
        }
    }

    suspend fun updatePositionPreset(preset: OverlayPositionPreset) {
        dataStore.edit { prefs ->
            prefs[Keys.POSITION_PRESET] = preset.name
        }
    }

    suspend fun updateButtonSize(sizeDp: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.BUTTON_SIZE_DP] = sizeDp.coerceIn(48, 76)
        }
    }

    suspend fun updateOpacity(opacity: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.OPACITY] = opacity.coerceIn(0.35f, 1.0f)
        }
    }

    suspend fun updateButtonColor(argb: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.BUTTON_COLOR_ARGB] = argb
        }
    }

    suspend fun updateBackgroundColor(argb: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_COLOR_ARGB] = argb
        }
    }

    suspend fun updateButtonShape(shape: OverlayButtonShape) {
        dataStore.edit { prefs ->
            prefs[Keys.BUTTON_SHAPE] = shape.name
        }
    }

    suspend fun updateBorderRadius(radiusDp: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.BORDER_RADIUS_DP] = radiusDp.coerceIn(0, 32)
        }
    }

    suspend fun updateIconStyle(style: OverlayIconStyle) {
        dataStore.edit { prefs ->
            prefs[Keys.ICON_STYLE] = style.name
        }
    }

    suspend fun updateAnimationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ANIMATIONS_ENABLED] = enabled
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun updateFloatingVisible(visible: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.FLOATING_VISIBLE] = visible
        }
    }

    suspend fun updateVolumeUpEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.VOLUME_UP_ENABLED] = enabled
        }
    }

    suspend fun updateVolumeDownEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.VOLUME_DOWN_ENABLED] = enabled
        }
    }

    suspend fun updateMuteButtonEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.MUTE_BUTTON_ENABLED] = enabled
        }
    }

    suspend fun updatePowerButtonEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.POWER_BUTTON_ENABLED] = enabled
        }
    }

    suspend fun updatePowerActionMode(mode: PowerActionMode) {
        dataStore.edit { prefs ->
            prefs[Keys.POWER_ACTION_MODE] = mode.name
        }
    }

    suspend fun updateWakeOrbPositionPercent(percent: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.WAKE_ORB_POSITION_PERCENT] = percent.coerceIn(65, 90)
        }
    }

    suspend fun updateWakeOrbSizeDp(sizeDp: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.WAKE_ORB_SIZE_DP] = sizeDp.coerceIn(56, 96)
        }
    }

    suspend fun updateRequireBiometricOnWakeOrb(required: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.REQUIRE_BIOMETRIC_ON_WAKE_ORB] = required
        }
    }

    suspend fun updateWaveToWakeEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.WAVE_TO_WAKE_ENABLED] = enabled
        }
    }

    suspend fun updateLiftShakeToWakeEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.LIFT_SHAKE_TO_WAKE_ENABLED] = enabled
        }
    }

    suspend fun updateAutoDockToEdge(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_DOCK_TO_EDGE] = enabled
        }
    }

    suspend fun updateSnapToEdge(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SNAP_TO_EDGE] = enabled
        }
    }

    suspend fun updateShowSystemVolumeUi(show: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SHOW_SYSTEM_VOLUME_UI] = show
        }
    }

    suspend fun updateHapticFeedbackEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.HAPTIC_FEEDBACK_ENABLED] = enabled
        }
    }

    suspend fun resetToDefaults() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
