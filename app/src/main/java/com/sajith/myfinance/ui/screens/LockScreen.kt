package com.sajith.myfinance.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.sajith.myfinance.R
import com.sajith.myfinance.lock.AppLock

/** Covers the app until the user proves it's them. */
@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val activity = LocalContext.current as FragmentActivity
    fun ask() {
        // If the phone's screen lock was removed there's nothing to ask for. Removing it needed
        // the old PIN, so letting the user in is safe, and they'd be locked out for good otherwise.
        if (AppLock.isAvailable(activity)) AppLock.authenticate(activity, onUnlocked) else onUnlocked()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) { lifecycleOwner.withResumed { ask() } }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.padding(32.dp),
            Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            Alignment.CenterHorizontally
        ) {
            Icon(Icons.Filled.Lock, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.locked), style = MaterialTheme.typography.titleLarge)
            Button(onClick = ::ask) { Text(stringResource(R.string.unlock)) }
        }
    }
}
