package com.jjswigut.eventide.map.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jjswigut.eventide.data.models.SunMoonData
import com.jjswigut.eventide.data.models.Tide
import com.jjswigut.eventide.data.models.TideDay
import com.jjswigut.eventide.data.models.TideValue
import com.jjswigut.eventide.data.models.Weather
import com.jjswigut.eventide.settings.AppSettings
import com.jjswigut.eventide.settings.displayHeight
import com.jjswigut.eventide.settings.displayTemperature
import com.jjswigut.eventide.settings.displayTime
import com.jjswigut.eventide.ui.components.BodyText
import com.jjswigut.eventide.ui.components.EventideMotion
import com.jjswigut.eventide.ui.components.ShimmerLoading
import com.jjswigut.eventide.ui.components.rememberEventideMotionEnabled
import java.time.Instant
import java.time.LocalDateTime

private val Ocean = Color(0xFF062D33)
private val Section = Color(0xFF103F46)
private val White = Color(0xFFFFFFFF)
private val Muted = Color(0xFFB7D4D5)
private val Mint = Color(0xFF70E6CE)
private val Amber = Color(0xFFFFC36A)

@Composable
fun TideCard(
    modifier: Modifier = Modifier.fillMaxWidth(),
    day: TideDay,
    settings: AppSettings,
    followingDay: TideDay?,
    onCompare: (() -> Unit)? = null,
    instant: Instant,
    snapshot: @Composable () -> Unit,
) {
    val now = day.stationTime(instant)
    val today = now?.toLocalDate()
    val prediction = nextTidePrediction(day, now, followingDay)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NextTideSection(
            day = day,
            prediction = prediction,
            today = today,
            settings = settings,
        )
        snapshot()
        TidesSection(day = day, settings = settings, now = now, onCompare = onCompare)
        WeatherSection(day = day, settings = settings)
        day.sunMoonData?.let { SunMoonRow(it, settings) }
    }
}

@Composable
private fun NextTideSection(
    day: TideDay,
    prediction: TidePredictionResult,
    today: java.time.LocalDate?,
    settings: AppSettings,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Section, RoundedCornerShape(8.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(if (today != null && day.dateValue == today) "NEXT TIDE" else "FIRST TIDE OF THE DAY", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        when {
            day.isTidesLoading -> ShimmerLoading(Modifier.fillMaxWidth())
            prediction is TidePredictionResult.Available -> {
                val tide = prediction.tide
                val time = tide.displayTime(settings)
                val level = if (tide.tideValue == TideValue.High) "High" else "Low"
                val label = if (tide.dateTime?.toLocalDate() != day.dateValue) "Tomorrow · " else ""
                Text("$label$level at $time", color = White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(tide.displayHeight(settings), color = Mint, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            }
            prediction is TidePredictionResult.PastDay -> Text(
                "Predictions for this date have passed",
                color = Amber,
                fontSize = 14.sp,
            )
            else -> Text("Tide prediction unavailable", color = Muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun TidesSection(day: TideDay, settings: AppSettings, now: LocalDateTime?, onCompare: (() -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Section, RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionHeading("Tides")
            Spacer(Modifier.weight(1f))
            if (onCompare != null) {
                TextButton(onClick = onCompare) {
                    Text("Compare days", color = Mint, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        when {
            day.isTidesLoading -> ShimmerLoading(Modifier.fillMaxWidth())
            day.tides.isEmpty() -> BodyText(text = "Tides unavailable", color = Muted)
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFE7F3EF), RoundedCornerShape(6.dp))
                        .padding(4.dp),
                ) {
                    TideGraph(
                        now = now,
                        tides = day.tides,
                        settings = settings,
                        sunMoonData = day.sunMoonData,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                day.tides.forEach { TideRow(it, settings) }
            }
        }
    }
}

@Composable
private fun TideRow(tide: Tide, settings: AppSettings) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(tide.tideValue.iconRes),
            contentDescription = if (tide.tideValue == TideValue.High) "High tide" else "Low tide",
            tint = Mint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = if (tide.tideValue == TideValue.High) "High" else "Low",
            modifier = Modifier.weight(1f),
            color = Muted,
            fontSize = 14.sp,
        )
        Text(tide.displayTime(settings), color = White, fontSize = 14.sp)
        Spacer(Modifier.width(16.dp))
        Text(tide.displayHeight(settings), color = Mint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun WeatherSection(day: TideDay, settings: AppSettings) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Section, RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionHeading("Weather")
        when {
            day.isWeatherLoading -> ShimmerLoading(Modifier.fillMaxWidth())
            day.weather == null -> BodyText(text = "Weather unavailable", color = Muted)
            else -> WeatherContent(day.weather, settings)
        }
    }
}

@Composable
private fun WeatherContent(weather: Weather, settings: AppSettings) {
    val bearing = weather.windBearingDegrees
    val motionEnabled = rememberEventideMotionEnabled()
    val arrowRotation = remember { Animatable(bearing ?: 0f) }

    LaunchedEffect(bearing, motionEnabled) {
        if (bearing == null) return@LaunchedEffect
        if (!motionEnabled) {
            arrowRotation.snapTo(bearing)
            return@LaunchedEffect
        }

        val delta = ((bearing - (arrowRotation.value % 360f) + 540f) % 360f) - 180f
        arrowRotation.animateTo(arrowRotation.value + delta, EventideMotion.directSpring)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(weather.getWeatherEmoji(), fontSize = 32.sp)
            Column(modifier = Modifier.weight(1f)) {
                Text(weather.conditions, color = White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("${weather.lowTemp.displayTemperature(settings)} low · ${weather.highTemp.displayTemperature(settings)} high", color = Muted, fontSize = 13.sp)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().background(Ocean, RoundedCornerShape(6.dp)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Wind", color = Mint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(weather.windSpeed, color = White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            weather.windDirectionLabel?.let { direction ->
                Spacer(Modifier.width(8.dp))
                if (bearing != null) {
                    Text(
                        text = "↑",
                        modifier = Modifier.graphicsLayer { rotationZ = arrowRotation.value },
                        color = Mint,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (direction == "Variable") direction else "From $direction",
                    color = White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Text(weather.source, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun SunMoonRow(data: SunMoonData, settings: AppSettings) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Section, RoundedCornerShape(8.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("☀ ${data.sunrise?.displayTime(settings) ?: "--"} / ${data.sunset?.displayTime(settings) ?: "--"}", color = White, fontSize = 13.sp)
        Text("${data.moonPhase.icon} ${data.moonIlluminationPercent}%", color = White, fontSize = 13.sp)
    }
}

@Composable
private fun SectionHeading(label: String) {
    Text(label, color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}
