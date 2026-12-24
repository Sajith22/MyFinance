package com.sajith.myfinance.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sajith.myfinance.MyFinanceApp
import com.sajith.myfinance.R
import com.sajith.myfinance.data.GitHubReleases
import com.sajith.myfinance.models.Transaction
import com.sajith.myfinance.ui.UiMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Shows short messages at the bottom. Shared by all screens, so a message outlives the screen that sent it. */
class Messages(
    private val context: Context,
    val host: SnackbarHostState,
    private val scope: CoroutineScope
) {

    fun show(message: UiMessage) = show(context.getString(message.text, *message.args.toTypedArray()))

    /** A new message replaces the one on screen. [onAction] runs if the user taps [action]. */
    fun show(text: String, action: String? = null, onAction: suspend () -> Unit = {}) {
        host.currentSnackbarData?.dismiss()
        scope.launch {
            val duration = if (action == null) SnackbarDuration.Short else SnackbarDuration.Long
            if (host.showSnackbar(text, action, duration = duration) == SnackbarResult.ActionPerformed) onAction()
        }
    }

    /** Call after deleting [transaction]: offers to put it back. */
    fun showDeleted(transaction: Transaction) {
        val repository = (context.applicationContext as MyFinanceApp).transactionRepository
        show(context.getString(R.string.transaction_deleted), context.getString(R.string.undo)) {
            repository.restore(transaction)
        }
    }
}

/** Opens the page of the newest release, where the user can download it. */
fun openDownloadPage(context: Context, messages: Messages) = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GitHubReleases.LATEST_URL)))
} catch (e: ActivityNotFoundException) {
    messages.show(UiMessage(R.string.no_browser))
}

val LocalMessages = staticCompositionLocalOf<Messages> { error("No Messages provided") }

/** Handles each event from [flow] while the screen is visible. */
@Composable
fun <T> OnEvent(flow: Flow<T>, action: (T) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentAction by rememberUpdatedState(action)
    LaunchedEffect(flow, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            flow.collect { currentAction(it) }
        }
    }
}

@Composable
fun ShowMessages(flow: Flow<UiMessage>) {
    val messages = LocalMessages.current
    OnEvent(flow) { messages.show(it) }
}
