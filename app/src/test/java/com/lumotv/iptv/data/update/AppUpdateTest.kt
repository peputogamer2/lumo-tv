package com.lumotv.iptv.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {

    @Test
    fun comparaVersionesNumericas() {
        assertTrue(AppUpdate.isNewer("1.3.0", "1.2.1"))
        assertTrue(AppUpdate.isNewer("v1.3.0", "1.2.1"))
        assertTrue(AppUpdate.isNewer("1.10.0", "1.9.9"))
        assertTrue(AppUpdate.isNewer("2.0", "1.9.9"))
        assertTrue(AppUpdate.isNewer("1.2.1", "1.2"))
        assertFalse(AppUpdate.isNewer("1.2.1", "1.2.1"))
        assertFalse(AppUpdate.isNewer("1.2.0", "1.2.1"))
        assertFalse(AppUpdate.isNewer("v1.2.1", "1.3.0"))
        assertFalse(AppUpdate.isNewer("", "1.2.1"))
        assertFalse(AppUpdate.isNewer("raro", "1.2.1"))
    }

    @Test
    fun parseaVersionConSufijos() {
        assertEquals(listOf(1, 3, 0), AppUpdate.parseVersion("v1.3.0-beta.1"))
        assertEquals(listOf(1, 3, 0), AppUpdate.parseVersion("1.3.0-beta"))
        assertEquals(listOf(1, 3), AppUpdate.parseVersion("1.3"))
        assertEquals(listOf(1, 3, 0), AppUpdate.parseVersion(" 1.3.0+build5 "))
        assertTrue(AppUpdate.parseVersion("raro").isEmpty())
        assertTrue(AppUpdate.parseVersion("v").isEmpty())
        assertTrue(AppUpdate.parseVersion("1.x.0").isEmpty())
    }

    @Test
    fun versionConMenosComponentesEquivaleACero() {
        assertFalse(AppUpdate.isNewer("1.3.0", "1.3"))
        assertFalse(AppUpdate.isNewer("1.3", "1.3.0"))
        assertTrue(AppUpdate.isNewer("1.2.10", "1.2.9"))
        assertFalse(AppUpdate.isNewer("1.2.9", "1.2.10"))
    }

    @Test
    fun eligeElApkAdjuntoChanta() {
        val json = """
            {
              "tag_name": "v1.3.0",
              "name": "Chanta IPTV v1.3.0",
              "body": "Novedades",
              "html_url": "https://github.com/peputogamer2/lumo-tv/releases/tag/v1.3.0",
              "published_at": "2026-12-18T20:00:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {"name": "notas.txt", "browser_download_url": "https://example.com/notas.txt", "size": 10},
                {"name": "chanta-iptv.apk", "browser_download_url": "https://example.com/chanta-iptv.apk", "size": 2500000}
              ]
            }
        """.trimIndent()
        val rel = AppUpdate.parseRelease(json)
        assertNotNull(rel)
        rel!!
        assertEquals("1.3.0", rel.versionName)
        assertEquals("v1.3.0", rel.tagName)
        assertEquals("chanta-iptv.apk", rel.apkName)
        assertEquals("https://example.com/chanta-iptv.apk", rel.apkUrl)
        assertEquals(2500000L, rel.apkSize)
        assertEquals("Chanta IPTV v1.3.0", rel.title)
        assertEquals("Novedades", rel.notes)
    }

    @Test
    fun usaFallbackSiNoHayAssetApk() {
        val json = """{"tag_name":"v1.4.0","name":"","body":"","assets":[]}"""
        val rel = AppUpdate.parseRelease(json)
        assertNotNull(rel)
        assertEquals(
            "https://github.com/peputogamer2/lumo-tv/releases/download/v1.4.0/chanta-iptv.apk",
            rel!!.apkUrl
        )
        assertEquals("Chanta IPTV v1.4.0", rel.title)
    }

    @Test
    fun aceptaCualquierApkSiNoEstaElNombrePreferido() {
        val json = """
            {"tag_name":"v1.3.0","assets":[{"name":"app-release.apk","browser_download_url":"https://example.com/app-release.apk","size":123}]}
        """.trimIndent()
        val rel = AppUpdate.parseRelease(json)!!
        assertEquals("https://example.com/app-release.apk", rel.apkUrl)
        assertEquals("app-release.apk", rel.apkName)
    }

    @Test
    fun ignoraBorradoresPreReleasesYJsonInvalido() {
        assertNull(AppUpdate.parseRelease("no es json"))
        assertNull(AppUpdate.parseRelease("""{"tag_name":""}"""))
        assertNull(AppUpdate.parseRelease("""{"tag_name":"v1.3.0","draft":true}"""))
        assertNull(AppUpdate.parseRelease("""{"tag_name":"v1.3.0","prerelease":true}"""))
    }

    @Test
    fun parseVersionRechazaNegativosYAceptaPrefijoRazonable() {
        assertTrue(AppUpdate.parseVersion("-1.3.0").isEmpty())
        assertTrue(AppUpdate.parseVersion("1.-1.0").isEmpty())
        assertTrue(AppUpdate.parseVersion("1.3.-2").isEmpty())
        assertEquals(listOf(1, 3, 0), AppUpdate.parseVersion("release-1.3.0"))
        assertEquals(listOf(1, 3, 0), AppUpdate.parseVersion("build.1.3.0"))
        assertEquals(listOf(1, 3, 0), AppUpdate.parseVersion("v1.3.0-rc.1"))
        assertTrue(AppUpdate.parseVersion("release").isEmpty())
    }

    @Test
    fun releaseConPrefijoNoNumericoSeNormaliza() {
        val rel = AppUpdate.parseRelease("""{"tag_name":"release-1.3.0","assets":[]}""")!!
        assertEquals("1.3.0", rel.versionName)
        assertEquals("release-1.3.0", rel.tagName)
        assertTrue(AppUpdate.isNewer(rel.versionName, "1.2.1"))
    }

    @Test
    fun fallbackConservaBarrasDelTagYCodificaEspacios() {
        assertEquals(
            "https://github.com/peputogamer2/lumo-tv/releases/download/v1.3/rc%201/chanta-iptv.apk",
            AppUpdate.fallbackApkUrl("v1.3/rc 1")
        )
        val rel = AppUpdate.parseRelease("""{"tag_name":"v1.3/rc 1","assets":[]}""")!!
        assertEquals("https://github.com/peputogamer2/lumo-tv/releases/download/v1.3/rc%201/chanta-iptv.apk", rel.apkUrl)
    }

    @Test
    fun ignoraAssetsConUrlNoHttpsYUsaFallback() {
        val json = """
            {"tag_name":"v1.4.0","assets":[
              {"name":"chanta-iptv.apk","browser_download_url":"http://example.com/chanta-iptv.apk","size":10},
              {"name":"otro.apk","browser_download_url":"ftp://example.com/otro.apk","size":10}
            ]}
        """.trimIndent()
        val rel = AppUpdate.parseRelease(json)!!
        assertEquals("https://github.com/peputogamer2/lumo-tv/releases/download/v1.4.0/chanta-iptv.apk", rel.apkUrl)
        assertEquals(AppUpdate.FALLBACK_APK_NAME, rel.apkName)
    }

    @Test
    fun releasePersistidaSeReconstruyeYValida() {
        val rel = AppUpdate.parseRelease(
            """{"tag_name":"v1.3.0","name":"Chanta","body":"Notas","assets":[{"name":"chanta-iptv.apk","browser_download_url":"https://example.com/a.apk","size":42}]}"""
        )!!
        val raw = AppUpdate.encodePersisted(rel)
        assertEquals(rel, AppUpdate.decodePersisted(raw))
        assertNull(AppUpdate.decodePersisted(null))
        assertNull(AppUpdate.decodePersisted("no es json"))
        assertNull(AppUpdate.decodePersisted("""{"versionName":"raro","apkUrl":"https://x/a.apk"}"""))
    }
}
