package com.sajith.myfinance.ui

import com.sajith.myfinance.R
import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.data.UpdateRepository
import com.sajith.myfinance.data.change
import com.sajith.myfinance.testutil.FakeSettingsRepository
import com.sajith.myfinance.testutil.FakeUpdateStore
import com.sajith.myfinance.testutil.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val settings = FakeSettingsRepository(AppSettings("LKR", 0.0))

    private fun viewModel(fetch: suspend () -> String) =
        UpdateViewModel(UpdateRepository(FakeUpdateStore(), "2.0.0", fetch), settings)

    @Test
    fun check_saysWhenThereIsNothingNewer() = runTest {
        val viewModel = viewModel { "2.0.0" }
        viewModel.check()
        assertEquals(UiMessage(R.string.update_none), viewModel.messages.first())
    }

    @Test
    fun check_saysWhenItFailed() = runTest {
        val viewModel = viewModel { throw IOException("offline") }
        viewModel.check()
        assertEquals(UiMessage(R.string.update_check_failed), viewModel.messages.first())
        assertFalse(viewModel.isChecking.value)
    }

    @Test
    fun check_ignoresASecondTapWhileItIsRunning() = runTest {
        var requests = 0
        val answer = CompletableDeferred<String>()
        val viewModel = viewModel { requests++; answer.await() }

        viewModel.check()
        viewModel.check()
        assertTrue(viewModel.isChecking.value)
        answer.complete("2.1.0")

        assertEquals(1, requests)
        assertFalse(viewModel.isChecking.value)
    }

    @Test
    fun home_announcesANewVersionUnlessItIsTurnedOffOrDismissed() = runTest {
        val viewModel = viewModel { "2.1.0" }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.toAnnounce.collect {} }
        viewModel.check()
        assertEquals("2.1.0", viewModel.toAnnounce.value)

        settings.change { it.copy(checkForUpdates = false) }
        assertNull(viewModel.toAnnounce.value)

        settings.change { it.copy(checkForUpdates = true) }
        assertEquals("2.1.0", viewModel.toAnnounce.value)

        viewModel.dismiss()
        assertNull(viewModel.toAnnounce.value)
    }
}
