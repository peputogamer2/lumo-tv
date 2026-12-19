package com.lumotv.iptv.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerPrefsTest {

    @Test
    fun subtitleStyleRoundTrip() {
        val style = SubtitleStyle(
            sizePct = 140, bottomPct = 20, offsetXPct = -6, textColor = 0xFFFFE14D.toInt(), bold = true,
            font = SubtitleFont.SERIF, background = true, bgColor = 0xFF0E1A33.toInt(), bgOpacity = 70,
            borderWidth = 5, borderColor = 0xFFB3261E.toInt(), shadow = false
        )
        assertEquals(style, SubtitleStyle.decode(style.encode()))
    }

    @Test
    fun subtitleStyleDefaultsAndClamp() {
        assertEquals(SubtitleStyle(), SubtitleStyle.decode(null))
        assertEquals(SubtitleStyle(), SubtitleStyle.decode("basura"))
        val clamped = SubtitleStyle.decode("size=999;bottom=-5;x=90;border=40;bgAlpha=300")
        assertEquals(SubtitleStyle.SIZE_MAX, clamped.sizePct)
        assertEquals(0, clamped.bottomPct)
        assertEquals(SubtitleStyle.OFFSET_MAX, clamped.offsetXPct)
        assertEquals(SubtitleStyle.BORDER_MAX, clamped.borderWidth)
        assertEquals(100, clamped.bgOpacity)
    }

    @Test
    fun colorStepIsCircular() {
        val last = SubtitleColors.text.last().argb
        assertEquals(SubtitleColors.text.first().argb, SubtitleColors.step(last, SubtitleColors.text, 1))
        assertEquals(last, SubtitleColors.step(SubtitleColors.text.first().argb, SubtitleColors.text, -1))
    }

    @Test
    fun keysGroupEpisodesBySeries() {
        val a = TrackMemoryRules.keyFor(MediaKind.EPISODE, "src", "ep1", "77", "Serie")
        val b = TrackMemoryRules.keyFor(MediaKind.EPISODE, "src", "ep2", "77", "Serie")
        assertEquals(a, b)
        assertEquals("m|src|mov", TrackMemoryRules.keyFor(MediaKind.MOVIE, "src", "mov", "", ""))
        assertNull(TrackMemoryRules.keyFor(MediaKind.LIVE, "src", "ch", "", ""))
    }

    @Test
    fun matchPrefersLanguageAndLabel() {
        val cands = listOf(
            TrackCandidate("en", "English"),
            TrackCandidate("spa", "Español Latino"),
            TrackCandidate("es", "Español (Forzados)")
        )
        assertEquals(1, TrackMemoryRules.match(TrackPick("es", "Español Latino", 0), cands))
        // Mismo idioma con otro nombre: respeta si eran forzados o no.
        assertEquals(2, TrackMemoryRules.match(TrackPick("es", "Forced", 0), cands))
        assertEquals(1, TrackMemoryRules.match(TrackPick("es", "Castellano", 0), cands))
        // Idioma que no existe en este episodio: no se cambia nada.
        assertNull(TrackMemoryRules.match(TrackPick("fr", "Français", 0), cands))
    }

    @Test
    fun matchFallsBackToPositionWithoutLanguages() {
        val cands = listOf(TrackCandidate("", ""), TrackCandidate("", ""))
        assertEquals(1, TrackMemoryRules.match(TrackPick("", "", 1), cands))
        assertNull(TrackMemoryRules.match(TrackPick("", "", 5), cands))
    }

    @Test
    fun trackMemoryRoundTrip() {
        val map = linkedMapOf(
            "s|src|77" to TrackMemory(TrackPick("es", "Lat\tino", 1), null, true),
            "m|x" to TrackMemory(null, TrackPick("en", "", 0), false),
            "m|empty" to TrackMemory()
        )
        val back = TrackMemoryRules.decode(TrackMemoryRules.encode(map))
        assertEquals(2, back.size)
        assertEquals(TrackPick("es", "Lat ino", 1), back["s|src|77"]?.audio)
        assertTrue(back["s|src|77"]!!.textOff)
        assertEquals(TrackPick("en", "", 0), back["m|x"]?.text)
    }

    @Test
    fun clockRoundTrip() {
        val c = ClockSettings(ClockMode.NO_SIDEBAR, ClockCorner.BOTTOM_LEFT, ClockSize.LARGE, showDate = true, use24h = false)
        assertEquals(c, ClockSettings.decode(c.encode()))
        assertEquals(ClockSettings(), ClockSettings.decode(""))
        assertTrue(!ClockSettings().use24h)
        assertTrue(!ClockSettings.decode("mode=always;h24=1").use24h)
        assertEquals(ClockMode.ALWAYS, ClockMode.NO_SIDEBAR.cycle(1))
        assertEquals(ClockMode.ALWAYS, ClockMode.OFF.cycle(-1))
    }

    @Test
    fun seekSettingsSteps() {
        assertEquals(SeekSettings(), SeekSettings.decode(null))
        val custom = SeekSettings(stepSec = 45, accelerate = false)
        assertEquals(custom, SeekSettings.decode(custom.encode()))
        assertEquals(15, SeekSettings.stepAfter(10, 1))
        assertEquals(5, SeekSettings.stepAfter(10, -1))
        assertEquals(1, SeekSettings.stepAfter(1, -1))
        assertEquals(300, SeekSettings.stepAfter(300, 1))
        assertEquals(10, SeekSettings.stepAfter(7, 1))
        assertEquals("1 min 30 s", SeekSettings.label(90))
        assertEquals("5 min", SeekSettings.label(300))
    }

    @Test
    fun holdStepGrowsOnlyWithAcceleration() {
        val accel = SeekSettings(stepSec = 10, accelerate = true)
        assertEquals(10, accel.holdStepSec(0))
        assertTrue(accel.holdStepSec(40) > accel.holdStepSec(5))
        // Por defecto, igual que siempre: máximo ×12.
        assertEquals(120, accel.holdStepSec(40))
        assertEquals(120, accel.holdStepSec(100))
        assertEquals(600, SeekSettings(300, true).holdStepSec(100))
        // "El doble": la misma curva hasta ×12 y luego sigue hasta ×24.
        val double = SeekSettings(10, true, maxStepSec = SeekSettings.DOUBLE)
        assertEquals(accel.holdStepSec(40), double.holdStepSec(40))
        assertEquals(240, double.holdStepSec(100))
        assertTrue(double.secondsToMax() > accel.secondsToMax())
        val fixed = SeekSettings(stepSec = 30, accelerate = false)
        assertEquals(30, fixed.holdStepSec(100))
        // Máximo elegido y rapidez.
        assertEquals(30, SeekSettings(10, true, maxStepSec = 30).holdStepSec(100))
        // Un tope mayor que lo alcanzable se limita a ×24 y el tiempo es finito.
        val big = SeekSettings(10, true, maxStepSec = 600)
        assertEquals(240, big.capSec)
        assertEquals(240, big.holdStepSec(200))
        assertTrue(big.secondsToMax() < 60)
        // Pasar de opción se salta las que dan el mismo tope real.
        assertEquals(180, SeekSettings.nextMax(SeekSettings(10, true, 240), -1))
        assertEquals(240, SeekSettings.nextMax(SeekSettings(10, true, 240), 1))
        val slow = SeekSettings(10, true, rampPct = 200)
        assertEquals(accel.holdStepSec(20), slow.holdStepSec(40))
        assertTrue(slow.secondsToMax() > accel.secondsToMax())
        val custom = SeekSettings(15, false, SeekSettings.DOUBLE, 150)
        assertEquals(custom, SeekSettings.decode(custom.encode()))
        assertEquals(SeekSettings(10, true, 0, 100), SeekSettings.decode("step=10;accel=1;max=7;ramp=13"))
    }
}
