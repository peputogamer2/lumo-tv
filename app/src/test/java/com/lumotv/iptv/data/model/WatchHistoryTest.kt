package com.lumotv.iptv.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchHistoryTest {
    private val first = Channel(
        id = "a:episode:1", sourceId = "a", name = "T1 E1", url = "",
        kind = MediaKind.EPISODE, seriesId = "42", season = 1, episode = 1
    )
    private val next = first.copy(id = "a:episode:2", episode = 2)
    private val other = first.copy(id = "b:episode:1", sourceId = "b")
    private val live = first.copy(id = "a:live:1", kind = MediaKind.LIVE)

    @Test fun backgroundIdsRoundTrip() {
        assertEquals(12, BackgroundStyle.entries.map { it.id }.distinct().size)
        for (style in BackgroundStyle.entries) {
            assertEquals(style, BackgroundStyle.resolve(style.id, true))
        }
        assertEquals(BackgroundStyle.PLANO, BackgroundStyle.resolve("imagen", false))
        assertEquals(BackgroundStyle.PLANO, BackgroundStyle.resolve("desconocido", true))
    }

    @Test fun zappingDoesNotEvictEpisodesOrMixSources() {
        var history = WatchHistory.remember(listOf(first, other), next, 2)
        repeat(30) { history = WatchHistory.remember(history, live.copy(id = "live$it"), 2) }
        assertEquals(listOf("live29", "live28", next.id, other.id), history.map { it.id })
    }

    @Test fun resumeOnlyPlayableProgressAndRecoverOldEpisode() {
        val movie = first.copy(id = "movie", kind = MediaKind.MOVIE)
        val progress = mapOf(
            first.id to PlaybackProgress(25_000, 90_000, 1),
            next.id to PlaybackProgress(30_000, 90_000, 3),
            movie.id to PlaybackProgress(22_000, 90_000, 2)
        )
        assertEquals(next, WatchHistory.latestEpisode(listOf(next, first), progress))
        assertEquals(listOf(next, movie), WatchHistory.resume(listOf(live, movie, next), progress).map { it.first })
        for (position in listOf(5_000L, 80_000L)) {
            val edge = mapOf(first.id to PlaybackProgress(position, 90_000))
            assertTrue(WatchHistory.resume(listOf(first), edge).isEmpty())
        }
    }
}
