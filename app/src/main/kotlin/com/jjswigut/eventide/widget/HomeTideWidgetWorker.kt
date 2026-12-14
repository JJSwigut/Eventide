package com.jjswigut.eventide.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jjswigut.eventide.data.models.Weather
import com.jjswigut.eventide.map.components.TidePredictionResult
import com.jjswigut.eventide.map.components.nextTidePrediction
import com.jjswigut.eventide.map.components.stationTime
import com.jjswigut.eventide.network.utils.Either
import com.jjswigut.eventide.repository.NoaaRepository
import com.jjswigut.eventide.settings.AppSettings
import com.jjswigut.eventide.settings.SettingsRepository
import com.jjswigut.eventide.settings.displayHeight
import com.jjswigut.eventide.settings.displayTime
import kotlinx.coroutines.flow.first
import org.koin.core.context.GlobalContext
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class HomeTideWidgetWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val manager = AppWidgetManager.getInstance(applicationContext)
        val provider = ComponentName(applicationContext, HomeTideWidget::class.java)
        val ids = manager.getAppWidgetIds(provider)
        if (ids.isEmpty()) return Result.success()

        return runCatching {
            val koin = GlobalContext.get()
            val repository = koin.get<NoaaRepository>()
            val settings = koin.get<SettingsRepository>().settings.first()
            val content = renderHomeTide(repository, settings, Instant.now())
            ids.forEach { manager.updateAppWidget(it, widgetViews(applicationContext, it, content)) }
            Result.success()
        }.getOrElse {
            if (it is kotlinx.coroutines.CancellationException) throw it
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}

internal data class HomeTideWidgetContent(
    val stationName: String,
    val status: String,
    val prediction: String,
    val dateTimeHeight: String,
    val source: String,
)

internal suspend fun renderHomeTide(
    repository: NoaaRepository,
    settings: AppSettings,
    now: Instant,
): HomeTideWidgetContent {
    val stationId = settings.homeStationId
        ?: return HomeTideWidgetContent(
            "Eventide",
            "No saved home station",
            "Tide unavailable",
            "Choose a home station in Eventide",
            "NOAA CO-OPS",
        )
    val station = (repository.getAllStations() as? Either.Success)?.value
        ?.firstOrNull { it.id == stationId }
    val stationName = station?.name ?: "Home station"
    val tides = (repository.getTidesForStation(stationId) as? Either.Success)?.value
        ?: return HomeTideWidgetContent(
            stationName,
            "Saved station - tide unavailable",
            "Tide unavailable",
            "Open Eventide to try again",
            "NOAA CO-OPS",
        )
    val weather = (repository.getWeatherForStation(stationId) as? Either.Success)?.value.orEmpty()
    val days = tides.map { day ->
        val matchedWeather = day.dateValue?.let { date ->
            weather.firstOrNull { forecast -> forecast.matchesStationDate(date) }
        }
        day.copy(weather = matchedWeather)
    }.sortedBy { it.dateValue }

    val knownZoneResult = days.firstNotNullOfOrNull { day ->
        val localNow = day.stationTime(now) ?: return@firstNotNullOfOrNull null
        if (localNow.toLocalDate() != day.dateValue) return@firstNotNullOfOrNull null
        val following = days.firstOrNull { it.dateValue == localNow.toLocalDate().plusDays(1) }
        when (val prediction = nextTidePrediction(day, localNow, following)) {
            is TidePredictionResult.Available -> (following?.takeIf { it.dateValue == prediction.tide.dateTime?.toLocalDate() } ?: day) to prediction.tide
            TidePredictionResult.PastDay, TidePredictionResult.Unavailable -> null
        }
    }
    val (selectedDay, selectedTide, isNext) = if (knownZoneResult != null) {
        Triple(knownZoneResult.first, knownZoneResult.second, true)
    } else {
        val dated = days.asSequence().flatMap { day ->
            day.tides.asSequence().filter { it.dateTime != null }.map { tide -> day to tide }
        }.firstOrNull()
        if (dated == null) {
            return HomeTideWidgetContent(
                stationName,
                "Saved station - tide unavailable",
                "Tide unavailable",
                "No prediction available",
                "NOAA CO-OPS",
            )
        }
        Triple(dated.first, dated.second, false)
    }
    val date = selectedDay.dateValue
    val dateLabel = date?.format(DATE_FORMAT) ?: selectedTide.dateTime?.toLocalDate()?.format(DATE_FORMAT).orEmpty()
    val tideLabel = if (isNext) {
        "Next ${selectedTide.tideValue.name.lowercase(Locale.US)} tide"
    } else {
        "${selectedTide.tideValue.name.lowercase(Locale.US).replaceFirstChar(Char::uppercase)} tide"
    }
    val whenLabel = "$dateLabel\n${selectedTide.displayTime(settings)} · ${selectedTide.displayHeight(settings)}"
    val status = if (selectedDay.cachedAt != null) "Saved" else "As of"
    val timestamp = (selectedDay.cachedAt ?: now).atZone(java.time.ZoneId.systemDefault()).format(UPDATED_FORMAT)
    val source = selectedDay.tideSource.ifBlank { "NOAA CO-OPS tide prediction" }
    return HomeTideWidgetContent(stationName, "$status $timestamp", tideLabel, whenLabel, source)
}

private fun Weather.matchesStationDate(date: LocalDate): Boolean =
    forecastStart?.toLocalDate() == date && forecastEnd?.offset == forecastStart?.offset

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
private val UPDATED_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)
