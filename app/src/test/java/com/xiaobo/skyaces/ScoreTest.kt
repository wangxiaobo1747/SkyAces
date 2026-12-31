package com.xiaobo.skyaces

import org.junit.Assert.assertEquals
import org.junit.Test

class ScoreTest {
    @Test fun smallScoresKeepSixPixelDigits() {
        assertEquals("000000", formatScore(0L))
        assertEquals("000150", formatScore(150L))
        assertEquals("009999", formatScore(9_999L))
    }

    @Test fun wanKeepsAtMostTwoDecimalsAndDoesNotPromoteEarly() {
        assertEquals("1万", formatScore(10_000L))
        assertEquals("1.05万", formatScore(10_500L))
        assertEquals("3.12万", formatScore(31_250L))
        assertEquals("12.3万", formatScore(123_000L))
        assertEquals("128万", formatScore(1_280_000L))
        assertEquals("9999.99万", formatScore(99_999_999L))
    }

    @Test fun yiSupportsTheEntireLongRange() {
        assertEquals("1亿", formatScore(100_000_000L))
        assertEquals("2.36亿", formatScore(236_000_000L))
        assertEquals("21.47亿", formatScore(2_147_483_650L))
        assertEquals("92233720368.54亿", formatScore(Long.MAX_VALUE))
    }

    @Test fun awardsStayExactAcrossIntLimitAndNeverWrapNegative() {
        val score = addScore(2_147_483_600L, Kind.SCOUT.points)
        assertEquals(2_147_483_700L, score)
        assertEquals(2_147_486_700L, addScore(score, Falcon.POINTS))
        assertEquals(Long.MAX_VALUE, addScore(Long.MAX_VALUE-50, Kind.SCOUT.points))
        assertEquals(Long.MAX_VALUE, addScore(Long.MAX_VALUE, Falcon.POINTS))
    }
}
