package io.github.arrdock.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class CockpitQueuePriorityTest {

    private fun torrent(
        hash: String,
        state: String,
        dlSpeed: Long = 0L,
        ulSpeed: Long = 0L,
        progress: Float = 0.1f
    ) = TorrentItem(
        hash = hash,
        name = hash,
        state = state,
        progress = progress,
        dlSpeed = dlSpeed,
        ulSpeed = ulSpeed,
        etaSeconds = 60L,
        sizeBytes = 1000L,
        ratio = 0.0,
        seeds = 1,
        leechers = 1
    )

    @Test
    fun activelyDownloadingItemsRankAboveQueuedWaiting() {
        val list = listOf(
            torrent("q1", "queuedDL"),
            torrent("q2", "queuedDL"),
            torrent("q3", "queuedDL"),
            torrent("dl1", "downloading", dlSpeed = 5_000_000L, progress = 0.3f),
            torrent("q4", "queuedDL"),
            torrent("dl2", "downloading", dlSpeed = 12_000_000L, progress = 0.6f),
            torrent("paused", "pausedDL")
        )
        val top = prioritizeCockpitQueue(list, limit = 4)
        assertEquals(listOf("dl2", "dl1", "q1", "q2"), top.map { it.hash })
    }
}
