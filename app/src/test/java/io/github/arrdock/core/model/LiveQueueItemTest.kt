package io.github.arrdock.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveQueueItemTest {

    @Test
    fun downloadingShowsPercent() {
        val item = LiveQueueItem(
            id = 1,
            source = ServiceType.SONARR,
            episodeId = 42,
            status = "downloading",
            sizeBytes = 1000L,
            sizeLeftBytes = 350L
        )
        assertEquals(65, item.progressPercent)
        assertEquals("Downloading 65%", item.displayLabel)
    }

    @Test
    fun trackedStatesTakePrecedenceOverStatus() {
        val pending = LiveQueueItem(
            source = ServiceType.RADARR,
            movieId = 10,
            status = "completed",
            trackedState = "importPending"
        )
        assertEquals("Waiting to Import", pending.displayLabel)

        val importing = pending.copy(trackedState = "importing")
        assertEquals("Importing", importing.displayLabel)

        val blocked = pending.copy(trackedState = "importBlocked")
        assertEquals("Import Blocked", blocked.displayLabel)
    }

    @Test
    fun zeroSizeHasNullProgress() {
        val item = LiveQueueItem(
            source = ServiceType.SONARR,
            status = "downloading",
            sizeBytes = 0L,
            sizeLeftBytes = 0L
        )
        assertNull(item.progressPercent)
        assertEquals("Downloading", item.displayLabel)
    }
}
