package com.jjswigut.eventide.map.components

import com.jjswigut.eventide.data.models.TideDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TripPlannerTest {
    @Test
    fun `planner date uses readable date and falls back when parsed date is missing`() {
        assertEquals("Tue, Jun 9", plannerDate(TideDay("Tuesday", emptyList(), LocalDate.of(2026, 6, 9))))
        assertEquals("Tuesday", plannerDate(TideDay("Tuesday", emptyList())))
    }

    @Test
    fun `planner wind direction distinguishes variable from compass bearing`() {
        assertEquals("From NW", plannerWindDirection("NW"))
        assertEquals("Variable", plannerWindDirection("Variable"))
    }
}
