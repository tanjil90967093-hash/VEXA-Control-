package com.example.biometric

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R

enum class BiometricCapabilityStatus {
    READY,
    NONE_ENROLLED,
    NO_HARDWARE,
    HARDWARE_UNAVAILABLE,
    SECURITY_UPDATE_REQUIRED,
    UNSUPPORTED
}

data class BiometricCapabilities(
    val strongBiometricStatus: BiometricCapabilityStatus,
    val weakOrCredentialStatus: BiometricCapabilityStatus,
    val hasHardware: Boolean,
    val hasEnrolledBiometrics: Boolean,
    val supportsDeviceCredentialFallback: Boolean,
    val statusSummary: String
)

sealed interface BiometricAuthResult {
    data object Idle : BiometricAuthResult
    data object Authenticating : BiometricAuthResult
    data class Succeeded(
        val authenticationType: String,
        val timestampMillis: Long
    ) : BiometricAuthResult
    data class FailedAttempt(val attemptCount: Int) : BiometricAuthResult
    data class Cancelled(val reason: String) : BiometricAuthResult
    data class Lockout(val isPermanent: Boolean, val message: String) : BiometricAuthResult
    data object NotEnrolled : BiometricAuthResult
    data class Error(val errorCode: Int, val message: String) : BiometricAuthResult
}

object BiometricAuthManager {

    fun inspectCapabilities(context: Context): BiometricCapabilities {
        val manager = BiometricManager.from(context)
        val strongCode = manager.canAuthenticate(BIOMETRIC_STRONG)
        val strongStatus = mapCode(strongCode)

        val fallbackAuthenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        } else {
            BIOMETRIC_WEAK or DEVICE_CREDENTIAL
        }
        val combinedCode = manager.canAuthenticate(fallbackAuthenticators)
        val combinedStatus = mapCode(combinedCode)

        val hasHardware = strongStatus != BiometricCapabilityStatus.NO_HARDWARE &&
            strongStatus != BiometricCapabilityStatus.UNSUPPORTED
        val hasEnrolled = strongStatus == BiometricCapabilityStatus.READY
        val supportsFallback = combinedStatus == BiometricCapabilityStatus.READY

        val summary = when (strongStatus) {
            BiometricCapabilityStatus.READY ->
                "Class 3 biometric hardware active and enrolled."
            BiometricCapabilityStatus.NONE_ENROLLED ->
                if (supportsFallback) {
                    "Biometric hardware detected, no fingerprint enrolled. Device PIN/Pattern/Password fallback is ready."
                } else {
                    "Biometric hardware detected, but no fingerprint or screen lock is enrolled in Android Settings."
                }
            BiometricCapabilityStatus.NO_HARDWARE ->
                if (supportsFallback) {
                    "No biometric sensor detected. Device credential fallback is available."
                } else {
                    "This device does not report supported biometric hardware."
                }
            BiometricCapabilityStatus.HARDWARE_UNAVAILABLE ->
                "Biometric sensor is temporarily busy or unavailable."
            BiometricCapabilityStatus.SECURITY_UPDATE_REQUIRED ->
                "A system security update is required before biometrics can be used."
            BiometricCapabilityStatus.UNSUPPORTED ->
                "Strong biometric authentication is unsupported on this OS configuration."
        }

        return BiometricCapabilities(
            strongBiometricStatus = strongStatus,
            weakOrCredentialStatus = combinedStatus,
            hasHardware = hasHardware,
            hasEnrolledBiometrics = hasEnrolled,
            supportsDeviceCredentialFallback = supportsFallback,
            statusSummary = summary
        )
    }

    private fun mapCode(code: Int): BiometricCapabilityStatus = when (code) {
        BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapabilityStatus.READY
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapabilityStatus.NONE_ENROLLED
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricCapabilityStatus.NO_HARDWARE
        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricCapabilityStatus.HARDWARE_UNAVAILABLE
        BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricCapabilityStatus.SECURITY_UPDATE_REQUIRED
        else -> BiometricCapabilityStatus.UNSUPPORTED
    }

    fun authenticate(
        activity: FragmentActivity,
        allowDeviceCredentialFallback: Boolean,
        previousFailedCount: Int,
        onResult: (BiometricAuthResult) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        var failedCount = previousFailedCount

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                val typeLabel = when (result.authenticationType) {
                    BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC -> "Biometric (Hardware Verified)"
                    BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL -> "Device Credential (PIN / Pattern / Password)"
                    else -> "Android System Verified"
                }
                onResult(
                    BiometricAuthResult.Succeeded(
                        authenticationType = typeLabel,
                        timestampMillis = System.currentTimeMillis()
                    )
                )
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                failedCount += 1
                onResult(BiometricAuthResult.FailedAttempt(failedCount))
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                val msg = errString.toString().ifBlank { "Authentication interrupted" }
                val mapped = when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_CANCELED -> BiometricAuthResult.Cancelled(msg)

                    BiometricPrompt.ERROR_LOCKOUT ->
                        BiometricAuthResult.Lockout(isPermanent = false, message = msg)

                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
                        BiometricAuthResult.Lockout(isPermanent = true, message = msg)

                    BiometricPrompt.ERROR_NO_BIOMETRICS ->
                        BiometricAuthResult.NotEnrolled

                    else -> BiometricAuthResult.Error(errorCode, msg)
                }
                onResult(mapped)
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)

        val promptBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.biometric_prompt_title))
            .setSubtitle(activity.getString(R.string.biometric_prompt_subtitle))
            .setDescription(activity.getString(R.string.biometric_prompt_description))
            .setConfirmationRequired(true)

        val capabilities = inspectCapabilities(activity)
        val useCredentialFallback = allowDeviceCredentialFallback && capabilities.supportsDeviceCredentialFallback

        if (useCredentialFallback) {
            val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BIOMETRIC_STRONG or DEVICE_CREDENTIAL
            } else {
                BIOMETRIC_WEAK or DEVICE_CREDENTIAL
            }
            promptBuilder.setAllowedAuthenticators(authenticators)
        } else {
            promptBuilder
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .setNegativeButtonText(activity.getString(R.string.biometric_prompt_negative))
        }

        onResult(BiometricAuthResult.Authenticating)

        try {
            prompt.authenticate(promptBuilder.build())
        } catch (e: Exception) {
            onResult(
                BiometricAuthResult.Error(
                    errorCode = -1,
                    message = e.localizedMessage ?: "Unable to launch BiometricPrompt on this device."
                )
            )
        }
    }

    fun createEnrollSettingsIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val enrollIntent = Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    BIOMETRIC_STRONG or DEVICE_CREDENTIAL
                )
            }
            if (enrollIntent.resolveActivity(context.packageManager) != null) {
                return enrollIntent
            }
        }
        val securityIntent = Intent(Settings.ACTION_SECURITY_SETTINGS)
        return if (securityIntent.resolveActivity(context.packageManager) != null) {
            securityIntent
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
    }
}
