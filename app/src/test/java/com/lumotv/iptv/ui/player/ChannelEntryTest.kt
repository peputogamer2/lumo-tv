package com.lumotv.iptv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelEntryTest {

    @Test
    fun appendAddsDigitsInOrder() {
        assertEquals("1", ChannelEntry.append("", '1'))
        assertEquals("137", ChannelEntry.append("13", '7'))
        assertEquals("0", ChannelEntry.append("", '0'))
    }

    @Test
    fun appendIgnoresNonNumericCharacters() {
        assertEquals("", ChannelEntry.append("", 'a'))
        assertEquals("", ChannelEntry.append("", '/'))
        assertEquals("", ChannelEntry.append("", ' '))
        assertEquals("13", ChannelEntry.append("13", 'a'))
        assertEquals("13", ChannelEntry.append("13", '/'))
        assertEquals("13", ChannelEntry.append("13", ' '))
    }

    @Test
    fun appendLimitsToMaxDigits() {
        assertEquals(5, ChannelEntry.MAX_DIGITS)

        var buffer = ""
        for (digit in "123456") {
            buffer = ChannelEntry.append(buffer, digit)
        }
        assertEquals("12345", buffer)

        assertEquals("12345", ChannelEntry.append("12345", '6'))
    }

    @Test
    fun resolveIndexReturnsZeroBasedIndexForValidChannels() {
        assertEquals(0, ChannelEntry.resolveIndex("1", 51) ?: -1)
        assertEquals(12, ChannelEntry.resolveIndex("13", 51) ?: -1)
        assertEquals(50, ChannelEntry.resolveIndex("51", 51) ?: -1)
        assertEquals(0, ChannelEntry.resolveIndex("01", 51) ?: -1)
    }

    @Test
    fun resolveIndexReturnsNullForInvalidInput() {
        assertNull(ChannelEntry.resolveIndex("", 51))
        assertNull(ChannelEntry.resolveIndex("0", 51))
        assertNull(ChannelEntry.resolveIndex("52", 51))
        assertNull(ChannelEntry.resolveIndex("abc", 51))
        assertNull(ChannelEntry.resolveIndex("1", 0))
        assertNull(ChannelEntry.resolveIndex("1", -1))
    }
}
