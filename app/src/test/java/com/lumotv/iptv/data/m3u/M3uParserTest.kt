package com.lumotv.iptv.data.m3u

import com.lumotv.iptv.data.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Test

class M3uParserTest {

    @Test
    fun parsesAttributesHeadersAndKinds() {
        val m3u = listOf(
            "#EXTM3U",
            "#EXTINF:-1 tvg-id=\"canal1\" tvg-name=\"Canal Uno\" tvg-logo=\"http://logo/1.png\" group-title=\"Deportes\",Canal Uno HD",
            "#EXTVLCOPT:http-user-agent=Mozilla/5.0 Test",
            "#EXTVLCOPT:http-referrer=http://ref.example/",
            "http://stream.example/live/user/pass/1.ts",
            "#EXTINF:-1 group-title='Películas',Matrix (1999)",
            "http://stream.example/movie/user/pass/55.mkv",
            "#EXTINF:-1 group-title=Series, Breaking Bad",
            "http://stream.example/series/user/pass/77.mp4",
            "#EXTINF:-1 tvg-logo=\"http://logo/3.png\",Canal con pipe",
            "#EXTGRP:Peliculas",
            "http://stream.example/stream/3|User-Agent=PipeAgent&Referer=http://pipe.ref"
        ).joinToString("\n")

        val list = M3uParser.parse(m3u, "src1")
        assertEquals(4, list.size)

        val c1 = list[0]
        assertEquals("Canal Uno HD", c1.name)
        assertEquals("http://logo/1.png", c1.logo)
        assertEquals("Deportes", c1.group)
        assertEquals("canal1", c1.tvgId)
        assertEquals(MediaKind.LIVE, c1.kind)
        assertEquals("Mozilla/5.0 Test", c1.headers["User-Agent"])
        assertEquals("http://ref.example/", c1.headers["Referer"])

        assertEquals(MediaKind.MOVIE, list[1].kind)
        assertEquals("Películas", list[1].group)

        assertEquals(MediaKind.SERIES, list[2].kind)

        val c4 = list[3]
        assertEquals("http://stream.example/stream/3", c4.url)
        assertEquals("PipeAgent", c4.headers["User-Agent"])
        assertEquals("http://pipe.ref", c4.headers["Referer"])
        assertEquals(4, list.map { it.id }.distinct().size)
    }

    @Test
    fun handlesCommasInNamesAndFallsBackToUrl() {
        val m3u = "#EXTM3U\n#EXTINF:-1, Noticiero: Edición Central, en vivo\nhttp://a/1\n#EXTINF:-1,\nhttp://a/2.ts\n"
        val list = M3uParser.parse(m3u, "s")
        assertEquals("Noticiero: Edición Central, en vivo", list[0].name)
        assertEquals("2.ts", list[1].name)
    }

    @Test
    fun duplicateEntriesGetUniqueIds() {
        val m3u = "#EXTM3U\n#EXTINF:-1,Duplicado\nhttp://a/same\n#EXTINF:-1,Duplicado\nhttp://a/same\n#EXTINF:-1,Duplicado\nhttp://a/same\n"
        val list = M3uParser.parse(m3u, "s")
        assertEquals(3, list.size)
        assertEquals(3, list.map { it.id }.distinct().size)
    }
    @Test
    fun detectsKindFromGroupWhenUrlIsGeneric() {
        assertEquals(MediaKind.MOVIE, M3uParser.detectKind("http://a/x", "PELICULAS | ACCION"))
        assertEquals(MediaKind.SERIES, M3uParser.detectKind("http://a/x", "Series VIP"))
        assertEquals(MediaKind.LIVE, M3uParser.detectKind("http://a/x", "Noticias 24/7"))
    }
}