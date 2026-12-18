package com.lumotv.iptv.data.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests JVM puros de [PlaybackProgress]: fraccion, reanudacion y persistencia JSON.
 */
class PlaybackProgressTest {

    private val delta = 0.0001f

    // --- fraction ---

    @Test
    fun fractionIsPositionOverDuration() {
        assertEquals(0.5f, PlaybackProgress(50L, 100L, 1L).fraction, delta)
        assertEquals(0f, PlaybackProgress(0L, 100L, 1L).fraction, delta)
        assertEquals(0.8f, PlaybackProgress(80L, 100L, 1L).fraction, delta)
        assertEquals(1f, PlaybackProgress(100L, 100L, 1L).fraction, delta)
    }

    @Test
    fun fractionIsZeroForNegativePositionOrNonPositiveDuration() {
        assertEquals(0f, PlaybackProgress(-10L, 100L, 1L).fraction, delta)
        assertEquals(0f, PlaybackProgress(-1L, 100L, 1L).fraction, delta)
        assertEquals(0f, PlaybackProgress(50L, 0L, 1L).fraction, delta)
        assertEquals(0f, PlaybackProgress(0L, 0L, 1L).fraction, delta)
        assertEquals(0f, PlaybackProgress(50L, -100L, 1L).fraction, delta)
    }

    @Test
    fun fractionClampsAboveOne() {
        assertEquals(1f, PlaybackProgress(150L, 100L, 1L).fraction, delta)
        assertEquals(1f, PlaybackProgress(900_000L, 100L, 1L).fraction, delta)
        assertEquals(1f, PlaybackProgress(Long.MAX_VALUE, 1L, 1L).fraction, delta)
    }

    // --- canResume ---

    @Test
    fun canResumeTrueForMidPlayback() {
        assertTrue(PlaybackProgress(60_000L, 600_000L, 1L).canResume)
        assertTrue(PlaybackProgress(PlaybackProgress.MIN_RESUME_MS, 600_000L, 1L).canResume)
        assertTrue(PlaybackProgress(579_999L, 600_000L, 1L).canResume)
    }

    @Test
    fun canResumeFalseBeforeMinResume() {
        assertFalse(PlaybackProgress(14_999L, 600_000L, 1L).canResume)
        assertFalse(PlaybackProgress(0L, 600_000L, 1L).canResume)
        assertFalse(PlaybackProgress(-5_000L, 600_000L, 1L).canResume)
    }

    @Test
    fun canResumeFalseNearEnd() {
        assertFalse(
            PlaybackProgress(600_000L - PlaybackProgress.END_MARGIN_MS, 600_000L, 1L).canResume
        )
        assertFalse(PlaybackProgress(599_000L, 600_000L, 1L).canResume)
        assertFalse(PlaybackProgress(650_000L, 600_000L, 1L).canResume)
    }

    @Test
    fun canResumeFalseForNonPositiveDuration() {
        assertFalse(PlaybackProgress(60_000L, 0L, 1L).canResume)
        assertFalse(PlaybackProgress(60_000L, -600_000L, 1L).canResume)
    }

    // --- toJson / fromJson ---

    @Test
    fun jsonRoundtripPreservesFields() {
        val original = PlaybackProgress(
            positionMs = 123_456L,
            durationMs = 3_600_000L,
            updatedAt = 1_700_000_000_000L
        )

        val raw = original.toJson()
        assertEquals(123_456L, raw.getLong("positionMs"))
        assertEquals(3_600_000L, raw.getLong("durationMs"))
        assertEquals(1_700_000_000_000L, raw.getLong("updatedAt"))

        val restored = PlaybackProgress.fromJson(JSONObject(raw.toString()))
        assertNotNull(restored)
        restored!!
        assertEquals(original.positionMs, restored.positionMs)
        assertEquals(original.durationMs, restored.durationMs)
        assertEquals(original.updatedAt, restored.updatedAt)
        assertEquals(original, restored)
    }

    @Test
    fun fromJsonReturnsNullWhenRequiredFieldsMissing() {
        assertNull(PlaybackProgress.fromJson(JSONObject()))
        assertNull(PlaybackProgress.fromJson(JSONObject().put("positionMs", 60_000L)))
        assertNull(PlaybackProgress.fromJson(JSONObject().put("durationMs", 600_000L)))
        assertNull(PlaybackProgress.fromJson(JSONObject().put("updatedAt", 1_700_000_000_000L)))
    }

    @Test
    fun fromJsonReturnsNullForInvalidValues() {
        assertNull(PlaybackProgress.fromJson(positionAndDuration(-1L, 100L)))
        assertNull(PlaybackProgress.fromJson(positionAndDuration(-60_000L, 600_000L)))
        assertNull(PlaybackProgress.fromJson(positionAndDuration(0L, 0L)))
        assertNull(PlaybackProgress.fromJson(positionAndDuration(60_000L, 0L)))
        assertNull(PlaybackProgress.fromJson(positionAndDuration(60_000L, -100L)))
        assertNull(
            PlaybackProgress.fromJson(
                JSONObject().put("positionMs", "abc").put("durationMs", 600_000L)
            )
        )
        assertNull(
            PlaybackProgress.fromJson(
                JSONObject().put("positionMs", 60_000L).put("durationMs", "abc")
            )
        )
    }

    @Test
    fun fromJsonAcceptsZeroPositionWithPositiveDuration() {
        val restored = PlaybackProgress.fromJson(positionAndDuration(0L, 600_000L))
        assertNotNull(restored)
        assertEquals(0L, restored!!.positionMs)
        assertEquals(600_000L, restored.durationMs)
    }

    @Test
    fun fromJsonClampsPositionToDuration() {
        val restored = PlaybackProgress.fromJson(positionAndDuration(900_000L, 600_000L))
        assertNotNull(restored)
        assertEquals(600_000L, restored!!.positionMs)
        assertEquals(600_000L, restored.durationMs)
    }

    @Test
    fun fromJsonDefaultsUpdatedAtWhenMissingOrNonPositive() {
        val before = System.currentTimeMillis()
        val missing = PlaybackProgress.fromJson(positionAndDuration(60_000L, 600_000L))
        val zero = PlaybackProgress.fromJson(
            positionAndDuration(60_000L, 600_000L).put("updatedAt", 0L)
        )
        val negative = PlaybackProgress.fromJson(
            positionAndDuration(60_000L, 600_000L).put("updatedAt", -5L)
        )
        val after = System.currentTimeMillis()

        assertNotNull(missing)
        assertNotNull(zero)
        assertNotNull(negative)
        assertTrue(missing!!.updatedAt in before..after)
        assertTrue(zero!!.updatedAt in before..after)
        assertTrue(negative!!.updatedAt in before..after)
    }

    private fun positionAndDuration(positionMs: Long, durationMs: Long): JSONObject =
        JSONObject()
            .put("positionMs", positionMs)
            .put("durationMs", durationMs)
}
