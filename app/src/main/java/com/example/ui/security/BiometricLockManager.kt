package com.example.ui.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Manages optional per-user Fingerprint / Biometric App Lock using AndroidX BiometricPrompt
 * and Encrypted/Private SharedPreferences. Supports Fingerprint, Face, or Device PIN fallback.
 */
object BiometricLockManager {
    private const val PREFS_NAME = "sentinel_biometric_lock_prefs"
    private const val KEY_ENABLED_PREFIX = "biometric_enabled_"
    private const val KEY_PROMPTED_PREFIX = "biometric_prompted_"

    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun canUseBiometrics(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun biometricStatusSummary(context: Context): String {
        val manager = BiometricManager.from(context)
        return when (manager.canAuthenticate(ALLOWED_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS ->
                "Fingerprint, Face, or Device PIN ready on this device."
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                "No fingerprint or screen lock enrolled in Android Settings yet."
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                "Biometric sensor not detected on this device."
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                "Biometric hardware temporarily unavailable."
            else ->
                "Biometric lock unavailable on this device."
        }
    }

    fun isLockEnabled(context: Context, uid: String): Boolean {
        if (uid.isBlank()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ENABLED_PREFIX + uid, false)
    }

    fun setLockEnabled(context: Context, uid: String, enabled: Boolean) {
        if (uid.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_ENABLED_PREFIX + uid, enabled).apply()
    }

    fun hasShownSetupPrompt(context: Context, uid: String): Boolean {
        if (uid.isBlank()) return true
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PROMPTED_PREFIX + uid, false)
    }

    fun markSetupPromptShown(context: Context, uid: String) {
        if (uid.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PROMPTED_PREFIX + uid, true).apply()
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Unlock SENTRIX",
        subtitle: String = "Verify with fingerprint or device screen lock to access your site EHS records",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_CANCELED
                ) {
                    onError(errString.toString())
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError("Fingerprint not recognized. Please try again.")
            }
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()

        runCatching {
            BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
        }.onFailure { err ->
            onError(err.message ?: "Unable to open biometric prompt.")
        }
    }
}
