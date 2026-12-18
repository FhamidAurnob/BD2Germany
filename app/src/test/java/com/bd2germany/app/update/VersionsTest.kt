package com.bd2germany.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionsTest {
    @Test fun newer() {
        assertTrue(Versions.isNewer("v0.5.0", "0.4.0"))
        assertTrue(Versions.isNewer("0.5.1", "0.5.0"))
        assertFalse(Versions.isNewer("v0.5.0", "0.5.0"))
        assertFalse(Versions.isNewer("0.4.9", "0.5.0"))
    }

    @Test fun releaseUrl() {
        assertEquals("0.5.0", Versions.fromReleaseUrl("https://github.com/FhamidAurnob/BD2Germany/releases/tag/v0.5.0"))
        assertEquals("1.2.3", Versions.fromReleaseUrl("https://github.com/o/r/releases/tag/V1.2.3/?x=1"))
        assertNull(Versions.fromReleaseUrl("https://github.com/FhamidAurnob/BD2Germany/releases"))
    }
}
