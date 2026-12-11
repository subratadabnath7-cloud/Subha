package com.example.security

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R

enum class BiometricCapabilityStatus(val label: String) {
    AVAILABLE("Biometric / Device Credential Ready"),
    NONE_ENROLLED("No Biometrics Enrolled"),
    NO_HARDWARE("No Biometric Hardware"),
    UNAVAILABLE("Biometric Sensor Busy/Unavailable"),
    UNKNOWN("Security Status Unknown")
}

enum class BiometricAuthenticationMethod(val displayLabel: String) {
    BIOMETRIC("Fingerprint / Face Unlock"),
    DEVICE_CREDENTIAL("Device PIN / Pattern"),
    UNKNOWN("Verified")
}

enum class BiometricAuthPurpose {
    HUD_ACCESS,
    SENSITIVE_DATA,
    SECURITY_SETTINGS
}

/**
 * Coordinates AndroidX BiometricManager capability checks and BiometricPrompt
 * authentication dialogs (fingerprint, face unlock, and API 30+ device credential fallback)
 * to protect the JARVIS HUD and sensitive data vaults.
 */
class BiometricAuthManager(
    private val context: Context
) {
    private val appContext = context.applicationContext

    fun allowedAuthenticatorsForSdk(sdkInt: Int = Build.VERSION.SDK_INT): Int {
        return if (sdkInt >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
    }

    fun checkCapability(): BiometricCapabilityStatus {
        val biometricManager = BiometricManager.from(appContext)
        val result = try {
            biometricManager.canAuthenticate(allowedAuthenticatorsForSdk())
        } catch (_: Exception) {
            return BiometricCapabilityStatus.UNKNOWN
        }
        return mapCanAuthenticateResult(result)
    }

    fun buildPromptInfo(purpose: BiometricAuthPurpose): BiometricPrompt.PromptInfo {
        val (titleRes, subtitleRes) = when (purpose) {
            BiometricAuthPurpose.HUD_ACCESS ->
                R.string.biometric_hud_title to R.string.biometric_hud_subtitle
            BiometricAuthPurpose.SENSITIVE_DATA ->
                R.string.biometric_vault_title to R.string.biometric_vault_subtitle
            BiometricAuthPurpose.SECURITY_SETTINGS ->
                R.string.biometric_settings_title to R.string.biometric_settings_subtitle
        }

        val authenticators = allowedAuthenticatorsForSdk()
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(appContext.getString(titleRes))
            .setSubtitle(appContext.getString(subtitleRes))
            .setAllowedAuthenticators(authenticators)
            .setConfirmationRequired(purpose != BiometricAuthPurpose.HUD_ACCESS)

        // DEVICE_CREDENTIAL cannot be combined with setNegativeButtonText on Android
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            builder.setNegativeButtonText("Cancel")
        }

        return builder.build()
    }

    fun buildBiometricEnrollIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    allowedAuthenticatorsForSdk()
                )
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        purpose: BiometricAuthPurpose,
        onSuccess: (BiometricAuthenticationMethod) -> Unit,
        onError: (message: String, isCancellation: Boolean) -> Unit,
        onFailedAttempt: () -> Unit = {}
    ) {
        val capability = checkCapability()
        if (capability != BiometricCapabilityStatus.AVAILABLE) {
            onError(
                when (capability) {
                    BiometricCapabilityStatus.NONE_ENROLLED ->
                        "No fingerprint, face, or screen lock enrolled. Tap Enroll Biometrics to configure."
                    BiometricCapabilityStatus.NO_HARDWARE ->
                        "No biometric hardware detected on this device."
                    BiometricCapabilityStatus.UNAVAILABLE ->
                        "Biometric hardware is currently unavailable. Try again shortly."
                    else -> "Unable to verify biometric capability."
                },
                false
            )
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                val method = when (result.authenticationType) {
                    BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC ->
                        BiometricAuthenticationMethod.BIOMETRIC
                    BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL ->
                        BiometricAuthenticationMethod.DEVICE_CREDENTIAL
                    else -> BiometricAuthenticationMethod.UNKNOWN
                }
                onSuccess(method)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                val isCancel = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                onError(errString.toString().ifBlank { "Biometric authentication canceled" }, isCancel)
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onFailedAttempt()
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        prompt.authenticate(buildPromptInfo(purpose))
    }

    companion object {
        fun mapCanAuthenticateResult(code: Int): BiometricCapabilityStatus {
            return when (code) {
                BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapabilityStatus.AVAILABLE
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapabilityStatus.NONE_ENROLLED
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
                BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED,
                BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> BiometricCapabilityStatus.NO_HARDWARE
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricCapabilityStatus.UNAVAILABLE
                else -> BiometricCapabilityStatus.UNKNOWN
            }
        }

        tailrec fun findFragmentActivity(context: Context): FragmentActivity? {
            return when (context) {
                is FragmentActivity -> context
                is ContextWrapper -> findFragmentActivity(context.baseContext)
                else -> null
            }
        }
    }
}
