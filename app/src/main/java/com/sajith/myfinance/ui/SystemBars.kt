package com.sajith.myfinance.ui

import android.app.Activity
import android.os.Build
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.color.MaterialColors
import com.sajith.myfinance.R

/**
 * Keeps the screen clear of the status bar, navigation bar and keyboard on Android 15+, where
 * apps are always drawn behind them. Older versions already do this. Call after setContentView.
 *
 * @param hasBottomMenu the bottom menu makes its own room for the navigation bar
 */
fun Activity.fitSystemBars(hasBottomMenu: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return

    val content = findViewById<ViewGroup>(android.R.id.content)
    val screen = content.getChildAt(0)
    val screenPaddingBottom = screen.paddingBottom
    // The strip behind the status bar gets the same colour as on older versions
    content.setBackgroundColor(ContextCompat.getColor(this, R.color.colorPrimaryDark))
    screen.setBackgroundColor(MaterialColors.getColor(screen, android.R.attr.colorBackground))

    ViewCompat.setOnApplyWindowInsetsListener(content) { view, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        val leaveBottomToMenu = hasBottomMenu && keyboard == 0
        view.setPadding(bars.left, bars.top, bars.right, 0)
        // Inside the screen, so the strip at the bottom keeps the screen's own colour
        screen.updatePadding(
            bottom = screenPaddingBottom + if (leaveBottomToMenu) 0 else maxOf(bars.bottom, keyboard)
        )
        if (leaveBottomToMenu) {
            WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, bars.bottom))
                .build()
        } else {
            WindowInsetsCompat.CONSUMED
        }
    }
}
