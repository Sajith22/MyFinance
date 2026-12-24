package com.sajith.myfinance.domain

/** Version numbers such as "2.1.0". */
object AppVersion {

    private val pattern = Regex("""v?(\d{1,6}(?:\.\d{1,6})*)""")

    /** The version in a release's tag, so "v2.1.0" gives "2.1.0". Null if the tag isn't a version. */
    fun fromTag(tag: String): String? = pattern.matchEntire(tag)?.groupValues?.get(1)

    /** Compares number by number, so 2.10 is newer than 2.9, and 2.1 is the same as 2.1.0. */
    fun isNewer(version: String, than: String): Boolean {
        val new = numbers(version)
        val old = numbers(than)
        for (i in 0 until maxOf(new.size, old.size)) {
            val difference = new.getOrElse(i) { 0 } - old.getOrElse(i) { 0 }
            if (difference != 0) return difference > 0
        }
        return false
    }

    private fun numbers(version: String) = version.split('.').map { it.toIntOrNull() ?: 0 }
}
