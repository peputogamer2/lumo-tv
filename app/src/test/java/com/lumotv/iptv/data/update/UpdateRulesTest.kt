package com.lumotv.iptv.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateRulesTest {

    @Test
    fun limiteDeTamanoDelApk() {
        assertEquals(200L * 1024 * 1024, UpdateRules.MAX_APK_BYTES)
        assertFalse(UpdateRules.exceedsMaxApkSize(0L))
        assertFalse(UpdateRules.exceedsMaxApkSize(-1L))
        assertFalse(UpdateRules.exceedsMaxApkSize(UpdateRules.MAX_APK_BYTES))
        assertTrue(UpdateRules.exceedsMaxApkSize(UpdateRules.MAX_APK_BYTES + 1L))
    }

    @Test
    fun soloUrlsHttpsSonSeguras() {
        assertTrue(UpdateRules.isSecureUrl("https://github.com/a.apk"))
        assertTrue(UpdateRules.isSecureUrl("  HTTPS://example.com/a.apk"))
        assertFalse(UpdateRules.isSecureUrl("http://github.com/a.apk"))
        assertFalse(UpdateRules.isSecureUrl("ftp://example.com/a.apk"))
        assertFalse(UpdateRules.isSecureUrl("file:///sdcard/a.apk"))
        assertFalse(UpdateRules.isSecureUrl(""))
    }

    @Test
    fun erroresHttpDeGithubSeMapean() {
        val limit = UpdateRules.githubHttpError(403)
        assertTrue(limit.contains("limitó"))
        assertEquals(UpdateRules.githubHttpError(403), UpdateRules.githubHttpError(429))
        assertEquals("GitHub respondió HTTP 404", UpdateRules.githubHttpError(404))
        assertEquals("GitHub respondió HTTP 500", UpdateRules.githubHttpError(500))
    }
}
