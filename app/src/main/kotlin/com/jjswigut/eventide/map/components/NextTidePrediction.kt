package com.jjswigut.eventide.map.components

import com.jjswigut.eventide.data.models.Tide
import com.jjswigut.eventide.data.models.TideDay
import java.time.Instant
import java.time.LocalDateTime

// NOAA predictions use station wall time, not necessarily the phone's time zone.
internal fun TideDay.stationTime(instant: Instant): LocalDateTime? {
    val start = weather?.forecastStart ?: return null
    if (start.toLocalDate() != dateValue || weather.forecastEnd?.offset != start.offset) return null
    return LocalDateTime.ofInstant(instant, start.offset)
}

internal sealed interface TidePredictionResult {
    data class Available(val tide: Tide) : TidePredictionResult
    data object PastDay : TidePredictionResult
    data object Unavailable : TidePredictionResult
}

internal fun nextTidePrediction(
    day: TideDay,
    now: LocalDateTime?,
    followingDay: TideDay? = null,
): TidePredictionResult {
    if (day.isTidesLoading || day.tides.isEmpty()) return TidePredictionResult.Unavailable

    val date = day.dateValue ?: day.tides.mapNotNull { it.dateTime?.toLocalDate() }.minOrNull()
        ?: return TidePredictionResult.Unavailable
    if (now != null && date.isBefore(now.toLocalDate())) return TidePredictionResult.PastDay

    val tides = day.tides.filter { it.dateTime?.toLocalDate() == date }
    if (tides.isEmpty()) return TidePredictionResult.Unavailable
    val today = now != null && date == now.toLocalDate()
    val next = tides.filter { !today || !it.dateTime!!.isBefore(now) }.minByOrNull { it.dateTime!! }
    if (next != null) return TidePredictionResult.Available(next)
    val tomorrow = followingDay?.takeIf { it.dateValue == date.plusDays(1) && !it.isTidesLoading }
        ?.tides?.filter { it.dateTime?.toLocalDate() == date.plusDays(1) }?.minByOrNull { it.dateTime!! }
    return tomorrow?.let(TidePredictionResult::Available) ?: TidePredictionResult.PastDay
}
