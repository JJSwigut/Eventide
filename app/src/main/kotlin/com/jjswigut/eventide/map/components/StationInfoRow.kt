package com.jjswigut.eventide.map.components

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jjswigut.eventide.R
import com.jjswigut.eventide.data.models.BuoyConditions
import com.jjswigut.eventide.data.models.MarineConditions
import com.jjswigut.eventide.data.models.MarineObservation
import com.jjswigut.eventide.data.models.Station
import com.jjswigut.eventide.data.models.TideDay
import com.jjswigut.eventide.map.MapAction
import com.jjswigut.eventide.settings.AppSettings
import com.jjswigut.eventide.ui.components.Action
import com.jjswigut.eventide.ui.components.BodyText
import com.jjswigut.eventide.ui.components.EnhancedBodyText
import com.jjswigut.eventide.ui.components.EventideMotion
import com.jjswigut.eventide.ui.components.SectionTitleText
import com.jjswigut.eventide.ui.components.ShimmerLoading
import com.jjswigut.eventide.ui.components.rememberEventideEntranceProgress
import com.jjswigut.eventide.ui.components.rememberEventideMotionEnabled
import com.jjswigut.eventide.ui.theme.PrimaryLight
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private object StationInfoDesign {
    val closeButtonSize = 48.dp
    val closeIconSize = 28.dp
    val closeButtonCornerRadius = 12.dp

    val cardSpacing = 16.dp
    val cardPadding = 16.dp
    val marinePanelCornerRadius = 12.dp
    val marinePanelPadding = 12.dp
    val surface = Color(0xFF062D33)
    val section = Color(0xFF103F46)
    val muted = Color(0xFFB7D4D5)
    val mint = Color(0xFF70E6CE)
}

@Composable
fun StationInfoRow(
    modifier: Modifier = Modifier,
    list: List<TideDay>,
    marineConditions: MarineConditions?,
    isMarineConditionsLoading: Boolean,
    station: Station?,
    isFavorite: Boolean,
    settings: AppSettings,
    actionHandler: (Action) -> Unit,
    onTripPlannerOpened: () -> Unit = {},
    onMarineConditionsVisible: (() -> Unit)? = null,
) {
    BackHandler { actionHandler(MapAction.CloseTides) }
    val instant by produceState(Instant.now()) {
        while (true) {
            value = Instant.now()
            delay(60_000L)
        }
    }
    val density = LocalDensity.current
    val detailScrollState = rememberScrollState()
    var selectedDayIndex by remember(station?.id) { mutableStateOf(0) }
    var planning by remember(station?.id) { mutableStateOf(false) }
    if (planning && list.isNotEmpty()) {
        TripPlanner(
            days = list,
            initialDay = selectedDayIndex,
            settings = settings,
            onSelectDay = { selectedDayIndex = it },
            onDismiss = { planning = false },
        )
    }
    var horizontalDrag by remember { mutableStateOf(0f) }
    val activeDayIndex = selectedDayIndex.coerceIn(0, list.lastIndex.coerceAtLeast(0))

    LaunchedEffect(station?.id) {
        detailScrollState.scrollTo(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StationInfoDesign.surface)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = station?.name ?: "Tide station",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (station != null) {
                FavoriteButton(
                    isFavorite = isFavorite,
                    onClick = { actionHandler(MapAction.ToggleFavorite) },
                )
            }
            CloseButton(
                onClick = { actionHandler(MapAction.CloseTides) },
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(detailScrollState)
                .padding(bottom = 16.dp),
        ) {
            val selectedDay = list.getOrNull(activeDayIndex)
            ActiveWarnings(marineConditions)
            selectedDay?.cachedAt?.let { saved ->
                Text(
                    text = "Saved tide predictions · ${saved.shortUtcLabel()} UTC",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    color = Color(0xFFFFD166),
                    fontSize = 14.sp,
                )
            }
            if (list.size > 1) {
                DaySelector(list, activeDayIndex) { selectedDayIndex = it }
            }
            selectedDay?.let { day ->
                val progress = rememberEventideEntranceProgress(activeDayIndex)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .graphicsLayer {
                            alpha = 0.65f + 0.35f * progress
                            translationY = 8.dp.toPx() * (1f - progress)
                        }
                        .pointerInput(list.size, activeDayIndex) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { _, amount -> horizontalDrag += amount },
                                onDragEnd = {
                                    val threshold = with(density) { 48.dp.toPx() }
                                    if (horizontalDrag < -threshold) selectedDayIndex = (activeDayIndex + 1).coerceAtMost(list.lastIndex)
                                    if (horizontalDrag > threshold) selectedDayIndex = (activeDayIndex - 1).coerceAtLeast(0)
                                    horizontalDrag = 0f
                                },
                                onDragCancel = { horizontalDrag = 0f },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    TideCard(
                        modifier = Modifier.fillMaxWidth(),
                        day = day,
                        followingDay = list.getOrNull(activeDayIndex + 1),
                        onCompare = if (list.size > 1 && !day.isTidesLoading) {
                            (
                                {
                                    planning = true
                                    onTripPlannerOpened()
                                }
                                )
                        } else {
                            null
                        },
                        instant = instant,
                        snapshot = { CurrentBuoySnapshot(marineConditions?.buoy, instant) },
                        settings = settings,
                    )
                }
            }

            MarineSummary(
                now = instant,
                marineConditions = marineConditions,
                isLoading = isMarineConditionsLoading,
                onDataVisible = if (planning) null else onMarineConditionsVisible,
            )

            Spacer(Modifier.height(StationInfoDesign.cardSpacing))
        }
    }
}

@Composable
private fun DaySelector(days: List<TideDay>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (days.isNotEmpty() && state.layoutInfo.visibleItemsInfo.none { it.index == selectedIndex && it.offset >= 0 && it.offset + it.size <= state.layoutInfo.viewportEndOffset }) {
            state.scrollToItem(selectedIndex)
        }
    }
    LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(days) { index, day ->
            val selected = index == selectedIndex
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) StationInfoDesign.mint else StationInfoDesign.section)
                    .selectable(selected = selected, role = Role.Tab) { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = day.dateValue?.format(DateTimeFormatter.ofPattern("EEE", Locale.US)) ?: day.date.take(3),
                    color = if (selected) StationInfoDesign.surface else StationInfoDesign.muted,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    text = day.dateValue?.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)) ?: day.date,
                    color = if (selected) StationInfoDesign.surface else Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ActiveWarnings(conditions: MarineConditions?) {
    val alerts = conditions?.alerts.orEmpty()
    if (alerts.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .background(Color(0xFF493718), RoundedCornerShape(10.dp))
            .padding(12.dp),
    ) {
        alerts.forEach { alert ->
            Text("${alert.event}: ${alert.severity}", color = Color(0xFFFFD166), fontWeight = FontWeight.Bold)
            BodyText(text = alert.headline, color = Color.White)
            BodyText(text = alert.sourceAttribution(), color = StationInfoDesign.muted)
        }
    }
}

@Composable
private fun CurrentBuoySnapshot(buoy: BuoyConditions?, now: Instant) {
    if (buoy == null || (buoy.wind == null && buoy.waveHeight == null && buoy.waterTemperature == null)) return
    val age = buoy.observedAt?.let { Duration.between(it, now) }
    val fresh = age != null && !age.isNegative && age <= BUOY_STALE_AFTER
    val distance = String.format(Locale.US, "%.0f mi", buoy.distanceMiles)
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Buoy observations · $distance", color = StationInfoDesign.muted, fontSize = 14.sp)
        if (fresh) {
            buoy.wind?.let { Text("Wind  $it", color = Color.White, fontWeight = FontWeight.SemiBold) }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                buoy.waveHeight?.let { Text("Waves  $it", color = Color.White, modifier = Modifier.weight(1f)) }
                buoy.waterTemperature?.let { Text("Water  $it", color = Color.White, modifier = Modifier.weight(1f)) }
            }
            Text(buoy.observedAt.marineFreshnessLabel(now, BUOY_STALE_AFTER).orEmpty(), color = StationInfoDesign.muted, fontSize = 12.sp)
        } else {
            Text("No recent readings", color = Color(0xFFFFD166), fontSize = 14.sp)
        }
    }
}

@Composable
private fun MarineSummary(
    now: Instant,
    marineConditions: MarineConditions?,
    isLoading: Boolean,
    onDataVisible: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = StationInfoDesign.cardPadding,
                vertical = StationInfoDesign.cardSpacing,
            )
            .background(
                color = StationInfoDesign.section,
                shape = RoundedCornerShape(StationInfoDesign.marinePanelCornerRadius),
            )
            .border(
                width = 1.dp,
                color = PrimaryLight.copy(alpha = 0.6f),
                shape = RoundedCornerShape(StationInfoDesign.marinePanelCornerRadius),
            )
            .padding(StationInfoDesign.marinePanelPadding),
    ) {
        SectionTitleText(
            text = "Marine conditions",
            color = Color.White,
        )

        when {
            isLoading -> {
                ShimmerLoading(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                )
            }

            marineConditions == null -> {
                BodyText(
                    modifier = Modifier.padding(top = 8.dp),
                    text = "Marine conditions unavailable for this station.",
                    color = Color.White.copy(alpha = 0.82f),
                )
            }

            else -> {
                var visible by remember { mutableStateOf(false) }
                val callback by rememberUpdatedState(onDataVisible)
                val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
                val minVisibleHeight = with(LocalDensity.current) { 24.dp.toPx() }

                LaunchedEffect(visible, lifecycleState, onDataVisible != null) {
                    if (visible && lifecycleState == Lifecycle.State.RESUMED) {
                        callback?.invoke()
                    }
                }

                val dataModifier = if (onDataVisible != null) {
                    // The window bounds are clipped by the scroll viewport, not just the screen.
                    Modifier.onGloballyPositioned { coordinates ->
                        val bounds = coordinates.boundsInWindow()
                        visible = bounds.width > 0f &&
                            bounds.height >= minOf(minVisibleHeight, coordinates.size.height.toFloat())
                    }
                } else {
                    Modifier
                }
                Column(dataModifier) {
                    MarineConditionsContent(marineConditions, now)
                }
            }
        }
    }
}

@Composable
private fun MarineConditionsContent(conditions: MarineConditions, now: Instant) {
    var hasPreviousSection = false

    if (!conditions.hasData) {
        BodyText(
            modifier = Modifier.padding(top = 8.dp),
            text = "No marine observations or alerts are currently available.",
            color = StationInfoDesign.muted,
        )
    }

    conditions.alerts.firstOrNull()?.let { alert ->
        Text(
            modifier = Modifier.padding(top = 8.dp),
            text = "${alert.event}: ${alert.severity}",
            color = Color(0xFFFFD166),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        BodyText(
            text = alert.headline,
            color = Color.White,
            maxLines = 2,
        )
        BodyText(
            text = alert.sourceAttribution(),
            color = Color.White.copy(alpha = 0.72f),
            maxLines = 1,
        )
        hasPreviousSection = true
    }

    conditions.buoy?.let { buoy ->
        MarineSectionDivider(visible = hasPreviousSection)
        MarineBuoySection(buoy = buoy, now = now)
        hasPreviousSection = true
    }

    conditions.observations.take(4).forEach { observation ->
        MarineSectionDivider(visible = hasPreviousSection)
        MarineObservationSection(observation = observation, now = now)
        hasPreviousSection = true
    }

    if (conditions.alerts.size > 1) {
        MarineSectionDivider(visible = hasPreviousSection)
        BodyText(
            text = "${conditions.alerts.size} active marine alerts",
            color = Color.White.copy(alpha = 0.82f),
        )
    }
}

@Composable
private fun MarineBuoySection(buoy: BuoyConditions, now: Instant) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            EnhancedBodyText(
                text = "Nearby buoy ${buoy.stationId}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
            BodyText(
                text = buoy.stationName,
                color = Color.White.copy(alpha = 0.76f),
                maxLines = 2,
            )
        }
        EnhancedBodyText(
            modifier = Modifier.padding(start = 12.dp),
            text = "${String.format(Locale.US, "%.0f", buoy.distanceMiles)} mi",
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
    }

    listOfNotNull(
        buoy.wind?.let { "Wind" to it },
        buoy.waveHeight?.let { "Waves" to it },
        buoy.wavePeriod?.let { "Period" to it },
        buoy.waterTemperature?.let { "Water" to it },
        buoy.pressure?.let { "Pressure" to it },
    ).forEach { (label, value) ->
        MarineDataRow(label = label, value = value)
    }

    MarineMetadata(
        source = buoy.source,
        freshness = buoy.observedAt.marineFreshnessLabel(now, BUOY_STALE_AFTER),
    )
}

@Composable
private fun MarineObservationSection(observation: MarineObservation, now: Instant) {
    MarineDataRow(label = observation.label, value = observation.value)
    MarineMetadata(
        source = observation.source,
        freshness = observation.observedAt.marineFreshnessLabel(now, OBSERVATION_STALE_AFTER),
    )
}

@Composable
private fun MarineDataRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BodyText(
            modifier = Modifier.weight(1f),
            text = label,
            color = Color.White.copy(alpha = 0.78f),
        )
        EnhancedBodyText(
            modifier = Modifier.padding(start = 12.dp),
            text = value,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun MarineMetadata(source: String, freshness: String?) {
    BodyText(
        modifier = Modifier.padding(top = 2.dp),
        text = listOfNotNull(source, freshness).joinToString(" - "),
        color = Color.White.copy(alpha = 0.64f),
        maxLines = 1,
    )
}

@Composable
private fun MarineSectionDivider(visible: Boolean) {
    if (!visible) return
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 8.dp),
        color = PrimaryLight.copy(alpha = 0.32f),
    )
}

private fun com.jjswigut.eventide.data.models.MarineAlert.sourceAttribution(): String {
    val timing = listOfNotNull(
        effectiveAt?.let { "from ${it.shortUtcLabel()}" },
        expiresAt?.let { "until ${it.shortUtcLabel()}" },
    ).joinToString(" ")
    return listOf(source, timing.takeIf { it.isNotBlank() }).joinToString(" - ")
}

internal fun Instant?.marineFreshnessLabel(now: Instant, staleAfter: Duration): String? {
    val observedAt = this ?: return null
    val age = Duration.between(observedAt, now).coerceAtLeast(Duration.ZERO)
    val ageLabel = when {
        age.toMinutes() < 1 -> "Updated now"
        age.toMinutes() < 60 -> "Updated ${age.toMinutes()}m ago"
        age.toHours() < 24 -> "Updated ${age.toHours()}h ago"
        else -> "Updated ${age.toDays()}d ago"
    }
    return if (age > staleAfter) "$ageLabel - Stale" else ageLabel
}

private fun Instant.shortUtcLabel(): String {
    return utcFormatter.format(this)
}

private val utcFormatter: DateTimeFormatter = DateTimeFormatter
    .ofPattern("MMM d HH:mm", Locale.US)
    .withZone(ZoneOffset.UTC)

private val OBSERVATION_STALE_AFTER: Duration = Duration.ofHours(6)
private val BUOY_STALE_AFTER: Duration = Duration.ofHours(3)

@Composable
private fun FavoriteButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
) {
    val motionEnabled = rememberEventideMotionEnabled()
    val pulseScale = remember { Animatable(1f) }
    var hasObservedState by remember { mutableStateOf(false) }

    LaunchedEffect(isFavorite, motionEnabled) {
        if (!hasObservedState) {
            hasObservedState = true
            pulseScale.snapTo(1f)
            return@LaunchedEffect
        }

        if (!motionEnabled) {
            pulseScale.snapTo(1f)
            return@LaunchedEffect
        }

        pulseScale.snapTo(0.94f)
        pulseScale.animateTo(1.12f, EventideMotion.confirmationSpring)
        pulseScale.animateTo(1f, EventideMotion.directSpring)
    }

    HeaderButton(
        modifier = Modifier.graphicsLayer {
            scaleX = pulseScale.value
            scaleY = pulseScale.value
        },
        iconRes = if (isFavorite) R.drawable.star_filled else R.drawable.star_outline,
        contentDescription = if (isFavorite) "Remove favorite" else "Save favorite",
        hapticFeedback = true,
        onClick = onClick,
    )
}

@Composable
private fun CloseButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    HeaderButton(
        modifier = modifier,
        iconRes = R.drawable.close_icon,
        contentDescription = "Close",
        onClick = onClick,
    )
}

@Composable
private fun HeaderButton(
    modifier: Modifier = Modifier,
    iconRes: Int,
    contentDescription: String,
    hapticFeedback: Boolean = false,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(StationInfoDesign.closeButtonSize)
            .clip(shape = RoundedCornerShape(StationInfoDesign.closeButtonCornerRadius))
            .clickable(role = Role.Button) {
                if (hapticFeedback) {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                }
                onClick()
            },
    ) {
        Icon(
            tint = if (iconRes == R.drawable.star_filled) StationInfoDesign.mint else Color.White,
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            modifier = Modifier.size(StationInfoDesign.closeIconSize),
        )
    }
}
