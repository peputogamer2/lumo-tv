package com.lumotv.iptv.data.model

/** Mantiene separadas las plazas de TV en vivo y los episodios reanudables. */
internal object WatchHistory {
    private fun sameSeries(a: Channel, b: Channel): Boolean =
        a.kind == MediaKind.EPISODE && b.kind == MediaKind.EPISODE &&
            a.sourceId == b.sourceId && a.seriesId.isNotBlank() && a.seriesId == b.seriesId

    fun remember(current: List<Channel>, channel: Channel, capacity: Int): List<Channel> {
        val next = ArrayList<Channel>(current.size + 1)
        next.add(channel)
        var episodes = if (channel.kind == MediaKind.EPISODE) 1 else 0
        var other = 1 - episodes
        for (old in current) {
            if (old.id == channel.id || sameSeries(old, channel)) continue
            if (old.kind == MediaKind.EPISODE) {
                if (episodes >= capacity) continue
                episodes++
            } else {
                if (other >= capacity) continue
                other++
            }
            next.add(old)
        }
        return next
    }

    fun resume(
        recents: List<Channel>,
        progress: Map<String, PlaybackProgress>
    ): List<Pair<Channel, PlaybackProgress>> = recents.mapNotNull { ch ->
        if (ch.kind != MediaKind.EPISODE && ch.kind != MediaKind.MOVIE) return@mapNotNull null
        val p = progress[ch.id]?.takeIf { it.canResume } ?: return@mapNotNull null
        ch to p
    }.sortedByDescending { it.second.updatedAt }

    fun latestEpisode(episodes: List<Channel>, progress: Map<String, PlaybackProgress>): Channel? =
        episodes.asSequence().filter { it.kind == MediaKind.EPISODE && progress[it.id]?.canResume == true }
            .maxByOrNull { progress.getValue(it.id).updatedAt }
}
