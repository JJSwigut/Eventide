package com.jjswigut.eventide.map.components

import com.jjswigut.eventide.data.models.Tide
import com.jjswigut.eventide.data.models.TideDay
import com.jjswigut.eventide.data.models.TideValue
import com.jjswigut.eventide.data.models.Weather
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime

class NextTidePredictionTest {
    private val today = LocalDate.of(2026, 12, 13)
    private val now = today.atTime(23, 55)

    @Test
    fun selectsNextPredictionAfterCurrentTimeAcrossMidnight() {
        val day = TideDay(
            date = "Today",
            dateValue = today,
            tides = listOf(
                tide(today.atTime(18, 0), TideValue.High),
            ),
        )

        val tomorrow = TideDay("Tomorrow", listOf(tide(today.plusDays(1).atTime(1, 10), TideValue.Low)), today.plusDays(1))
        assertEquals(
            TidePredictionResult.Available(tomorrow.tides.first()),
            nextTidePrediction(day, now, tomorrow),
        )
    }

    @Test
    fun reportsTodayAsPastWhenAllPredictionsAreStale() {
        val day = TideDay("Today", listOf(tide(today.atTime(8, 0), TideValue.High)), dateValue = today)

        assertEquals(TidePredictionResult.PastDay, nextTidePrediction(day, now))
    }

    @Test
    fun choosesEarliestPredictionOnAFutureDay() {
        val future = today.plusDays(2)
        val day = TideDay(
            date = "Future",
            dateValue = future,
            tides = listOf(
                tide(future.atTime(13, 0), TideValue.High),
                tide(future.atTime(3, 0), TideValue.Low),
            ),
        )

        assertEquals(TidePredictionResult.Available(day.tides[1]), nextTidePrediction(day, now))
    }

    @Test
    fun reportsPastSelectedDayAndMissingDateAsUnavailable() {
        val past = TideDay("Past", listOf(tide(today.minusDays(1).atTime(8, 0), TideValue.High)))
        val noTime = TideDay("Unknown", listOf(Tide("--", TideValue.High, "--")))

        assertEquals(TidePredictionResult.PastDay, nextTidePrediction(past, now))
        assertEquals(TidePredictionResult.Unavailable, nextTidePrediction(noTime, now))
    }

    @Test
    fun stationClockUsesForecastOffsetAndRejectsMismatchedDates() {
        val weather = Weather(
            "Sunday",
            65,
            44,
            "Sunny",
            "",
            "5 mph",
            forecastStart = OffsetDateTime.parse("2026-12-13T06:00:00-08:00"),
            forecastEnd = OffsetDateTime.parse("2026-12-13T18:00:00-08:00"),
        )
        val day = TideDay("Sunday", emptyList(), today, weather)
        val instant = Instant.parse("2026-12-14T02:00:00Z")
        assertEquals(today.atTime(18, 0), day.stationTime(instant))
        assertEquals(null, day.copy(dateValue = today.plusDays(1)).stationTime(instant))
        assertEquals(null, day.copy(weather = null).stationTime(instant))
    }

    private fun tide(time: LocalDateTime, value: TideValue) =
        Tide(time.toLocalTime().toString(), value, "--", dateTime = time, heightFeet = 1.0)
}
