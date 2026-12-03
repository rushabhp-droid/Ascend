package com.ascend.workout.data.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import com.ascend.workout.data.preferences.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BiometricCapability {
    AVAILABLE,
    NONE_ENROLLED,
    UNAVAILABLE
}

class AppLockManager(
    private val preferences: UserPreferences
) {
    private val _isLocked = MutableStateFlow(shouldRequireLock())
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private fun shouldRequireLock(): Boolean {
        val settings = preferences.settings.value
        return settings.appLockEnabled
    }

    fun unlock() {
        preferences.resetPinAttempts()
        _isLocked.value = false
    }

    fun onAppBackgrounded() {
        if (shouldRequireLock()) {
            _isLocked.value = true
        }
    }

    fun getBiometricCapability(context: Context): BiometricCapability {
        val manager = BiometricManager.from(context)
        return when (manager.canAuthenticate(ALLOWED_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapability.NONE_ENROLLED
            else -> BiometricCapability.UNAVAILABLE
        }
    }

    fun launchBiometricPrompt(
        activity: FragmentActivity,
        title: String = "Unlock Ascend",
        subtitle: String = "Verify your fingerprint or enter your backup PIN",
        onAuthenticated: () -> Unit,
        onFallbackToPin: () -> Unit,
        onErrorMessage: (String) -> Unit
    ) {
        if (getBiometricCapability(activity) != BiometricCapability.AVAILABLE) {
            onFallbackToPin()
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        onAuthenticated()
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    when (errorCode) {
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED -> onFallbackToPin()
                        else -> onErrorMessage(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    onErrorMessage("Fingerprint not recognized. Try again or use PIN.")
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .setNegativeButtonText("Use PIN")
            .build()

        prompt.authenticate(promptInfo)
    }

    companion object {
        private const val ALLOWED_AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
    }
}
