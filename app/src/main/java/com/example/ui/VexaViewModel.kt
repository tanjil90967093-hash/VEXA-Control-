package com.example.ui

import android.app.Application
import android.content.Context
import android.provider.Settings
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.biometric.BiometricAuthManager
import com.example.biometric.BiometricAuthResult
import com.example.biometric.BiometricCapabilities
import com.example.compatibility.DeviceCompatibilityAnalyzer
import com.example.compatibility.DeviceCompatibilityReport
import com.example.data.OverlayButtonShape
import com.example.data.OverlayIconStyle
import com.example.data.OverlayPositionPreset
import com.example.data.PowerActionMode
import com.example.data.SettingsRepository
import com.example.data.ThemeMode
import com.example.data.VexaSettings
import com.example.permissions.PermissionDashboardSnapshot
import com.example.permissions.PermissionManager
import com.example.service.FloatingServiceRuntimeState
import com.example.service.FloatingServiceStateHolder
import com.example.service.FloatingVolumeService
import com.example.service.VexaAccessibilityService
import com.example.ui.wake.VexaWakePadActivity
import com.example.volume.VolumeController
import com.example.volume.VolumeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VexaMainUiState(
    val settings: VexaSettings = VexaSettings(),
    val volumeState: VolumeState = VolumeState(),
    val serviceState: FloatingServiceRuntimeState = FloatingServiceRuntimeState(),
    val permissions: PermissionDashboardSnapshot? = null,
    val biometricCapabilities: BiometricCapabilities? = null,
    val biometricResult: BiometricAuthResult = BiometricAuthResult.Idle,
    val allowDeviceCredentialFallback: Boolean = true,
    val compatibilityReport: DeviceCompatibilityReport? = null,
    val statusBannerMessage: String? = null
)

class VexaViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)
    private val volumeController = VolumeController(appContext)

    private val _biometricResult = MutableStateFlow<BiometricAuthResult>(BiometricAuthResult.Idle)
    private val _allowCredentialFallback = MutableStateFlow(true)
    private val _permissionsSnapshot = MutableStateFlow(PermissionManager.inspect(appContext, true))
    private val _biometricCapabilities = MutableStateFlow(BiometricAuthManager.inspectCapabilities(appContext))
    private val _compatibilityReport = MutableStateFlow(DeviceCompatibilityAnalyzer.analyze(appContext))
    private val _statusBanner = MutableStateFlow<String?>(null)

    private val dynamicStates = combine(
        _permissionsSnapshot,
        _biometricCapabilities,
        _biometricResult,
        _allowCredentialFallback,
        _compatibilityReport,
        _statusBanner
    ) { values ->
        DynamicSnapshot(
            permissions = values[0] as PermissionDashboardSnapshot,
            biometricCapabilities = values[1] as BiometricCapabilities,
            biometricResult = values[2] as BiometricAuthResult,
            allowCredentialFallback = values[3] as Boolean,
            compatibilityReport = values[4] as DeviceCompatibilityReport,
            statusBanner = values[5] as String?
        )
    }

    val uiState: StateFlow<VexaMainUiState> = combine(
        settingsRepository.settingsFlow,
        volumeController.observeVolumeState(),
        FloatingServiceStateHolder.state,
        dynamicStates
    ) { settings, volume, service, dynamic ->
        VexaMainUiState(
            settings = settings,
            volumeState = volume,
            serviceState = service,
            permissions = dynamic.permissions,
            biometricCapabilities = dynamic.biometricCapabilities,
            biometricResult = dynamic.biometricResult,
            allowDeviceCredentialFallback = dynamic.allowCredentialFallback,
            compatibilityReport = dynamic.compatibilityReport,
            statusBannerMessage = dynamic.statusBanner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VexaMainUiState(
            permissions = _permissionsSnapshot.value,
            biometricCapabilities = _biometricCapabilities.value,
            compatibilityReport = _compatibilityReport.value
        )
    )

    private val _lastHapticSetting = MutableStateFlow(true)
    val lastHapticSetting: StateFlow<Boolean> = _lastHapticSetting.asStateFlow()
    private val _lastPowerButtonSetting = MutableStateFlow(true)
    private val _lastSensorWakeSetting = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _lastHapticSetting.value = settings.hapticFeedbackEnabled
                _lastPowerButtonSetting.value = settings.powerButtonEnabled
                _lastSensorWakeSetting.value =
                    settings.waveToWakeEnabled || settings.liftShakeToWakeEnabled
                _permissionsSnapshot.value = PermissionManager.inspect(
                    context = appContext,
                    hapticEnabled = settings.hapticFeedbackEnabled,
                    powerButtonEnabled = settings.powerButtonEnabled,
                    sensorWakeEnabled = _lastSensorWakeSetting.value
                )
            }
        }
    }

    fun refreshSystemDiagnostics() {
        _permissionsSnapshot.value = PermissionManager.inspect(
            context = appContext,
            hapticEnabled = _lastHapticSetting.value,
            powerButtonEnabled = _lastPowerButtonSetting.value,
            sensorWakeEnabled = _lastSensorWakeSetting.value
        )
        _biometricCapabilities.value = BiometricAuthManager.inspectCapabilities(appContext)
        _compatibilityReport.value = DeviceCompatibilityAnalyzer.analyze(appContext)
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    // Floating service controls
    fun startFloatingService(onNeedsOverlayPermission: () -> Unit) {
        refreshSystemDiagnostics()
        if (!Settings.canDrawOverlays(appContext)) {
            _statusBanner.value = "Grant 'Display over other apps' first so the floating volume controls can appear."
            onNeedsOverlayPermission()
            return
        }
        viewModelScope.launch {
            if (!uiState.value.settings.floatingVisible) {
                settingsRepository.updateFloatingVisible(true)
            }
            FloatingVolumeService.start(appContext)
            _statusBanner.value = "Floating Volume Controller started."
        }
    }

    fun stopFloatingService() {
        FloatingVolumeService.stop(appContext)
        _statusBanner.value = "Floating Volume Controller stopped."
    }

    fun toggleFloatingVisibility() {
        val next = !uiState.value.settings.floatingVisible
        viewModelScope.launch {
            settingsRepository.updateFloatingVisible(next)
        }
    }

    // Direct AudioManager controls
    fun volumeUp() {
        val s = uiState.value.settings
        volumeController.volumeUp(showSystemUi = s.showSystemVolumeUi, vibrate = s.hapticFeedbackEnabled)
    }

    fun volumeDown() {
        val s = uiState.value.settings
        volumeController.volumeDown(showSystemUi = s.showSystemVolumeUi, vibrate = s.hapticFeedbackEnabled)
    }

    fun toggleMute() {
        val s = uiState.value.settings
        volumeController.toggleMute(showSystemUi = s.showSystemVolumeUi, vibrate = s.hapticFeedbackEnabled)
    }

    fun setVolumeLevel(level: Int) {
        volumeController.setVolumeLevel(level, showSystemUi = uiState.value.settings.showSystemVolumeUi)
    }

    // Preferences updates
    fun updatePositionPreset(preset: OverlayPositionPreset) {
        viewModelScope.launch { settingsRepository.updatePositionPreset(preset) }
    }

    fun updateButtonSize(sizeDp: Int) {
        viewModelScope.launch { settingsRepository.updateButtonSize(sizeDp) }
    }

    fun updateOpacity(opacity: Float) {
        viewModelScope.launch { settingsRepository.updateOpacity(opacity) }
    }

    fun updateButtonColor(argb: Long) {
        viewModelScope.launch { settingsRepository.updateButtonColor(argb) }
    }

    fun updateBackgroundColor(argb: Long) {
        viewModelScope.launch { settingsRepository.updateBackgroundColor(argb) }
    }

    fun updateButtonShape(shape: OverlayButtonShape) {
        viewModelScope.launch { settingsRepository.updateButtonShape(shape) }
    }

    fun updateBorderRadius(radiusDp: Int) {
        viewModelScope.launch { settingsRepository.updateBorderRadius(radiusDp) }
    }

    fun updateIconStyle(style: OverlayIconStyle) {
        viewModelScope.launch { settingsRepository.updateIconStyle(style) }
    }

    fun updateAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateAnimationsEnabled(enabled) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.updateThemeMode(mode) }
    }

    fun updateVolumeUpEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateVolumeUpEnabled(enabled) }
    }

    fun updateVolumeDownEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateVolumeDownEnabled(enabled) }
    }

    fun updateMuteButtonEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateMuteButtonEnabled(enabled) }
    }

    fun updatePowerButtonEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updatePowerButtonEnabled(enabled) }
    }

    fun updatePowerActionMode(mode: PowerActionMode) {
        viewModelScope.launch { settingsRepository.updatePowerActionMode(mode) }
    }

    fun updateWakeOrbPositionPercent(percent: Int) {
        viewModelScope.launch { settingsRepository.updateWakeOrbPositionPercent(percent) }
    }

    fun updateWakeOrbSizeDp(sizeDp: Int) {
        viewModelScope.launch { settingsRepository.updateWakeOrbSizeDp(sizeDp) }
    }

    fun updateRequireBiometricOnWakeOrb(required: Boolean) {
        viewModelScope.launch { settingsRepository.updateRequireBiometricOnWakeOrb(required) }
    }

    fun updateWaveToWakeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateWaveToWakeEnabled(enabled) }
    }

    fun updateLiftShakeToWakeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateLiftShakeToWakeEnabled(enabled) }
    }

    fun launchWakePad() {
        VexaWakePadActivity.launch(appContext)
    }

    fun triggerConfiguredPowerAction(onNeedsAccessibility: () -> Unit) {
        if (uiState.value.settings.powerActionMode == PowerActionMode.WAKE_ORB) {
            VexaWakePadActivity.launch(appContext)
        } else {
            triggerLockScreen(onNeedsAccessibility)
        }
    }

    fun triggerLockScreen(onNeedsAccessibility: () -> Unit) {
        if (!VexaAccessibilityService.lockScreen()) {
            _statusBanner.value = "Enable 'VEXA Power & Lock Action' in Accessibility Settings to lock the screen."
            onNeedsAccessibility()
        }
    }

    fun triggerPowerMenu(onNeedsAccessibility: () -> Unit) {
        if (!VexaAccessibilityService.openPowerMenu()) {
            _statusBanner.value = "Enable 'VEXA Power & Lock Action' in Accessibility Settings to open the Power Menu."
            onNeedsAccessibility()
        }
    }

    fun updateAutoDockToEdge(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateAutoDockToEdge(enabled) }
    }

    fun updateSnapToEdge(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateSnapToEdge(enabled) }
    }

    fun updateShowSystemVolumeUi(show: Boolean) {
        viewModelScope.launch { settingsRepository.updateShowSystemVolumeUi(show) }
    }

    fun updateHapticFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateHapticFeedbackEnabled(enabled) }
    }

    fun resetAppearanceDefaults() {
        viewModelScope.launch {
            settingsRepository.resetToDefaults()
            _statusBanner.value = "Restored VEXA default appearance and control preferences."
        }
    }

    // Biometric actions
    fun setAllowCredentialFallback(allow: Boolean) {
        _allowCredentialFallback.value = allow
    }

    fun launchBiometricPrompt(activity: FragmentActivity) {
        refreshSystemDiagnostics()
        val prevFailed = (_biometricResult.value as? BiometricAuthResult.FailedAttempt)?.attemptCount ?: 0
        BiometricAuthManager.authenticate(
            activity = activity,
            allowDeviceCredentialFallback = _allowCredentialFallback.value,
            previousFailedCount = prevFailed
        ) { result ->
            _biometricResult.value = result
        }
    }

    fun resetBiometricResult() {
        _biometricResult.value = BiometricAuthResult.Idle
    }

    private data class DynamicSnapshot(
        val permissions: PermissionDashboardSnapshot,
        val biometricCapabilities: BiometricCapabilities,
        val biometricResult: BiometricAuthResult,
        val allowCredentialFallback: Boolean,
        val compatibilityReport: DeviceCompatibilityReport,
        val statusBanner: String?
    )
}
