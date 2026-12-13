package com.jjswigut.eventide.map.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class TideGraphTest {
    @Test
    fun `visible tide samples clamp progress and keep an initial trace`() {
        assertEquals(0, visibleTideSampleCount(totalSamples = 0, progress = 0f))
        assertEquals(1, visibleTideSampleCount(totalSamples = 1, progress = 0f))
        assertEquals(2, visibleTideSampleCount(totalSamples = 10, progress = -1f))
        assertEquals(6, visibleTideSampleCount(totalSamples = 10, progress = 0.5f))
        assertEquals(10, visibleTideSampleCount(totalSamples = 10, progress = 2f))
    }

    @Test
    fun `high tide labels keep both lines above the curve`() {
        val firstBaseline = tideLabelFirstBaseline(
            isHigh = true,
            graphTop = 100f,
            graphBottom = 220f,
        )

        assertEquals(66f, firstBaseline)
        assertTrue(firstBaseline + 24f < 100f)
    }

    @Test
    fun `low tide labels keep both lines below the curve`() {
        val firstBaseline = tideLabelFirstBaseline(
            isHigh = false,
            graphTop = 100f,
            graphBottom = 220f,
        )

        assertEquals(254f, firstBaseline)
        assertTrue(firstBaseline - 24f > 220f)
    }

    @Test
    fun `scrubber fraction clamps to the tide range`() {
        val start = LocalDate.of(2026, 6, 1).atTime(6, 0)
        val end = start.plusHours(12)

        assertEquals(start, timeAtFraction(start, end, -0.2f))
        assertEquals(start.plusHours(6), timeAtFraction(start, end, 0.5f))
        assertEquals(end, timeAtFraction(start, end, 1.2f))
        assertEquals(0f, fractionForTime(start, end, start.minusHours(1)))
        assertEquals(1f, fractionForTime(start, end, end.plusHours(1)))
    }

    @Test
    fun `daylight range clips sunrise and sunset to graph bounds`() {
        val start = LocalDate.of(2026, 6, 1).atTime(5, 30)
        val end = start.plusHours(15)

        assertEquals(
            listOf(start to LocalDate.of(2026, 6, 1).atTime(20, 30)),
            daylightRanges(start, end, LocalTime.of(5, 0), LocalTime.of(20, 30)),
        )
        assertTrue(daylightRanges(start, end, null, LocalTime.of(20, 30)).isEmpty())
        assertTrue(daylightRanges(start, end, LocalTime.of(21, 0), LocalTime.of(20, 30)).isEmpty())
    }
}
