package com.sajith.myfinance.lock

import com.sajith.myfinance.data.AppSettings
import com.sajith.myfinance.data.change
import com.sajith.myfinance.testutil.FakeSettingsRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {

    private var time = 0L
    private val settings = FakeSettingsRepository(AppSettings("LKR", 0.0, appLock = true))

    private fun AppLock.leaveFor(millis: Long) {
        onAppClosed()
        time += millis
        onAppOpened()
    }

    @Test
    fun startsLockedOnlyWhenTurnedOn() {
        assertTrue(AppLock(settings) { time }.isLocked.value)
        assertFalse(AppLock(FakeSettingsRepository()) { time }.isLocked.value)
    }

    @Test
    fun locksAgainAfterBeingAwayButNotForAMoment() {
        val lock = AppLock(settings) { time }
        lock.unlock()

        lock.leaveFor(AppLock.GRACE_MS)
        assertFalse(lock.isLocked.value)

        lock.leaveFor(AppLock.GRACE_MS + 1)
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun aShortVisitWhileLockedDoesNotUnlockIt() {
        val lock = AppLock(settings) { time }
        lock.leaveFor(1)
        assertTrue(lock.isLocked.value)
    }

    @Test
    fun neverLocksWhenTurnedOff() {
        val lock = AppLock(settings) { time }
        lock.unlock()
        settings.change { it.copy(appLock = false) }
        lock.leaveFor(AppLock.GRACE_MS * 100)
        assertFalse(lock.isLocked.value)
    }
}
