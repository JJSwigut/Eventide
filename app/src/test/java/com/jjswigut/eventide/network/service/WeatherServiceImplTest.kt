package com.jjswigut.eventide.network.service

import com.jjswigut.eventide.data.models.Weather
import com.jjswigut.eventide.network.client.WeatherServiceClient
import com.jjswigut.eventide.network.responses.WeatherForecastProperties
import com.jjswigut.eventide.network.responses.WeatherPeriod
import io.ktor.client.engine.mock.MockEngine
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.OffsetDateTime

class WeatherServiceImplTest {
    @Test
    fun `convertPeriodsToDaily preserves forecast validity and issued times`() {
        val service = WeatherServiceImpl(WeatherServiceClient(MockEngine { error("No network expected") }))
        val weather = service.convertPeriodsToDaily(
            WeatherForecastProperties(
                updateTime = "2026-07-07T12:30:00-04:00",
                generatedAt = "2026-07-07T12:00:00-04:00",
                periods = listOf(
                    period(
                        name = "Today",
                        isDaytime = true,
                        temperature = 78,
                        startTime = "2026-07-07T06:00:00-04:00",
                        endTime = "2026-07-07T18:00:00-04:00",
                    ),
                    period(
                        name = "Tonight",
                        isDaytime = false,
                        temperature = 62,
                        startTime = "2026-07-07T18:00:00-04:00",
                        endTime = "2026-07-08T06:00:00-04:00",
                    ),
                ),
            ),
        )

        assertEquals(1, weather.size)
        assertEquals(78, weather.first().highTemp)
        assertEquals(62, weather.first().lowTemp)
        assertEquals(OffsetDateTime.parse("2026-07-07T06:00:00-04:00"), weather.first().forecastStart)
        assertEquals(OffsetDateTime.parse("2026-07-08T06:00:00-04:00"), weather.first().forecastEnd)
        assertEquals(OffsetDateTime.parse("2026-07-07T12:30:00-04:00"), weather.first().forecastIssuedAt)
        assertEquals("National Weather Service", weather.first().source)
        assertEquals("Forecast", weather.first().sourceType)
        assertEquals("SW", weather.first().windDirection)
        assertEquals("SW", weather.first().windDirectionLabel)
        assertEquals(225f, weather.first().windBearingDegrees ?: -1f, 0f)
    }

    @Test
    fun `variable wind direction is retained without a compass bearing`() {
        val service = WeatherServiceImpl(WeatherServiceClient(MockEngine { error("No network expected") }))
        val weather = service.convertPeriodsToDaily(
            WeatherForecastProperties(
                periods = listOf(
                    period(
                        name = "Today",
                        isDaytime = true,
                        temperature = 78,
                        startTime = "2026-07-07T06:00:00-04:00",
                        endTime = "2026-07-07T18:00:00-04:00",
                        windDirection = "Variable",
                    ),
                ),
            ),
        ).single()

        assertEquals("Variable", weather.windDirection)
        assertEquals("Variable", weather.windDirectionLabel)
        assertEquals(null, weather.windBearingDegrees)
    }

    @Test
    fun `unknown and absent directions do not produce a compass bearing`() {
        val unknown = Weather(
            date = "Today",
            highTemp = 78,
            lowTemp = 62,
            conditions = "Sunny",
            iconUrl = "",
            windSpeed = "5 mph",
            windDirection = "",
        )
        val absent = unknown.copy(windDirection = null)

        assertEquals(null, unknown.windDirectionLabel)
        assertEquals(null, unknown.windBearingDegrees)
        assertEquals(null, absent.windDirectionLabel)
        assertEquals(null, absent.windBearingDegrees)
    }

    private fun period(
        name: String,
        isDaytime: Boolean,
        temperature: Int,
        startTime: String,
        endTime: String,
        windDirection: String = "SW",
    ): WeatherPeriod {
        return WeatherPeriod(
            number = 1,
            name = name,
            startTime = startTime,
            endTime = endTime,
            isDaytime = isDaytime,
            temperature = temperature,
            temperatureUnit = "F",
            windSpeed = "5 mph",
            windDirection = windDirection,
            icon = "https://api.weather.gov/icons/test",
            shortForecast = "Sunny",
            detailedForecast = "Sunny.",
        )
    }
}
