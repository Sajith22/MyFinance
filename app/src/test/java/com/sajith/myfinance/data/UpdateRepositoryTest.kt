package com.sajith.myfinance.data

import com.sajith.myfinance.testutil.FakeUpdateStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class UpdateRepositoryTest {

    private val day = 24 * 60 * 60 * 1000L
    private var time = 100 * day
    private var onGitHub: String? = "2.1.0" // null: offline
    private var requests = 0
    private val store = FakeUpdateStore()

    private fun repository(currentVersion: String = "2.0.0") = UpdateRepository(
        store,
        currentVersion,
        fetchLatestVersion = {
            requests++
            onGitHub ?: throw IOException("offline")
        },
        now = { time }
    )

    @Test
    fun check_findsANewerVersion() = runTest {
        val updates = repository()
        assertNull(updates.available.first())

        assertTrue(updates.check())

        assertEquals("2.1.0", updates.available.first())
        assertEquals("2.1.0", updates.toAnnounce.first())
        // Still known after the app is closed and opened again
        assertEquals("2.1.0", repository().available.first())
    }

    @Test
    fun check_findsNothingForTheNewestVersion() = runTest {
        val updates = repository(currentVersion = "2.1.0")

        assertTrue(updates.check())

        assertFalse(updates.isUpdateAvailable())
        assertNull(updates.toAnnounce.first())
    }

    @Test
    fun installingTheUpdate_endsTheAnnouncement() = runTest {
        repository().check()

        assertNull(repository(currentVersion = "2.1.0").toAnnounce.first())
    }

    @Test
    fun checkIfDue_asksOnceADay() = runTest {
        val updates = repository()
        updates.checkIfDue()
        time += day - 1
        updates.checkIfDue()
        assertEquals(1, requests)

        time += 1
        updates.checkIfDue()
        assertEquals(2, requests)

        time -= 30 * day // the phone's clock was wrong and is now right
        updates.checkIfDue()
        assertEquals(3, requests)
    }

    @Test
    fun offline_keepsWhatWasFoundAndTriesAgainNextTime() = runTest {
        val updates = repository()
        updates.check()
        time += day
        onGitHub = null

        assertFalse(updates.check())
        assertEquals("2.1.0", updates.available.first())

        onGitHub = "2.2.0"
        updates.checkIfDue()
        assertEquals("2.2.0", updates.available.first())
    }

    @Test
    fun dismiss_hidesOnlyThatVersion() = runTest {
        val updates = repository()
        updates.check()
        updates.dismiss()

        assertNull(updates.toAnnounce.first())
        assertNull(repository().toAnnounce.first())
        assertEquals("2.1.0", updates.available.first()) // More still offers it

        onGitHub = "2.2.0"
        updates.check()
        assertEquals("2.2.0", updates.toAnnounce.first())
    }

    @Test
    fun versionIn_readsTheAddressOfARelease() {
        assertEquals("2.0.0", GitHubReleases.versionIn("/Sajith22/MyFinance/releases/tag/v2.0.0"))
        assertNull(GitHubReleases.versionIn("/Sajith22/MyFinance/releases")) // no releases yet
        assertNull(GitHubReleases.versionIn("/login"))
    }
}
