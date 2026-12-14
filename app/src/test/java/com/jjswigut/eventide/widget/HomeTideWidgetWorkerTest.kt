package com.jjswigut.eventide.widget

import com.jjswigut.eventide.data.models.Tide
import com.jjswigut.eventide.data.models.TideDay
import com.jjswigut.eventide.data.models.TideValue
import com.jjswigut.eventide.data.models.Weather
import com.jjswigut.eventide.network.utils.Either
import com.jjswigut.eventide.repository.NoaaRepository
import com.jjswigut.eventide.settings.AppSettings
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime

class HomeTideWidgetWorkerTest {
    private val repository = mockk<NoaaRepository>()
    private val settings = AppSettings(homeStationId = "station-1")
    private val now = Instant.parse("2026-12-13T02:00:00Z")

    @Test
    fun nextPredictionUsesStationOffsetRatherThanPhoneDate() = runTest {
        val stationDate = LocalDate.of(2026, 12, 12)
        coEvery { repository.getAllStations() } returns Either.success(emptyList())
        coEvery { repository.getTidesForStation("station-1") } returns Either.success(
            listOf(
                TideDay(
                    date = stationDate.toString(),
                    dateValue = stationDate,
                    tides = listOf(tide(stationDate.atTime(19, 0), TideValue.High)),
                ),
            ),
        )
        coEvery { repository.getWeatherForStation("station-1") } returns Either.success(
            listOf(forecast(stationDate)),
        )

        val content = renderHomeTide(repository, settings, now)

        assertEquals("Next high tide", content.prediction)
        assertEquals("Sat, Dec 12\n7:00pm · 3.00ft", content.dateTimeHeight)
    }

    @Test
    fun uncertainStationTimeShowsDatedPredictionWithoutNextLabel() = runTest {
        val stationDate = LocalDate.of(2026, 12, 12)
        coEvery { repository.getAllStations() } returns Either.success(emptyList())
        coEvery { repository.getTidesForStation("station-1") } returns Either.success(
            listOf(
                TideDay(
                    date = stationDate.toString(),
                    dateValue = stationDate,
                    tides = listOf(tide(stationDate.atTime(19, 0), TideValue.Low)),
                ),
            ),
        )
        coEvery { repository.getWeatherForStation("station-1") } returns Either.success(emptyList())

        val content = renderHomeTide(repository, settings, now)

        assertEquals("Low tide", content.prediction)
        assertEquals("Sat, Dec 12\n7:00pm · 3.00ft", content.dateTimeHeight)
    }

    @Test
    fun tomorrowForecastAloneCannotEstablishNextTide() = runTest {
        val tomorrow = LocalDate.of(2026, 12, 13)
        coEvery { repository.getAllStations() } returns Either.success(emptyList())
        coEvery { repository.getTidesForStation("station-1") } returns Either.success(
            listOf(
                TideDay(
                    date = tomorrow.toString(),
                    dateValue = tomorrow,
                    tides = listOf(tide(tomorrow.atTime(4, 0), TideValue.Low)),
                ),
            ),
        )
        coEvery { repository.getWeatherForStation("station-1") } returns Either.success(listOf(forecast(tomorrow)))
        assertEquals("Low tide", renderHomeTide(repository, settings, now).prediction)
    }

    private fun tide(time: LocalDateTime, value: TideValue) =
        Tide(time.toLocalTime().toString(), value, "3.00ft", dateTime = time, heightFeet = 3.0)

    private fun forecast(date: LocalDate) = Weather(
        date = date.toString(),
        highTemp = 60,
        lowTemp = 50,
        conditions = "Clear",
        iconUrl = "",
        windSpeed = "",
        forecastStart = OffsetDateTime.parse("${date}T00:00:00-08:00"),
        forecastEnd = OffsetDateTime.parse("${date.plusDays(1)}T00:00:00-08:00"),
    )
}
