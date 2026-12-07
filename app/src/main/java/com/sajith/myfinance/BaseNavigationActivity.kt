// BaseNavigationActivity.kt - Update this file first
package com.example.myfinance

import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView

abstract class BaseNavigationActivity : AppCompatActivity() {

    // Make this nullable instead of using lateinit
    protected var bottomNavigationView: BottomNavigationView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Add back button handling for Android 13+ compatibility
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (this@BaseNavigationActivity !is MainActivity) {
                    // If not in MainActivity, navigate to MainActivity
                    val intent = Intent(this@BaseNavigationActivity, MainActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
                    startActivity(intent)
                    finish()
                } else {
                    // If in MainActivity, exit the app
                    finishAffinity()
                }
            }
        })
    }

    protected fun setupBottomNavigation(navigationViewId: Int, selectedItemId: Int) {
        bottomNavigationView = findViewById(navigationViewId)

        // Set selected item synchronously
        bottomNavigationView?.selectedItemId = selectedItemId

        bottomNavigationView?.setOnItemSelectedListener { item ->
            if (item.itemId == selectedItemId) {
                // Already on this screen, do nothing
                return@setOnItemSelectedListener true
            }

            // Navigate to the appropriate activity based on the selected item
            val intent = when (item.itemId) {
                R.id.navigation_home -> Intent(this, MainActivity::class.java)
                R.id.navigation_analysis -> Intent(this, CategoryAnalysisActivity::class.java)
                R.id.navigation_budget -> Intent(this, BudgetSetupActivity::class.java)
                R.id.navigation_settings -> Intent(this, SettingsActivity::class.java)
                else -> null
            }

            intent?.let {
                // Use NO_ANIMATION flag to prevent flickering
                it.flags = Intent.FLAG_ACTIVITY_NO_ANIMATION
                startActivity(it)
                overridePendingTransition(0, 0)

                // Only finish current activity if it's not MainActivity
                if (this !is MainActivity) {
                    finish()
                }
                return@setOnItemSelectedListener true
            }

            false
        }
    }

    // Legacy support for older Android versions
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        onBackPressedDispatcher.onBackPressed()
    }
}