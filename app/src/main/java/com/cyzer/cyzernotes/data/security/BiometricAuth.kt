package com.cyzer.cyzernotes.data.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Fingerprint unlock helper built on [BiometricPrompt].
 *
 * SECURITY: biometric authentication is an access gate over the UI only. It never
 * derives or unwraps the database key and does not replace the PIN verifier. The
 * PIN remains the security root and is always available as a fallback.
 */
object BiometricAuth {
    /**
     * Strong biometrics only, so this maps to fingerprint (or an equally strong
     * sensor) and cannot silently fall back to weak face/iris recognition.
     */
    private const val AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG

    fun canAuthenticate(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) ==
            BiometricManager.BIOMETRIC_SUCCESS

    /**
     * Shows the system biometric prompt.
     *
     * @param onError receives the [BiometricPrompt] error code and message for
     *   terminal errors. Non-terminal "finger not recognised" events are left to
     *   the system prompt, which keeps listening.
     */
    fun prompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeLabel: String,
        onSuccess: () -> Unit,
        onError: (errorCode: Int, message: String) -> Unit
    ) {
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errorCode, errString.toString())
                }
            }
        )

        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(negativeLabel)
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build()
        )
    }
}
