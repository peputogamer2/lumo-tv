package com.lumotv.iptv.data.xtream

import com.lumotv.iptv.data.model.MediaKind
import com.lumotv.iptv.data.model.PlaylistSource
import com.lumotv.iptv.data.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XtreamApiTest {

    private val src = PlaylistSource(
        id = "s1",
        name = "demo",
        type = SourceType.XTREAM,
        url = "http://demo.example:8080/",
        username = "user",
        password = "p@ss word"
    )

    @Test
    fun normalizesServerAndBuildsUrls() {
        assertEquals("http://demo.example:8080", XtreamApi.normalizeServer("  demo.example:8080/ "))
        assertEquals("https://a.b", XtreamApi.normalizeServer("https://a.b/"))

        val api = XtreamApi.apiUrl(src.url, src.username, src.password, "get_live_streams")
        assertTrue(api.startsWith("http://demo.example:8080/player_api.php?username=user&password="))
        assertTrue(api.endsWith("&action=get_live_streams"))

        assertEquals("http://demo.example:8080/live/user/p%40ss+word/42.m3u8", XtreamApi.liveUrl(src.url, src.username, src.password, "42"))
        assertEquals("http://demo.example:8080/movie/user/p%40ss+word/7.mkv", XtreamApi.movieUrl(src.url, src.username, src.password, "7", "mkv"))
        assertEquals("http://demo.example:8080/series/user/p%40ss+word/99.mp4", XtreamApi.episodeUrl(src.url, src.username, src.password, "99", "mp4"))
        assertEquals("http://demo.example:8080/xmltv.php?username=user&password=p%40ss+word", XtreamApi.epgUrl(src.url, src.username, src.password))
    }

    @Test
    fun parsesLiveStreamsWithCategories() {
        val cats = XtreamApi.parseCategories("[{\"category_id\":\"1\",\"category_name\":\"Deportes\"}]")
        val live = XtreamApi.parseLiveStreams(
            "[{\"num\":1,\"name\":\"Canal 1\",\"stream_type\":\"live\",\"stream_id\":10,\"stream_icon\":\"http://i/1.png\",\"epg_channel_id\":\"c1\",\"category_id\":\"1\"}," +
                "{\"num\":2,\"name\":\"Canal 2\",\"stream_id\":\"11\",\"category_id\":\"9\"}]",
            src, cats
        )
        assertEquals(2, live.size)
        assertEquals("s1:live:10", live[0].id)
        assertEquals(MediaKind.LIVE, live[0].kind)
        assertEquals("Deportes", live[0].group)
        assertEquals("c1", live[0].tvgId)
        assertEquals("http://demo.example:8080/live/user/p%40ss+word/10.m3u8", live[0].url)
        assertEquals("Sin categoría", live[1].group)
    }

    @Test
    fun parsesVodSeriesAndEpisodes() {
        val cats = XtreamApi.parseCategories("[{\"category_id\":\"2\",\"category_name\":\"Acción\"}]")

        val vod = XtreamApi.parseVodStreams(
            "[{\"name\":\"Matrix\",\"stream_id\":5,\"stream_icon\":\"http://i/m.jpg\",\"rating\":\"8.7\",\"container_extension\":\"mkv\",\"category_id\":\"2\"}]",
            src, cats
        )
        assertEquals(1, vod.size)
        assertEquals(MediaKind.MOVIE, vod[0].kind)
        assertEquals("8.7", vod[0].rating)
        assertTrue(vod[0].url.endsWith("/movie/user/p%40ss+word/5.mkv"))

        val series = XtreamApi.parseSeries(
            "[{\"name\":\"Serie X\",\"series_id\":3,\"cover\":\"http://i/s.jpg\",\"plot\":\"Una trama\",\"releaseDate\":\"2021-05-01\",\"rating\":\"7.5\",\"category_id\":\"2\"}]",
            src, cats
        )
        assertEquals(1, series.size)
        assertEquals(MediaKind.SERIES, series[0].kind)
        assertEquals("2021", series[0].year)
        assertEquals("Acción", series[0].group)

        val info = "{\"seasons\":[{\"season_number\":1}],\"info\":{\"name\":\"Serie X\"},\"episodes\":{" +
            "\"2\":[{\"id\":\"21\",\"episode_num\":2,\"title\":\"Dos\",\"container_extension\":\"mp4\",\"season\":2,\"info\":{\"plot\":\"p2\",\"duration\":\"45 min\"}}]," +
            "\"1\":[{\"id\":\"11\",\"episode_num\":1,\"title\":\"Uno\",\"container_extension\":\"mkv\",\"season\":1,\"info\":{\"plot\":\"p1\",\"duration\":\"50 min\"}}]}}"
        val eps = XtreamApi.parseSeriesInfo(info, src, series[0])
        assertEquals(2, eps.size)
        assertEquals(1, eps[0].season)
        assertEquals("T1 E1 · Uno", eps[0].name)
        assertEquals(MediaKind.EPISODE, eps[0].kind)
        assertTrue(eps[0].url.endsWith("/series/user/p%40ss+word/11.mkv"))
        assertEquals("T2 E2 · Dos", eps[1].name)
        assertEquals("Serie X", eps[0].seriesName)
    }

    @Test
    fun deduplicaStreamIdsRepetidosConservandoElPrimero() {
        val live = XtreamApi.parseLiveStreams(
            "[{\"name\":\"Canal 1\",\"stream_id\":10},{\"name\":\"Duplicado\",\"stream_id\":\"10\"},{\"name\":\"Canal 2\",\"stream_id\":11}]",
            src, emptyMap()
        )
        assertEquals(listOf("s1:live:10", "s1:live:11"), live.map { it.id })
        assertEquals("Canal 1", live[0].name)

        val vod = XtreamApi.parseVodStreams(
            "[{\"name\":\"Matrix\",\"stream_id\":5},{\"name\":\"Repetida\",\"stream_id\":5},{\"name\":\"Otra\",\"stream_id\":6}]",
            src, emptyMap()
        )
        assertEquals(listOf("s1:movie:5", "s1:movie:6"), vod.map { it.id })
        assertEquals("Matrix", vod[0].name)

        val series = XtreamApi.parseSeries(
            "[{\"name\":\"Serie X\",\"series_id\":3},{\"name\":\"Repetida\",\"series_id\":3}]",
            src, emptyMap()
        )
        assertEquals(listOf("s1:series:3"), series.map { it.id })
    }

    @Test
    fun authCheck() {
        assertTrue(XtreamApi.isAuthOk("{\"user_info\":{\"username\":\"u\",\"auth\":1}}"))
        assertFalse(XtreamApi.isAuthOk("{\"user_info\":{\"auth\":0}}"))
        assertFalse(XtreamApi.isAuthOk("{\"user_info\":[]}"))
        assertFalse(XtreamApi.isAuthOk("[]"))
        assertFalse(XtreamApi.isAuthOk("no json"))
    }

    @Test
    fun parsesVodInfo() {
        val json = """{"info":{"plot":"Una historia.","genre":"Drama","director":null,"cast":"Ana, Luis",
            "duration":"01:52:10","duration_secs":6730,"rating":"7.5","releasedate":"2019-05-01",
            "backdrop_path":["http://img/b.jpg"]},"movie_data":{"stream_id":5}}"""
        val info = XtreamApi.parseVodInfo(json)!!
        org.junit.Assert.assertEquals("Una historia.", info.plot)
        org.junit.Assert.assertEquals("Drama", info.genre)
        org.junit.Assert.assertEquals("", info.director)
        org.junit.Assert.assertEquals("Ana, Luis", info.cast)
        org.junit.Assert.assertEquals("01:52:10", info.duration)
        org.junit.Assert.assertEquals("2019", info.year)
        org.junit.Assert.assertEquals("http://img/b.jpg", info.backdrop)
        org.junit.Assert.assertNull(XtreamApi.parseVodInfo("[]"))
    }
}
