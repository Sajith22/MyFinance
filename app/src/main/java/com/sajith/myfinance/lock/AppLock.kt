package com.sajith.myfinance.lock

import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.sajith.myfinance.R
import com.sajith.myfinance.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether the app is waiting for the user to unlock it. Uses the phone's own fingerprint, face,
 * PIN or pattern, so the app never stores a password.
 */
class AppLock(
    private val settings: SettingsRepository,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() }
) {

    private val _isLocked = MutableStateFlow(settings.settings.value.appLock)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var closedAt: Long? = null

    fun onAppClosed() {
        closedAt = clock()
    }

    fun onAppOpened() {
        val closed = closedAt ?: return
        // Leaving for a moment, e.g. to choose a backup file, doesn't lock it
        if (settings.settings.value.appLock && clock() - closed > GRACE_MS) _isLocked.value = true
    }

    fun unlock() {
        _isLocked.value = false
    }

    companion object {
        const val GRACE_MS = 30_000L
        private const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

        /** False if the phone has no fingerprint, PIN, pattern or password set up. */
        fun isAvailable(activity: FragmentActivity): Boolean =
            BiometricManager.from(activity).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

        /** Asks the user to prove it's them, then calls [onSuccess]. */
        fun authenticate(activity: FragmentActivity, onSuccess: () -> Unit) {
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            }
            BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(activity.getString(R.string.unlock_title))
                    .setAllowedAuthenticators(AUTHENTICATORS)
                    .build()
            )
        }
    }
}
