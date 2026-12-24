package com.sajith.myfinance.data

import android.content.Context
import com.sajith.myfinance.domain.AppVersion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.io.IOException

/** What the app knows about newer versions of itself. */
data class UpdateInfo(
    /** The newest version GitHub had at the last check. */
    val latestVersion: String? = null,
    /** When GitHub last answered, or 0. */
    val checkedAt: Long = 0,
    /** The user chose "Not now" for this version. */
    val dismissedVersion: String? = null
)

/** Keeps [UpdateInfo] while the app is closed. */
interface UpdateStore {
    fun load(): UpdateInfo
    fun save(info: UpdateInfo)
}

/** Finds out whether there's a newer version of the app than the one that's running. */
class UpdateRepository(
    private val store: UpdateStore,
    val currentVersion: String,
    /** Throws an [IOException] if it can't find out. */
    private val fetchLatestVersion: suspend () -> String,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val info = MutableStateFlow(store.load())

    /** A version newer than this one, or null. */
    val available: Flow<String?> = info.map { newerVersion(it) }

    /** Like [available], but null once the user has chosen "Not now" for that version. */
    val toAnnounce: Flow<String?> =
        info.map { current -> newerVersion(current)?.takeIf { it != current.dismissedVersion } }

    /** Checks if the last answer is more than a day old. Being offline is fine: it tries again next time. */
    suspend fun checkIfDue() {
        // A clock that was set back would otherwise stop the checks
        if (now() - info.value.checkedAt !in 0 until CHECK_INTERVAL_MS) check()
    }

    /** Asks GitHub now. False if it can't be reached. */
    suspend fun check(): Boolean {
        val latest = try {
            fetchLatestVersion()
        } catch (e: IOException) {
            return false
        }
        change { it.copy(latestVersion = latest, checkedAt = now()) }
        return true
    }

    fun isUpdateAvailable(): Boolean = newerVersion(info.value) != null

    /** Stops announcing the version that's available now. The next one is announced again. */
    fun dismiss() = change { it.copy(dismissedVersion = newerVersion(it)) }

    // Compared every time, as the app itself may have been updated since the last check
    private fun newerVersion(info: UpdateInfo) =
        info.latestVersion?.takeIf { AppVersion.isNewer(it, than = currentVersion) }

    private fun change(edit: (UpdateInfo) -> UpdateInfo) {
        info.update(edit)
        store.save(info.value)
    }

    private companion object {
        const val CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L
    }
}

class SharedPrefsUpdateStore(context: Context) : UpdateStore {

    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    override fun load() = UpdateInfo(
        latestVersion = prefs.getString(KEY_LATEST, null),
        checkedAt = prefs.getLong(KEY_CHECKED_AT, 0),
        dismissedVersion = prefs.getString(KEY_DISMISSED, null)
    )

    override fun save(info: UpdateInfo) = prefs.edit()
        .putString(KEY_LATEST, info.latestVersion)
        .putLong(KEY_CHECKED_AT, info.checkedAt)
        .putString(KEY_DISMISSED, info.dismissedVersion)
        .apply()

    private companion object {
        const val KEY_LATEST = "latest_version"
        const val KEY_CHECKED_AT = "checked_at"
        const val KEY_DISMISSED = "dismissed_version"
    }
}
