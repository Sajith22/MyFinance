package com.sajith.myfinance

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.sajith.myfinance.data.change
import com.sajith.myfinance.ui.MyFinanceNavigation
import com.sajith.myfinance.ui.MyFinanceTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** What the app was asked to do when it was opened from outside. */
sealed interface LaunchRequest {
    data object QuickAdd : LaunchRequest
    /** Text shared from another app, such as a bank's SMS. */
    data class SharedText(val text: String) : LaunchRequest
}

/** The app's only activity. Every screen is a Compose screen inside it. */
class MainActivity : AppCompatActivity() {

    /** Waits here until the user has unlocked the app and the screens are ready for it. */
    private val launchRequest = MutableStateFlow<LaunchRequest?>(null)

    // Android 13+ needs the user's permission before the app can show budget alerts and reminders
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // After a rotation the request has already been dealt with
        if (savedInstanceState == null) launchRequest.value = requestIn(intent)

        hideFromRecentAppsWhenLocked()
        val settingsRepository = (application as MyFinanceApp).settingsRepository
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle()
            MyFinanceTheme {
                MyFinanceNavigation(
                    launchRequest,
                    onLaunchRequestHandled = { launchRequest.value = null },
                    welcomeSeen = settings.welcomeSeen,
                    onWelcomeDone = {
                        settingsRepository.change { it.copy(welcomeSeen = true) }
                        requestNotificationPermission()
                    }
                )
            }
        }
        // On the first start, the welcome page comes before the question
        if (savedInstanceState == null && settingsRepository.settings.value.welcomeSeen) {
            requestNotificationPermission()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requestIn(intent)?.let { launchRequest.value = it }
    }

    private fun requestIn(intent: Intent): LaunchRequest? {
        val text = when (intent.action) {
            ACTION_QUICK_ADD -> return LaunchRequest.QuickAdd
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            // This action only exists from Android 6
            "android.intent.action.PROCESS_TEXT" ->
                intent.getCharSequenceExtra("android.intent.extra.PROCESS_TEXT")
            else -> null
        }
        return text?.let { LaunchRequest.SharedText(it.toString()) }
    }

    /** With the app lock on, the recent apps list and screenshots mustn't show the user's data. */
    private fun hideFromRecentAppsWhenLocked() {
        val settings = (application as MyFinanceApp).settingsRepository.settings
        lifecycleScope.launch {
            settings.map { it.appLock }.distinctUntilChanged().collect { isOn ->
                if (isOn) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        /** Opens the quick-add sheet. Used by the widget. */
        const val ACTION_QUICK_ADD = "com.sajith.myfinance.QUICK_ADD"
    }
}
