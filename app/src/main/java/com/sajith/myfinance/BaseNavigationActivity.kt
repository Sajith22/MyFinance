package com.sajith.myfinance

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.sajith.myfinance.ui.fitSystemBars

/**
 * Base class for the Analysis, Budget and Settings screens.
 * These screens are always opened from MainActivity, which stays underneath them,
 * so the default Back behaviour (finish this screen) returns to Home.
 */
abstract class BaseNavigationActivity : AppCompatActivity() {

    protected var bottomNavigationView: BottomNavigationView? = null

    // overridePendingTransition is deprecated on Android 14+, but its replacement
    // doesn't exist on older versions; it still works everywhere.
    @Suppress("DEPRECATION")
    protected fun setupBottomNavigation(navigationViewId: Int, selectedItemId: Int) {
        fitSystemBars(hasBottomMenu = true)
        bottomNavigationView = findViewById(navigationViewId)
        bottomNavigationView?.selectedItemId = selectedItemId

        bottomNavigationView?.setOnItemSelectedListener { item ->
            if (item.itemId == selectedItemId) {
                return@setOnItemSelectedListener true
            }

            if (item.itemId == R.id.navigation_home) {
                // Home is already underneath this screen: just close this one
                finish()
                overridePendingTransition(0, 0)
                return@setOnItemSelectedListener true
            }

            val target = when (item.itemId) {
                R.id.navigation_analysis -> CategoryAnalysisActivity::class.java
                R.id.navigation_budget -> BudgetSetupActivity::class.java
                R.id.navigation_settings -> SettingsActivity::class.java
                else -> return@setOnItemSelectedListener false
            }

            // Replace this screen with the selected one, keeping Home underneath
            startActivity(Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))
            finish()
            overridePendingTransition(0, 0)
            true
        }
    }
}
