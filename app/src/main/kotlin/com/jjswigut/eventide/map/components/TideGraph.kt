package com.jjswigut.eventide.map.components

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jjswigut.eventide.R
import com.jjswigut.eventide.data.models.SunMoonData
import com.jjswigut.eventide.data.models.Tide
import com.jjswigut.eventide.data.models.TideValue
import com.jjswigut.eventide.settings.AppSettings
import com.jjswigut.eventide.settings.TideUnit
import com.jjswigut.eventide.settings.displayHeight
import com.jjswigut.eventide.settings.displayTime
import com.jjswigut.eventide.ui.components.EventideMotion
import com.jjswigut.eventide.ui.components.rememberEventideMotionEnabled
import com.jjswigut.eventide.ui.theme.BackgroundDark
import com.jjswigut.eventide.ui.theme.Primary
import com.jjswigut.eventide.ui.theme.PrimaryDark
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun TideGraph(
    tides: List<Tide>,
    settings: AppSettings,
    now: LocalDateTime?,
    modifier: Modifier = Modifier,
    sunMoonData: SunMoonData? = null,
) {
    val points = remember(tides, settings) {
        tides.mapNotNull { tide ->
            val dateTime = tide.dateTime
            val heightFeet = tide.heightFeet
            if (dateTime == null || heightFeet == null) {
                null
            } else {
                TideGraphPoint(
                    dateTime = dateTime,
                    heightFeet = heightFeet,
                    tideValue = tide.tideValue,
                    timeLabel = tide.displayTime(settings),
                    heightLabel = tide.displayHeight(settings),
                )
            }
        }.sortedBy { it.dateTime }
    }
    if (points.size < MIN_POINT_COUNT || points.first().dateTime >= points.last().dateTime) return
    val motionEnabled = rememberEventideMotionEnabled()
    val revealProgress = remember { Animatable(if (motionEnabled) 0f else 1f) }
    val dayKey = points.first().dateTime.toLocalDate()
    var selectedTime by remember(dayKey) { mutableStateOf<LocalDateTime?>(null) }
    val haptics = LocalHapticFeedback.current
    val hapticExtremes = remember(dayKey) { mutableSetOf<LocalDateTime>() }
    val minTime = points.first().dateTime
    val maxTime = points.last().dateTime
    val current = now?.takeIf { it in minTime..maxTime }

    fun selectAtX(x: Float, width: Float, left: Float) {
        if (width <= 0f) return
        val fraction = ((x - left) / width).coerceIn(0f, 1f)
        val chosen = timeAtFraction(minTime, maxTime, fraction)
        selectedTime = chosen
        val nearestExtreme = points.minByOrNull { point ->
            kotlin.math.abs(Duration.between(chosen, point.dateTime).seconds)
        }
        if (nearestExtreme != null &&
            Duration.between(chosen, nearestExtreme.dateTime).abs() <= Duration.ofMinutes(18) &&
            hapticExtremes.add(nearestExtreme.dateTime)
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val graphInput = Modifier.pointerInput(points, dayKey) {
        awaitEachGesture {
            val down = awaitFirstDown()
            hapticExtremes.clear()
            var draggingHorizontally = false
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    ?: return@awaitEachGesture
                if (change.changedToUpIgnoreConsumed()) {
                    if (!draggingHorizontally && !change.isConsumed) {
                        selectAtX(down.position.x, size.width - 44.dp.toPx(), 32.dp.toPx())
                    }
                    break
                }
                if (change.isConsumed) break
                val delta = change.position - down.position
                if (!draggingHorizontally &&
                    kotlin.math.abs(delta.x) > viewConfiguration.touchSlop &&
                    kotlin.math.abs(delta.x) > kotlin.math.abs(delta.y)
                ) {
                    draggingHorizontally = true
                }
                if (draggingHorizontally) {
                    change.consume()
                    selectAtX(change.position.x, size.width - 44.dp.toPx(), 32.dp.toPx())
                } else if (kotlin.math.abs(delta.y) > viewConfiguration.touchSlop) {
                    break
                }
            }
        }
    }.semantics {
        val selected = selectedTime ?: current ?: minTime
        contentDescription = "Tide graph"
        stateDescription = "${selected.toLocalTime().displayTime(settings)}, estimated ${formatHeight(interpolateHeight(points, selected), settings)}"
        progressBarRangeInfo = ProgressBarRangeInfo(fractionForTime(minTime, maxTime, selected), 0f..1f)
        setProgress { requested ->
            selectedTime = timeAtFraction(minTime, maxTime, requested)
            true
        }
    }

    LaunchedEffect(points, motionEnabled) {
        if (!motionEnabled) {
            revealProgress.snapTo(1f)
            return@LaunchedEffect
        }

        revealProgress.snapTo(0f)
        revealProgress.animateTo(1f, EventideMotion.entranceSpring)
    }

    Column(modifier = modifier) {
        val readout = selectedTime ?: current
        if (readout != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val label = if (selectedTime == null) "Now" else readout.toLocalTime().displayTime(settings)
                val height = formatHeight(interpolateHeight(points, readout), settings)
                Text(
                    text = "$label  ·  Est. $height",
                    color = BackgroundDark,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (selectedTime != null) {
                    IconButton(onClick = { selectedTime = null }) {
                        Icon(painterResource(R.drawable.close_icon), "Clear selection", tint = BackgroundDark)
                    }
                } else {
                    Spacer(Modifier.height(48.dp))
                }
            }
        } else {
            Spacer(Modifier.height(48.dp))
        }
        Canvas(modifier = Modifier.height(158.dp).then(graphInput).fillMaxSize()) {
            if (points.size < MIN_POINT_COUNT) return@Canvas

            val reveal = revealProgress.value.coerceIn(0f, 1f)
            val leftPadding = 32.dp.toPx()
            val rightPadding = 12.dp.toPx()
            val topPadding = 36.dp.toPx()
            val bottomPadding = 40.dp.toPx()
            val graphWidth = size.width - leftPadding - rightPadding
            val graphHeight = size.height - topPadding - bottomPadding
            if (graphWidth <= 0f || graphHeight <= 0f) return@Canvas

            val minHeight = points.minOf { it.heightFeet }
            val maxHeight = points.maxOf { it.heightFeet }
            val heightPadding = max(MIN_HEIGHT_PADDING, (maxHeight - minHeight) * HEIGHT_PADDING_RATIO)
            val chartMinHeight = minHeight - heightPadding
            val chartMaxHeight = maxHeight + heightPadding
            val totalMinutes = max(1L, Duration.between(minTime, maxTime).toMinutes()).toDouble()

            fun xFor(dateTime: LocalDateTime): Float {
                val minutes = Duration.between(minTime, dateTime).toMinutes().toDouble()
                return leftPadding + (minutes / totalMinutes * graphWidth).toFloat()
            }

            fun yFor(heightFeet: Double): Float {
                val ratio = (heightFeet - chartMinHeight) / (chartMaxHeight - chartMinHeight)
                return topPadding + ((1.0 - ratio) * graphHeight).toFloat()
            }

            sunMoonData?.let { sun ->
                daylightRanges(minTime, maxTime, sun.sunrise, sun.sunset).forEach { range ->
                    drawRect(
                        color = Color(0xFFFFD166).copy(alpha = DAYLIGHT_ALPHA),
                        topLeft = Offset(xFor(range.first), topPadding),
                        size = androidx.compose.ui.geometry.Size(
                            (xFor(range.second) - xFor(range.first)).coerceAtLeast(0f),
                            graphHeight,
                        ),
                    )
                }
            }

            drawLine(
                color = BackgroundDark.copy(alpha = AXIS_ALPHA),
                start = Offset(leftPadding, topPadding),
                end = Offset(leftPadding, topPadding + graphHeight),
                strokeWidth = AXIS_WIDTH,
            )
            drawLine(
                color = BackgroundDark.copy(alpha = AXIS_ALPHA),
                start = Offset(leftPadding, topPadding + graphHeight),
                end = Offset(leftPadding + graphWidth, topPadding + graphHeight),
                strokeWidth = AXIS_WIDTH,
            )

            val curvePath = Path()
            val samples = buildCurveSamples(points)
            val visibleSamples = samples.take(visibleTideSampleCount(samples.size, reveal))
            val baselineY = topPadding + graphHeight
            val waterPath = Path()

            visibleSamples.firstOrNull()?.let { firstSample ->
                val firstPoint = Offset(xFor(firstSample.dateTime), yFor(firstSample.heightFeet))
                waterPath.moveTo(firstPoint.x, baselineY)
                waterPath.lineTo(firstPoint.x, firstPoint.y)
            }

            visibleSamples.forEachIndexed { index, sample ->
                val point = Offset(xFor(sample.dateTime), yFor(sample.heightFeet))
                if (index == 0) {
                    curvePath.moveTo(point.x, point.y)
                } else {
                    curvePath.lineTo(point.x, point.y)
                }
                if (index > 0) {
                    waterPath.lineTo(point.x, point.y)
                }
            }
            visibleSamples.lastOrNull()?.let { lastSample ->
                waterPath.lineTo(xFor(lastSample.dateTime), baselineY)
                waterPath.close()
                drawPath(
                    path = waterPath,
                    color = PrimaryDark.copy(alpha = WATER_FILL_ALPHA * reveal),
                )
            }
            if (visibleSamples.size >= MIN_POINT_COUNT) {
                drawPath(
                    path = curvePath,
                    color = PrimaryDark,
                    style = Stroke(width = CURVE_WIDTH, cap = StrokeCap.Round),
                )
            }

            val visibleEndX = visibleSamples.lastOrNull()?.let { xFor(it.dateTime) } ?: leftPadding
            val labelAlpha = ((reveal - LABEL_REVEAL_START) / (1f - LABEL_REVEAL_START)).coerceIn(0f, 1f)
            points.forEachIndexed { index, point ->
                val center = Offset(xFor(point.dateTime), yFor(point.heightFeet))
                if (center.x <= visibleEndX + POINT_VISIBILITY_PADDING && labelAlpha > 0f) {
                    val pointColor = if (point.tideValue == TideValue.High) Primary else BackgroundDark
                    drawCircle(
                        color = pointColor.copy(alpha = labelAlpha),
                        radius = EXTREME_RADIUS,
                        center = center,
                    )
                    drawLabel(
                        text = "${point.timeLabel}\n${point.heightLabel}",
                        x = center.x,
                        y = tideLabelFirstBaseline(
                            isHigh = point.tideValue == TideValue.High,
                            graphTop = topPadding,
                            graphBottom = baselineY,
                            scale = density / 2f,
                        ),
                        color = BackgroundDark.copy(alpha = labelAlpha),
                        textAlign = when (index) {
                            0 -> Paint.Align.LEFT
                            points.lastIndex -> Paint.Align.RIGHT
                            else -> Paint.Align.CENTER
                        },
                    )
                }
            }

            readout?.let { selected ->
                val clamped = selected.coerceIn(minTime, maxTime)
                val selectedHeight = interpolateHeight(points, clamped)
                val selectedX = xFor(clamped)
                val selectedY = yFor(selectedHeight)
                drawLine(
                    color = Primary,
                    start = Offset(selectedX, topPadding),
                    end = Offset(selectedX, topPadding + graphHeight),
                    strokeWidth = SCRUBBER_LINE_WIDTH,
                )
                drawCircle(Primary, SCRUBBER_RADIUS, Offset(selectedX, selectedY))
            }
        }
    }
}

private fun buildCurveSamples(points: List<TideGraphPoint>): List<TideGraphPoint> {
    return points.zipWithNext().flatMap { (start, end) ->
        (0..SAMPLES_PER_SEGMENT).map { sampleIndex ->
            val fraction = sampleIndex.toDouble() / SAMPLES_PER_SEGMENT
            val segmentDuration = Duration.between(start.dateTime, end.dateTime)
            val sampleTime = start.dateTime.plusSeconds((segmentDuration.seconds * fraction).toLong())
            start.copy(
                dateTime = sampleTime,
                heightFeet = interpolateHeight(start.heightFeet, end.heightFeet, fraction),
            )
        }
    }.distinctBy { it.dateTime }
}

internal fun visibleTideSampleCount(totalSamples: Int, progress: Float): Int {
    if (totalSamples <= 0) return 0
    if (totalSamples == 1) return 1

    val clampedProgress = progress.coerceIn(0f, 1f)
    if (clampedProgress >= 1f) return totalSamples

    val revealedSamples = 2 + ((totalSamples - 2) * clampedProgress).roundToInt()
    return revealedSamples.coerceIn(2, totalSamples)
}

internal fun tideLabelFirstBaseline(
    isHigh: Boolean,
    graphTop: Float,
    graphBottom: Float,
    scale: Float = 1f,
): Float {
    return if (isHigh) {
        graphTop - (EXTREME_LABEL_GAP + LABEL_LINE_HEIGHT) * scale
    } else {
        graphBottom + (EXTREME_LABEL_GAP + LABEL_TEXT_SIZE) * scale
    }
}

internal fun timeAtFraction(start: LocalDateTime, end: LocalDateTime, fraction: Float): LocalDateTime {
    val seconds = Duration.between(start, end).seconds
    return start.plusSeconds((seconds * fraction.coerceIn(0f, 1f)).toLong())
}

internal fun fractionForTime(start: LocalDateTime, end: LocalDateTime, time: LocalDateTime): Float {
    val seconds = Duration.between(start, end).seconds
    if (seconds <= 0L) return 0f
    return (Duration.between(start, time).seconds.toDouble() / seconds).toFloat().coerceIn(0f, 1f)
}

internal fun daylightRanges(
    start: LocalDateTime,
    end: LocalDateTime,
    sunrise: LocalTime?,
    sunset: LocalTime?,
): List<Pair<LocalDateTime, LocalDateTime>> {
    if (sunrise == null || sunset == null || sunset <= sunrise) return emptyList()
    val daylightStart = start.toLocalDate().atTime(sunrise).coerceAtLeast(start)
    val daylightEnd = start.toLocalDate().atTime(sunset).coerceAtMost(end)
    return if (daylightStart < daylightEnd) listOf(daylightStart to daylightEnd) else emptyList()
}

private fun formatHeight(heightFeet: Double, settings: AppSettings): String = when (settings.tideUnit) {
    TideUnit.Feet -> String.format(Locale.US, "%.2fft", heightFeet)
    TideUnit.Meters -> String.format(Locale.US, "%.2fm", heightFeet / METERS_TO_FEET)
}

private fun interpolateHeight(points: List<TideGraphPoint>, dateTime: LocalDateTime): Double {
    val segment = points.zipWithNext().firstOrNull { (start, end) ->
        !dateTime.isBefore(start.dateTime) && !dateTime.isAfter(end.dateTime)
    } ?: return points.first().heightFeet

    val (start, end) = segment
    val segmentMinutes = max(1L, Duration.between(start.dateTime, end.dateTime).toMinutes()).toDouble()
    val elapsedMinutes = Duration.between(start.dateTime, dateTime).toMinutes().toDouble()
    val fraction = (elapsedMinutes / segmentMinutes).coerceIn(0.0, 1.0)
    return interpolateHeight(start.heightFeet, end.heightFeet, fraction)
}

private fun interpolateHeight(
    startHeight: Double,
    endHeight: Double,
    fraction: Double,
): Double {
    return startHeight + (endHeight - startHeight) * (1 - cos(PI * fraction)) / 2
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLabel(
    text: String,
    x: Float,
    y: Float,
    color: Color,
    textAlign: Paint.Align,
) {
    val paint = Paint().apply {
        isAntiAlias = true
        textSize = 12.dp.toPx()
        this.color = color.toArgb()
        this.textAlign = textAlign
    }
    val lines = text.split('\n')
    lines.forEachIndexed { index, line ->
        drawContext.canvas.nativeCanvas.drawText(
            line,
            x,
            y + index * 12.dp.toPx(),
            paint,
        )
    }
}

private fun Color.toArgb(): Int {
    return android.graphics.Color.argb(
        (alpha * COLOR_COMPONENT_MAX).toInt(),
        (red * COLOR_COMPONENT_MAX).toInt(),
        (green * COLOR_COMPONENT_MAX).toInt(),
        (blue * COLOR_COMPONENT_MAX).toInt(),
    )
}

private data class TideGraphPoint(
    val dateTime: LocalDateTime,
    val heightFeet: Double,
    val tideValue: TideValue,
    val timeLabel: String,
    val heightLabel: String,
)

private const val MIN_POINT_COUNT = 2
private const val SAMPLES_PER_SEGMENT = 18
private const val HEIGHT_PADDING_RATIO = 0.15
private const val MIN_HEIGHT_PADDING = 0.4
private const val AXIS_ALPHA = 0.24f
private const val AXIS_WIDTH = 2f
private const val CURVE_WIDTH = 5f
private const val EXTREME_RADIUS = 5.5f
private const val EXTREME_LABEL_GAP = 10f
private const val LABEL_TEXT_SIZE = 24f
private const val LABEL_LINE_HEIGHT = 24f
private const val LABEL_REVEAL_START = 0.68f
private const val WATER_FILL_ALPHA = 0.16f
private const val POINT_VISIBILITY_PADDING = 1f
private const val DAYLIGHT_ALPHA = 0.32f
private const val SCRUBBER_LINE_WIDTH = 4f
private const val SCRUBBER_RADIUS = 11f
private const val METERS_TO_FEET = 3.28084
private const val COLOR_COMPONENT_MAX = 255
