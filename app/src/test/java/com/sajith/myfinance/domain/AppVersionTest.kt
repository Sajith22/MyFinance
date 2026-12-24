package com.sajith.myfinance.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {

    @Test
    fun fromTag_readsOnlyVersions() {
        assertEquals("2.1.0", AppVersion.fromTag("v2.1.0"))
        assertEquals("2.1", AppVersion.fromTag("2.1"))
        listOf("", "v", "latest", "v2.1.0-beta", "v2..1", "v99999999999").forEach {
            assertNull(it, AppVersion.fromTag(it))
        }
    }

    @Test
    fun isNewer_comparesNumberByNumber() {
        assertTrue(AppVersion.isNewer("2.1.0", than = "2.0.0"))
        assertTrue(AppVersion.isNewer("2.10.0", than = "2.9.9"))
        assertTrue(AppVersion.isNewer("3", than = "2.9.9"))
        assertTrue(AppVersion.isNewer("2.0.0.1", than = "2.0.0"))
    }

    @Test
    fun isNewer_isFalseForTheSameOrAnOlderVersion() {
        assertFalse(AppVersion.isNewer("2.0.0", than = "2.0.0"))
        assertFalse(AppVersion.isNewer("2.1", than = "2.1.0"))
        assertFalse(AppVersion.isNewer("1.9.9", than = "2.0.0"))
    }
}
