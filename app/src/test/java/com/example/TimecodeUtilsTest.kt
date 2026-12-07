package com.example

import com.example.model.TimecodeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TimecodeUtilsTest {

    @Test
    fun formatMmSsMs_formatsZeroAndCentisecondsCorrectly() {
        assertEquals("00:00.00", TimecodeUtils.formatMmSsMs(0L))
        assertEquals("00:05.42", TimecodeUtils.formatMmSsMs(5420L))
        assertEquals("02:15.09", TimecodeUtils.formatMmSsMs(135090L))
    }

    @Test
    fun parseTimecodeToMs_handlesMmSsMsAndSeconds() {
        assertEquals(5420L, TimecodeUtils.parseTimecodeToMs("00:05.420"))
        assertEquals(5420L, TimecodeUtils.parseTimecodeToMs("00:05.42"))
        assertEquals(75000L, TimecodeUtils.parseTimecodeToMs("01:15"))
        assertEquals(12500L, TimecodeUtils.parseTimecodeToMs("12.5"))
        assertNull(TimecodeUtils.parseTimecodeToMs("01:75.00"))
        assertNull(TimecodeUtils.parseTimecodeToMs("invalid"))
    }

    @Test
    fun validateRange_enforcesOrderMinDurationAndBounds() {
        assertNull(TimecodeUtils.validateRange(1000L, 5000L, 10_000L))
        assertNotNull(TimecodeUtils.validateRange(5000L, 5000L, 10_000L))
        assertNotNull(TimecodeUtils.validateRange(6000L, 5000L, 10_000L))
        assertNotNull(TimecodeUtils.validateRange(1000L, 1050L, 10_000L))
        assertNotNull(TimecodeUtils.validateRange(1000L, 12_000L, 10_000L))
    }
}
