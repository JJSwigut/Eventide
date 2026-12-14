package com.jjswigut.eventide.map.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jjswigut.eventide.data.models.TideDay
import com.jjswigut.eventide.data.models.TideValue
import com.jjswigut.eventide.settings.AppSettings
import com.jjswigut.eventide.settings.TimeFormat
import com.jjswigut.eventide.settings.displayHeight
import com.jjswigut.eventide.settings.displayTemperature
import com.jjswigut.eventide.settings.displayTime
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PlannerOcean = Color(0xFF062D33)
private val PlannerWhite = Color(0xFFFFFFFF)
private val PlannerMuted = Color(0xFFB7D4D5)
private val PlannerMint = Color(0xFF70E6CE)
private val PlannerAmber = Color(0xFFFFC36A)

@Composable
internal fun TripPlanner(
    days: List<TideDay>,
    initialDay: Int,
    settings: AppSettings,
    onSelectDay: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = PlannerOcean,
            shape = RoundedCornerShape(0.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(top = 12.dp, bottom = 64.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Trip planner",
                        modifier = Modifier.weight(1f),
                        color = PlannerWhite,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = PlannerMint, fontSize = 16.sp)
                    }
                }
                Divider(color = PlannerMuted.copy(alpha = 0.35f))
                if (days.isEmpty()) {
                    Text(
                        text = "No forecast days available",
                        modifier = Modifier.padding(20.dp),
                        color = PlannerMuted,
                        fontSize = 16.sp,
                    )
                } else {
                    val pager = rememberPagerState(initialPage = initialDay.coerceIn(days.indices)) { days.size }
                    val selected = pager.settledPage.coerceIn(days.indices)
                    TextButton(
                        onClick = {
                            onSelectDay(selected)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Select ${plannerDate(days[selected])}", color = PlannerAmber, fontSize = 16.sp)
                    }
                    HorizontalPager(
                        state = pager,
                        pageSize = PageSize.Fixed(264.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds(),
                    ) { index ->
                        Row {
                            val day = days[index]
                            PlannerDay(
                                day = day,
                                index = index,
                                settings = settings,
                                onClick = {
                                    onSelectDay(index)
                                    onDismiss()
                                },
                            )
                            if (index != days.lastIndex) {
                                Divider(
                                    modifier = Modifier.width(1.dp).fillMaxHeight(),
                                    color = PlannerMuted.copy(alpha = 0.28f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlannerDay(day: TideDay, index: Int, settings: AppSettings, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(263.dp)
            .verticalScroll(rememberScrollState())
            .clickable(role = Role.Button, onClickLabel = "Select ${plannerDate(day)}", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = plannerDate(day),
            color = PlannerWhite,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Text("DAY ${index + 1}", color = PlannerMint, fontSize = 12.sp, fontWeight = FontWeight.Bold)

        PlannerSectionHeading("Tides")
        day.cachedAt?.let { cachedAt ->
            Text(
                text = "Saved prediction · ${plannerCacheTime(cachedAt, settings)}",
                color = PlannerAmber,
                fontSize = 12.sp,
            )
        }
        when {
            day.isTidesLoading -> PlannerLoading("Loading tide predictions")
            day.tides.isEmpty() -> Text("Tides unavailable", color = PlannerMuted, fontSize = 15.sp)
            else -> day.tides.forEach { tide ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (tide.tideValue == TideValue.High) "High" else "Low",
                        modifier = Modifier.weight(1f),
                        color = PlannerMuted,
                        fontSize = 15.sp,
                    )
                    Text(tide.displayTime(settings), color = PlannerWhite, fontSize = 15.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(tide.displayHeight(settings), color = PlannerMint, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        PlannerSectionHeading("Daylight")
        val sun = day.sunMoonData
        if (sun == null) {
            Text("Daylight unavailable", color = PlannerMuted, fontSize = 15.sp)
        } else {
            Text("Sunrise  ${sun.sunrise?.displayTime(settings) ?: "Unavailable"}", color = PlannerWhite, fontSize = 15.sp)
            Text("Sunset   ${sun.sunset?.displayTime(settings) ?: "Unavailable"}", color = PlannerWhite, fontSize = 15.sp)
        }

        PlannerSectionHeading("Forecast")
        when {
            day.isWeatherLoading -> PlannerLoading("Loading forecast")
            day.weather == null -> Text("Forecast unavailable", color = PlannerMuted, fontSize = 15.sp)
            else -> {
                val weather = day.weather
                Text(weather.getWeatherEmoji(), fontSize = 24.sp)
                Text(weather.conditions, color = PlannerWhite, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "${weather.lowTemp.displayTemperature(settings)} low · ${weather.highTemp.displayTemperature(settings)} high (${settings.tempUnit.label})",
                    color = PlannerMuted,
                    fontSize = 15.sp,
                )
                Text("Wind  ${weather.windSpeed}", color = PlannerWhite, fontSize = 15.sp)
                weather.windDirectionLabel?.let { direction ->
                    Text(plannerWindDirection(direction), color = PlannerMuted, fontSize = 15.sp)
                }
                Text(weather.source, color = PlannerMuted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PlannerSectionHeading(text: String) {
    Text(text, color = PlannerMint, fontSize = 16.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun PlannerLoading(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CircularProgressIndicator(color = PlannerMint, strokeWidth = 2.dp, modifier = Modifier.width(18.dp).height(18.dp))
        Text(label, color = PlannerMuted, fontSize = 15.sp)
    }
}

internal fun plannerDate(day: TideDay): String = day.dateValue?.format(
    DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US),
) ?: day.date

internal fun plannerWindDirection(direction: String): String =
    if (direction == "Variable") direction else "From $direction"

private fun plannerCacheTime(instant: Instant, settings: AppSettings): String {
    val pattern = if (settings.timeFormat == TimeFormat.TwelveHour) {
        "MMM d, h:mma"
    } else {
        "MMM d, HH:mm"
    }
    return instant.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern, Locale.US))
}
