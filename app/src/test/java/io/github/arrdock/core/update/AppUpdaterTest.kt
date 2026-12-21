package io.github.arrdock.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun handlesPreReleaseVersionsProperly() {
        assertTrue(updater.isVersionNewer("1.8.0", "1.8.0-beta.1"))
        assertFalse(updater.isVersionNewer("1.8.0-beta.1", "1.8.0"))
        assertTrue(updater.isVersionNewer("1.8.0-rc.1", "1.8.0-beta.2"))
        assertTrue(updater.isVersionNewer("1.8.0-beta.2", "1.8.0-beta.1"))
    }

    @Test
    fun matchesExactFilenameInChecksums() {
        val hashA = "a".repeat(64)
        val hashB = "b".repeat(64)
        val body = """
            $hashA  evil-arrdock-github-v1.7.1.apk
            $hashB *arrdock-github-v1.7.1.apk
        """.trimIndent()
        assertEquals(hashB, updater.parseSha256Line(body, "arrdock-github-v1.7.1.apk"))
        assertNull(updater.parseSha256Line(body, "missing.apk"))
    }
}
