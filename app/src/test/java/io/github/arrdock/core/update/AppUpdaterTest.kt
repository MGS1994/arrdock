package io.github.arrdock.core.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    private val updater = AppUpdater()

    @Test
    fun detectsNewerPatchMinorAndMajorVersions() {
        assertTrue(updater.isVersionNewer("1.0.1", "1.0.0"))
        assertTrue(updater.isVersionNewer("1.1.0", "1.0.9"))
        assertTrue(updater.isVersionNewer("2.0.0", "1.9.9"))
    }

    @Test
    fun ignoresSameOrOlderVersions() {
        assertFalse(updater.isVersionNewer("1.0.0", "1.0.0"))
        assertFalse(updater.isVersionNewer("0.9.9", "1.0.0"))
        assertFalse(updater.isVersionNewer("1.0.0", "1.0.1"))
    }
}
