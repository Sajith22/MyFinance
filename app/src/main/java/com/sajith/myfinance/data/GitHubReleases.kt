package com.sajith.myfinance.data

import com.sajith.myfinance.domain.AppVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The app's releases on GitHub, which is where people download it. */
object GitHubReleases {

    /** Always opens the newest release. */
    const val LATEST_URL = "https://github.com/Sajith22/MyFinance/releases/latest"

    private const val TIMEOUT_MS = 10_000

    /**
     * The newest released version. GitHub sends [LATEST_URL] on to an address that ends with the
     * release's tag, so that address is all that's needed and the page itself isn't downloaded.
     */
    suspend fun latestVersion(): String = withContext(Dispatchers.IO) {
        val connection = URL(LATEST_URL).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "HEAD"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            // Otherwise Android sends the phone's model and Android version
            connection.setRequestProperty("User-Agent", "MyFinance")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("GitHub answered ${connection.responseCode}")
            }
            versionIn(connection.url.path) ?: throw IOException("No version in ${connection.url}")
        } finally {
            connection.disconnect()
        }
    }

    /** The version in the address of a release's page, or null if it's some other page. */
    fun versionIn(path: String): String? =
        path.substringAfter("/releases/tag/", "").let(AppVersion::fromTag)
}
