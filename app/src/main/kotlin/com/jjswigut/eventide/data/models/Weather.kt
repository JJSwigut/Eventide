package com.jjswigut.eventide.data.models

import java.time.OffsetDateTime

/**
 * Simplified weather model for UI display.
 * Represents weather for a single day.
 */
data class Weather(
    val date: String, // e.g., "Monday"
    val highTemp: Int, // High temperature
    val lowTemp: Int, // Low temperature
    val conditions: String, // e.g., "Partly Cloudy"
    val iconUrl: String, // URL to weather icon
    val windSpeed: String, // e.g., "5 to 10 mph"
    val windDirection: String? = null,
    val forecastStart: OffsetDateTime? = null,
    val forecastEnd: OffsetDateTime? = null,
    val forecastIssuedAt: OffsetDateTime? = null,
    val source: String = "National Weather Service",
    val sourceType: String = "Forecast",
) {
    val windDirectionLabel: String?
        get() {
            val direction = windDirection?.trim()?.uppercase() ?: return null
            return if (direction == "VARIABLE") "Variable" else compassDirections[direction]
        }

    val windBearingDegrees: Float?
        get() = windDirectionLabel?.let(compassBearings::get)

    /**
     * Gets an emoji representation of the weather conditions.
     */
    fun getWeatherEmoji(): String {
        return when {
            conditions.contains("partly sunny", ignoreCase = true) -> "⛅️"
            conditions.contains("sunny", ignoreCase = true) -> "☀️"
            conditions.contains("clear", ignoreCase = true) -> "☀️"
            conditions.contains("partly cloudy", ignoreCase = true) -> "⛅"
            conditions.contains("mostly cloudy", ignoreCase = true) -> "🌥️"
            conditions.contains("cloudy", ignoreCase = true) -> "☁️"
            conditions.contains("overcast", ignoreCase = true) -> "☁️"
            conditions.contains("rain", ignoreCase = true) -> "🌧️"
            conditions.contains("shower", ignoreCase = true) -> "🌧️"
            conditions.contains("drizzle", ignoreCase = true) -> "🌦️"
            conditions.contains("thunder", ignoreCase = true) -> "⛈️"
            conditions.contains("storm", ignoreCase = true) -> "⛈️"
            conditions.contains("snow", ignoreCase = true) -> "❄️"
            conditions.contains("flurr", ignoreCase = true) -> "🌨️"
            conditions.contains("sleet", ignoreCase = true) -> "🌨️"
            conditions.contains("fog", ignoreCase = true) -> "🌫️"
            conditions.contains("haze", ignoreCase = true) -> "🌫️"
            conditions.contains("mist", ignoreCase = true) -> "🌫️"
            conditions.contains("wind", ignoreCase = true) -> "💨"
            else -> "🌤️" // Default to partly sunny
        }
    }

    private companion object {
        val compassDirections = mapOf(
            "N" to "N", "NNE" to "NNE", "NE" to "NE", "ENE" to "ENE",
            "E" to "E", "ESE" to "ESE", "SE" to "SE", "SSE" to "SSE",
            "S" to "S", "SSW" to "SSW", "SW" to "SW", "WSW" to "WSW",
            "W" to "W", "WNW" to "WNW", "NW" to "NW", "NNW" to "NNW",
            "NORTH" to "N", "NORTH-NORTHEAST" to "NNE", "NORTHEAST" to "NE",
            "EAST-NORTHEAST" to "ENE", "EAST" to "E", "EAST-SOUTHEAST" to "ESE",
            "SOUTHEAST" to "SE", "SOUTH-SOUTHEAST" to "SSE", "SOUTH" to "S",
            "SOUTH-SOUTHWEST" to "SSW", "SOUTHWEST" to "SW", "WEST-SOUTHWEST" to "WSW",
            "WEST" to "W", "WEST-NORTHWEST" to "WNW", "NORTHWEST" to "NW",
            "NORTH-NORTHWEST" to "NNW",
        )
        val compassBearings = mapOf(
            "N" to 0f, "NNE" to 22.5f, "NE" to 45f, "ENE" to 67.5f,
            "E" to 90f, "ESE" to 112.5f, "SE" to 135f, "SSE" to 157.5f,
            "S" to 180f, "SSW" to 202.5f, "SW" to 225f, "WSW" to 247.5f,
            "W" to 270f, "WNW" to 292.5f, "NW" to 315f, "NNW" to 337.5f,
        )
    }
}

/**
 * Grid coordinates for a station, used to fetch weather.
 * Cache these to avoid repeated /points API calls.
 */
data class WeatherGrid(
    val office: String, // NWS office code
    val gridX: Int, // Grid X coordinate
    val gridY: Int, // Grid Y coordinate
)
