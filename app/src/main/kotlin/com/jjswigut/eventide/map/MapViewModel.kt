package com.jjswigut.eventide.map

import android.annotation.SuppressLint
import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.CameraPositionState
import com.jjswigut.eventide.R
import com.jjswigut.eventide.alerts.TideAlertScheduler
import com.jjswigut.eventide.analytics.AppEvent
import com.jjswigut.eventide.analytics.EventideAnalytics
import com.jjswigut.eventide.data.models.MarineConditions
import com.jjswigut.eventide.data.models.Station
import com.jjswigut.eventide.data.models.TideAlertFilter
import com.jjswigut.eventide.data.models.TideAlertPreference
import com.jjswigut.eventide.data.models.TideDay
import com.jjswigut.eventide.data.models.Weather
import com.jjswigut.eventide.dispatchers.Dispatcher
import com.jjswigut.eventide.map.MapAction.ClearHomeStation
import com.jjswigut.eventide.map.MapAction.CloseClicked
import com.jjswigut.eventide.map.MapAction.CloseFavorites
import com.jjswigut.eventide.map.MapAction.CloseSettings
import com.jjswigut.eventide.map.MapAction.CloseTides
import com.jjswigut.eventide.map.MapAction.GetTidesForStation
import com.jjswigut.eventide.map.MapAction.GetUserLocation
import com.jjswigut.eventide.map.MapAction.HandleMapMotion
import com.jjswigut.eventide.map.MapAction.Initialize
import com.jjswigut.eventide.map.MapAction.MapLoaded
import com.jjswigut.eventide.map.MapAction.MenuClicked
import com.jjswigut.eventide.map.MapAction.NavigateToNearestStation
import com.jjswigut.eventide.map.MapAction.OpenFavorite
import com.jjswigut.eventide.map.MapAction.OpenFavorites
import com.jjswigut.eventide.map.MapAction.OpenSettings
import com.jjswigut.eventide.map.MapAction.OpenStation
import com.jjswigut.eventide.map.MapAction.SetAnalyticsEnabled
import com.jjswigut.eventide.map.MapAction.SetHomeStation
import com.jjswigut.eventide.map.MapAction.SetTempUnit
import com.jjswigut.eventide.map.MapAction.SetTideAlertFilter
import com.jjswigut.eventide.map.MapAction.SetTideAlertLeadTime
import com.jjswigut.eventide.map.MapAction.SetTideUnit
import com.jjswigut.eventide.map.MapAction.SetTimeFormat
import com.jjswigut.eventide.map.MapAction.ToggleFavorite
import com.jjswigut.eventide.map.MapAction.ToggleRadarOverlay
import com.jjswigut.eventide.map.MapAction.ToggleSatelliteOverlay
import com.jjswigut.eventide.map.MapAction.ToggleTideAlert
import com.jjswigut.eventide.map.MapAction.ToggleWeatherOverlay
import com.jjswigut.eventide.map.models.StationClusterItem
import com.jjswigut.eventide.network.utils.process
import com.jjswigut.eventide.repository.FavoritesRepository
import com.jjswigut.eventide.repository.NoaaRepository
import com.jjswigut.eventide.repository.TideAlertRepository
import com.jjswigut.eventide.settings.AppSettings
import com.jjswigut.eventide.settings.SettingsRepository
import com.jjswigut.eventide.settings.TempUnit
import com.jjswigut.eventide.settings.TideUnit
import com.jjswigut.eventide.settings.TimeFormat
import com.jjswigut.eventide.ui.components.Action
import com.jjswigut.eventide.ui.components.MenuItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val listOfButtons = persistentListOf(
    MenuItem(
        text = "Settings",
        iconRes = R.drawable.settings_icon,
        action = OpenSettings,
    ),
    MenuItem(
        text = "Favorites",
        iconRes = R.drawable.star_filled,
        action = OpenFavorites,
    ),
    MenuItem(
        text = "Radar",
        iconRes = R.drawable.radar_overlay,
        action = ToggleRadarOverlay,
    ),
    MenuItem(
        text = "Weather",
        iconRes = R.drawable.weather_overlay,
        action = ToggleWeatherOverlay,
    ),
    MenuItem(
        text = "Clouds",
        iconRes = R.drawable.cloud_overlay,
        action = ToggleSatelliteOverlay,
    ),
)

private val mainButton = MenuItem(
    "",
    R.drawable.menu_icon,
    MenuClicked,
)

class MapViewModel(
    private val noaaRepository: NoaaRepository,
    private val favoritesRepository: FavoritesRepository,
    private val tideAlertRepository: TideAlertRepository,
    private val tideAlertScheduler: TideAlertScheduler,
    private val settingsRepository: SettingsRepository,
    private val dispatcher: Dispatcher,
    private val locationClient: FusedLocationProviderClient,
    private val analytics: EventideAnalytics,
) : ViewModel() {

    private var getStationsJob: Job? = null
    private var favoritesJob: Job? = null
    private var tideAlertsJob: Job? = null
    private var settingsJob: Job? = null
    private var allStations: List<StationClusterItem> = emptyList()
    private var isInitialLoad = true
    private var lastBounds: LatLngBounds? = null
    private var mapMotionDebounceJob: Job? = null
    private var stationDetailJob: Job? = null
    private var stationDetailRequestId = 0L
    private var activeStationDetailId: String? = null

    // Debounce delay for map motion to reduce excessive station fetches
    private val MAP_MOTION_DEBOUNCE_MS = 200L

    val cameraState = CameraPositionState(
        CameraPosition(
            StartLocation,
            11f,
            0f,
            0f,
        ),
    )

    fun handleAction(action: Action) {
        viewModelScope.launch(dispatcher.io) {
            when (action) {
                is Initialize -> {
                    observeFavorites()
                    observeTideAlerts()
                    observeSettings()
                    initialize(action.hasLocationPermission)
                }
                is MapLoaded -> {
                    onMapLoaded()
                }
                is GetUserLocation -> {
                    getUserLocation()
                }
                is GetTidesForStation -> {
                    getTidesForStation(action.stationId, userInitiated = true)
                }
                is HandleMapMotion -> {
                    handleMapMotion(action.isMoving, action.bounds)
                }
                is CloseTides -> {
                    closeStationDetails()
                }
                is NavigateToNearestStation -> {
                    navigateToNearestStation()
                }
                is OpenStation -> {
                    openStation(action.stationId)
                }
                is ToggleFavorite -> {
                    toggleFavorite()
                }
                is ToggleTideAlert -> {
                    toggleTideAlert(action.stationId)
                }
                is SetTideAlertLeadTime -> {
                    setTideAlertLeadTime(action.stationId, action.leadTimeMinutes)
                }
                is SetTideAlertFilter -> {
                    setTideAlertFilter(action.stationId, action.tideAlertFilter)
                }
                is SetTideUnit -> {
                    settingsRepository.setTideUnit(action.tideUnit)
                }
                is SetTempUnit -> {
                    settingsRepository.setTempUnit(action.tempUnit)
                }
                is SetTimeFormat -> {
                    settingsRepository.setTimeFormat(action.timeFormat)
                }
                is SetAnalyticsEnabled -> {
                    settingsRepository.setAnalyticsEnabled(action.enabled)
                }
                is SetHomeStation -> {
                    settingsRepository.setHomeStationId(action.stationId)
                }
                is ClearHomeStation -> {
                    settingsRepository.setHomeStationId(null)
                }
                is OpenFavorites -> {
                    updateViewState {
                        copy(
                            showFavorites = true,
                            showSettings = false,
                            menuState = menuState.copy(expanded = false),
                        )
                    }
                }
                is OpenSettings -> {
                    updateViewState {
                        copy(
                            showSettings = true,
                            showFavorites = false,
                            menuState = menuState.copy(expanded = false),
                        )
                    }
                }
                is CloseFavorites -> {
                    updateViewState {
                        copy(showFavorites = false)
                    }
                }
                is CloseSettings -> {
                    updateViewState {
                        copy(showSettings = false)
                    }
                }
                is OpenFavorite -> {
                    openFavorite(action.stationId)
                }
                is ToggleRadarOverlay -> {
                    val previous = _viewState.getAndUpdate {
                        it.copy(
                            isRadarOverlayEnabled = !it.isRadarOverlayEnabled,
                            menuState = it.menuState.copy(expanded = false),
                        )
                    }
                    if (!previous.isRadarOverlayEnabled) analytics.record(AppEvent.RadarEnabled)
                }
                is ToggleWeatherOverlay -> {
                    val previous = _viewState.getAndUpdate {
                        it.copy(
                            isWeatherOverlayEnabled = !it.isWeatherOverlayEnabled,
                            menuState = it.menuState.copy(expanded = false),
                        )
                    }
                    if (!previous.isWeatherOverlayEnabled) analytics.record(AppEvent.WeatherEnabled)
                }
                is ToggleSatelliteOverlay -> {
                    val previous = _viewState.getAndUpdate {
                        it.copy(
                            isSatelliteOverlayEnabled = !it.isSatelliteOverlayEnabled,
                            menuState = it.menuState.copy(expanded = false),
                        )
                    }
                    if (!previous.isSatelliteOverlayEnabled) analytics.record(AppEvent.CloudsEnabled)
                }
                is MenuClicked -> {
                    updateViewState {
                        copy(menuState = menuState.copy(expanded = !menuState.expanded))
                    }
                }
                is CloseClicked -> {
                    updateViewState {
                        copy(menuState = menuState.copy(expanded = false))
                    }
                }
            }
        }
    }

    private fun observeFavorites() {
        if (favoritesJob != null) return

        favoritesJob = viewModelScope.launch(dispatcher.io) {
            favoritesRepository.getFavorites().collectLatest { favorites ->
                updateViewState {
                    copy(
                        favorites = favorites.toImmutableList(),
                        isSelectedStationFavorite = selectedStation?.let { station ->
                            favorites.any { it.id == station.id }
                        } ?: false,
                    )
                }
            }
        }
    }

    private fun observeTideAlerts() {
        if (tideAlertsJob != null) return

        tideAlertsJob = viewModelScope.launch(dispatcher.io) {
            tideAlertRepository.getAlertPreferences().collectLatest { alerts ->
                updateViewState {
                    copy(tideAlerts = alerts.toImmutableList())
                }
            }
        }
    }

    private fun observeSettings() {
        if (settingsJob != null) return

        settingsJob = viewModelScope.launch(dispatcher.io) {
            settingsRepository.settings.collectLatest { settings ->
                updateViewState {
                    copy(settings = settings)
                }
            }
        }
    }

    private suspend fun onMapLoaded() {
        // Wait a brief moment for initial camera setup before hiding splash
        delay(300)
        updateViewState {
            copy(isMapLoaded = true)
        }

        // Check for empty state on initial load
        if (isInitialLoad) {
            isInitialLoad = false
            viewModelScope.launch(dispatcher.main) {
                cameraState.projection?.visibleRegion?.latLngBounds?.let { bounds ->
                    // Switch back to IO for the network/db call
                    viewModelScope.launch(dispatcher.io) {
                        getStations(bounds)
                    }
                }
            }
        }
    }

    private suspend fun navigateToNearestStation() {
        val currentLocation = cameraState.position.target
        val nearest = viewState.value.stationDirectory.minByOrNull { station ->
            distanceBetween(currentLocation, station.latLng)
        }

        nearest?.let { station ->
            updateViewState {
                copy(showEmptyState = false)
            }
            animateCameraPosition(target = station.latLng, zoom = 13f)
            getTidesForStation(station.id, userInitiated = true)
        }
    }

    private fun distanceBetween(
        pos1: LatLng,
        pos2: LatLng,
    ): Double {
        val earthRadius = 6371000.0 // meters
        val dLat = Math.toRadians(pos2.latitude - pos1.latitude)
        val dLng = Math.toRadians(pos2.longitude - pos1.longitude)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(pos1.latitude)) * cos(Math.toRadians(pos2.latitude)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadius * c
    }

    private fun getTidesForStation(stationId: String, userInitiated: Boolean) {
        val requestId = startStationDetailRequest(stationId)
        val station = getStationForId(stationId)

        // Show 7 placeholder cards immediately with loading state
        val placeholderCards = (1..7).map { dayIndex ->
            TideDay(
                date = "Loading...",
                tides = emptyList(),
                weather = null,
                isWeatherLoading = true,
                isTidesLoading = true,
            )
        }

        updateViewState {
            copy(
                listOfTideDays = placeholderCards.toImmutableList(),
                stationDetailPresentationId = requestId,
                marineConditionsViewed = false,
                selectedStation = station,
                isSelectedStationFavorite = favorites.any { it.id == stationId },
                marineConditions = null,
                isMarineConditionsLoading = true,
                showEmptyState = false,
                showFavorites = false,
                showSettings = false,
            )
        }

        if (userInitiated) analytics.record(AppEvent.StationOpened)

        stationDetailJob = viewModelScope.launch(dispatcher.io) {
            launch { loadTidesAndWeather(stationId = stationId, requestId = requestId) }
            launch { loadMarineConditions(stationId = stationId, requestId = requestId) }
        }
    }

    fun onTripPlannerOpened() = analytics.tripPlannerOpened()

    fun onMarineConditionsVisible(presentationId: Long) {
        val previous = _viewState.getAndUpdate { state ->
            if (state.canRecordMarineView(presentationId)) state.copy(marineConditionsViewed = true) else state
        }
        if (previous.canRecordMarineView(presentationId)) analytics.record(AppEvent.MarineConditionsViewed)
    }

    private fun MapViewState.canRecordMarineView(presentationId: Long): Boolean =
        stationDetailPresentationId == presentationId && !marineConditionsViewed &&
            !showFavorites && !showSettings && !isMarineConditionsLoading && marineConditions?.hasData == true

    private suspend fun loadTidesAndWeather(stationId: String, requestId: Long) = coroutineScope {
        val weatherDeferred = async { noaaRepository.getWeatherForStation(stationId) }

        val tidesResult = noaaRepository.getTidesForStation(stationId)
        var tideDaysForWeather: List<TideDay> = emptyList()

        tidesResult.process(
            onSuccess = { tideDays ->
                tideDaysForWeather = tideDays
                updateStationDetailState(requestId, stationId) {
                    copy(
                        listOfTideDays = if (tideDays.isEmpty()) {
                            unavailableTideDays().toImmutableList()
                        } else {
                            tideDays.map {
                                it.copy(
                                    isTidesLoading = false,
                                    isWeatherLoading = true,
                                )
                            }.toImmutableList()
                        },
                    )
                }
            },
            onError = {
                updateStationDetailState(requestId, stationId) {
                    copy(listOfTideDays = unavailableTideDays().toImmutableList())
                }
            },
        )

        weatherDeferred.await().process(
            onSuccess = { weather ->
                updateStationDetailState(requestId, stationId) {
                    copy(
                        listOfTideDays = mergeTidesAndWeather(
                            tideDays = tideDaysForWeather,
                            weather = weather,
                        ).toImmutableList(),
                    )
                }
            },
            onError = {
                updateStationDetailState(requestId, stationId) {
                    copy(
                        listOfTideDays = (listOfTideDays ?: unavailableTideDays()).map {
                            it.copy(isTidesLoading = false, isWeatherLoading = false)
                        }.toImmutableList(),
                    )
                }
            },
        )
    }

    private suspend fun loadMarineConditions(stationId: String, requestId: Long) {
        noaaRepository.getMarineConditionsForStation(stationId).process(
            onSuccess = { marineConditions ->
                updateStationDetailState(requestId, stationId) {
                    copy(
                        marineConditions = marineConditions.takeIf { it.hasData },
                        isMarineConditionsLoading = false,
                    )
                }
            },
            onError = {
                updateStationDetailState(requestId, stationId) {
                    copy(
                        marineConditions = null,
                        isMarineConditionsLoading = false,
                    )
                }
            },
        )
    }

    private fun mergeTidesAndWeather(
        tideDays: List<TideDay>,
        weather: List<Weather>,
    ): List<TideDay> {
        if (tideDays.isEmpty()) {
            return unavailableTideDays(weather)
        }

        // After sunset the first daytime forecast may already be tomorrow's.
        val forecastsByDate = weather.associateBy { it.forecastStart?.toLocalDate() }
        return tideDays.mapIndexed { index, tideDay ->
            tideDay.copy(
                weather = if (tideDay.dateValue != null) forecastsByDate[tideDay.dateValue] else weather.getOrNull(index),
                isTidesLoading = false,
                isWeatherLoading = false,
            )
        }
    }

    private fun unavailableTideDays(weather: List<Weather> = emptyList()): List<TideDay> {
        if (weather.isNotEmpty()) {
            return weather.take(7).map { forecast ->
                TideDay(
                    date = forecast.date,
                    dateValue = forecast.forecastStart?.toLocalDate(),
                    tides = emptyList(),
                    weather = forecast,
                    isTidesLoading = false,
                    isWeatherLoading = false,
                    tideSource = "NOAA CO-OPS tide predictions unavailable",
                )
            }
        }

        return listOf(
            TideDay(
                date = "Tides unavailable",
                tides = emptyList(),
                weather = null,
                isWeatherLoading = false,
                isTidesLoading = false,
                tideSource = "NOAA CO-OPS tide predictions unavailable",
            ),
        )
    }

    private fun startStationDetailRequest(stationId: String): Long {
        stationDetailJob?.cancel()
        stationDetailRequestId += 1
        activeStationDetailId = stationId
        return stationDetailRequestId
    }

    private fun closeStationDetails() {
        stationDetailJob?.cancel()
        stationDetailJob = null
        stationDetailRequestId += 1
        activeStationDetailId = null
        updateViewState {
            copy(
                listOfTideDays = null,
                stationDetailPresentationId = null,
                marineConditionsViewed = false,
                marineConditions = null,
                isMarineConditionsLoading = false,
                selectedStation = null,
                isSelectedStationFavorite = false,
                showEmptyState = stations.isEmpty() && isMapLoaded,
            )
        }
    }

    private fun updateStationDetailState(
        requestId: Long,
        stationId: String,
        transform: MapViewState.() -> MapViewState,
    ) {
        if (!isActiveStationDetail(requestId, stationId)) return
        _viewState.update { current ->
            if (isActiveStationDetail(requestId, stationId)) {
                transform(current)
            } else {
                current
            }
        }
    }

    private fun isActiveStationDetail(requestId: Long, stationId: String): Boolean {
        return stationDetailRequestId == requestId && activeStationDetailId == stationId
    }

    private suspend fun handleMapMotion(isMoving: Boolean, bounds: LatLngBounds?) {
        if (isMoving) {
            // Cancel any pending debounced fetch
            mapMotionDebounceJob?.cancel()
            getStationsJob?.cancel()
            // Hide empty state while moving
            updateViewState {
                copy(showEmptyState = false)
            }
        } else {
            bounds?.let {
                // Only fetch if bounds changed significantly (more than 10% area change)
                if (shouldFetchStations(it)) {
                    // Debounce the fetch to avoid rapid successive calls
                    mapMotionDebounceJob?.cancel()
                    mapMotionDebounceJob = viewModelScope.launch(dispatcher.io) {
                        delay(MAP_MOTION_DEBOUNCE_MS)
                        lastBounds = it
                        getStations(it)
                    }
                }
            }
        }
    }

    private fun shouldFetchStations(newBounds: LatLngBounds): Boolean {
        val oldBounds = lastBounds ?: return true

        // Calculate approximate area change
        val oldArea = (oldBounds.northeast.latitude - oldBounds.southwest.latitude) *
            (oldBounds.northeast.longitude - oldBounds.southwest.longitude)
        val newArea = (newBounds.northeast.latitude - newBounds.southwest.latitude) *
            (newBounds.northeast.longitude - newBounds.southwest.longitude)

        // Only fetch if area changed by more than 10% or bounds don't overlap significantly
        val areaChangeRatio = kotlin.math.abs(newArea - oldArea) / oldArea
        return areaChangeRatio > 0.1 || !boundsOverlapSignificantly(oldBounds, newBounds)
    }

    private fun boundsOverlapSignificantly(
        bounds1: LatLngBounds,
        bounds2: LatLngBounds,
    ): Boolean {
        // Check if bounds overlap by at least 70%
        val intersectNE = LatLng(
            minOf(bounds1.northeast.latitude, bounds2.northeast.latitude),
            minOf(bounds1.northeast.longitude, bounds2.northeast.longitude),
        )
        val intersectSW = LatLng(
            maxOf(bounds1.southwest.latitude, bounds2.southwest.latitude),
            maxOf(bounds1.southwest.longitude, bounds2.southwest.longitude),
        )

        // Check if there's a valid intersection
        if (intersectNE.latitude < intersectSW.latitude ||
            intersectNE.longitude < intersectSW.longitude
        ) {
            return false
        }

        val intersectArea = (intersectNE.latitude - intersectSW.latitude) *
            (intersectNE.longitude - intersectSW.longitude)
        val bounds1Area = (bounds1.northeast.latitude - bounds1.southwest.latitude) *
            (bounds1.northeast.longitude - bounds1.southwest.longitude)

        return intersectArea / bounds1Area > 0.7
    }

    private suspend fun getStations(bounds: LatLngBounds) {
        getStationsJob = viewModelScope.launch(dispatcher.io) {
            noaaRepository.getStationsWithinBounds(bounds).process(
                onSuccess = { stations ->
                    val stationItems = stations.map { StationClusterItem(it) }
                    updateViewState {
                        copy(
                            stations = stationItems.toImmutableList(),
                            showEmptyState = stationItems.isEmpty() && isMapLoaded,
                        )
                    }
                },
                onError = {
                },
            )
        }
    }

    private suspend fun toggleFavorite() {
        val station = viewState.value.selectedStation ?: return
        val isFavorite = viewState.value.favorites.any { it.id == station.id }

        if (isFavorite) {
            favoritesRepository.removeFavorite(station.id)
            tideAlertRepository.deleteAlertPreference(station.id)
            tideAlertScheduler.cancel(station.id)
            if (viewState.value.settings.homeStationId == station.id) {
                settingsRepository.setHomeStationId(null)
            }
        } else {
            favoritesRepository.addFavorite(station)
        }
    }

    private suspend fun toggleTideAlert(stationId: String) {
        val existingAlert = tideAlertRepository.getAlertPreference(stationId)
        val shouldEnable = existingAlert?.enabled != true
        val leadTimeMinutes = existingAlert?.leadTimeMinutes ?: DEFAULT_TIDE_ALERT_LEAD_TIME_MINUTES
        val tideFilter = existingAlert?.tideFilter ?: TideAlertFilter.Both

        val created = tideAlertRepository.upsertAlertPreference(
            stationId = stationId,
            leadTimeMinutes = leadTimeMinutes,
            tideFilter = tideFilter,
            enabled = shouldEnable,
        )

        if (shouldEnable) {
            if (created) analytics.record(AppEvent.TideAlertCreated)
            tideAlertScheduler.schedule(stationId)
        } else {
            tideAlertScheduler.cancel(stationId)
        }
    }

    private suspend fun setTideAlertLeadTime(stationId: String, leadTimeMinutes: Int) {
        val existingAlert = viewState.value.tideAlerts.firstOrNull { it.stationId == stationId }

        tideAlertRepository.upsertAlertPreference(
            stationId = stationId,
            leadTimeMinutes = leadTimeMinutes,
            tideFilter = existingAlert?.tideFilter ?: TideAlertFilter.Both,
            enabled = existingAlert?.enabled ?: true,
        )
        tideAlertScheduler.schedule(stationId)
    }

    private suspend fun setTideAlertFilter(stationId: String, tideAlertFilter: TideAlertFilter) {
        val existingAlert = viewState.value.tideAlerts.firstOrNull { it.stationId == stationId }

        tideAlertRepository.upsertAlertPreference(
            stationId = stationId,
            leadTimeMinutes = existingAlert?.leadTimeMinutes ?: DEFAULT_TIDE_ALERT_LEAD_TIME_MINUTES,
            tideFilter = tideAlertFilter,
            enabled = existingAlert?.enabled ?: true,
        )
        tideAlertScheduler.schedule(stationId)
    }

    private suspend fun openFavorite(stationId: String) {
        val station = viewState.value.favorites.firstOrNull { it.id == stationId } ?: return

        updateViewState {
            copy(showFavorites = false)
        }
        animateCameraPosition(target = station.latLng, zoom = 13f)
        getTidesForStation(station.id, userInitiated = true)
    }

    private suspend fun openStation(stationId: String) {
        val station = viewState.value.stationDirectory.firstOrNull { it.id == stationId } ?: return
        updateViewState {
            copy(showEmptyState = false, showFavorites = false, showSettings = false)
        }
        if (viewState.value.isMapLoaded) animateCameraPosition(target = station.latLng, zoom = 13f)
        getTidesForStation(station.id, userInitiated = true)
    }

    private fun getStationForId(stationId: String): Station? {
        return viewState.value.stations.firstOrNull { it.station.id == stationId }?.station
            ?: allStations.firstOrNull { it.station.id == stationId }?.station
            ?: viewState.value.favorites.firstOrNull { it.id == stationId }
    }

    @SuppressLint("MissingPermission")
    private suspend fun initialize(hasLocationPermission: Boolean) = coroutineScope {
        updateViewState { copy(directoryLoading = true) }
        val stationsFetch = async(dispatcher.io) { noaaRepository.fetchAndCacheStations() }

        // Set initial camera position (without animation to avoid visible jump)
        if (hasLocationPermission) {
            try {
                val location = locationClient.lastLocation.await()
                location?.let {
                    viewModelScope.launch(dispatcher.main) {
                        cameraState.position = CameraPosition(
                            location.latLng(),
                            StartZoomLevel,
                            0f,
                            0f,
                        )
                    }.join()
                }
            } catch (e: Exception) {
                // If we can't get location, camera stays at StartLocation
            }
        }

        // Wait for stations to finish fetching
        stationsFetch.await()

        // Store all stations for finding nearest
        noaaRepository.getAllStations().process(
            onSuccess = { stations ->
                allStations = stations.map { StationClusterItem(it) }
                updateViewState {
                    copy(stationDirectory = stations.toImmutableList(), directoryLoading = false)
                }
            },
            onError = {
                allStations = emptyList()
                updateViewState {
                    copy(stationDirectory = persistentListOf(), directoryLoading = false)
                }
            },
        )

        val launchSettings = settingsRepository.settings.first()
        updateViewState {
            copy(settings = launchSettings)
        }

        launchSettings.homeStationId?.let { homeStationId ->
            allStations.firstOrNull { it.station.id == homeStationId }?.let { homeStation ->
                viewModelScope.launch(dispatcher.main) {
                    cameraState.position = CameraPosition(
                        homeStation.position,
                        StartZoomLevel,
                        0f,
                        0f,
                    )
                }.join()
                getTidesForStation(homeStation.station.id, userInitiated = false)
            }
        }

        updateViewState {
            copy(isLoading = false)
        }
    }

    @Suppress("MissingPermission")
    private suspend fun getUserLocation() {
        try {
            val location = locationClient.lastLocation.await()
            animateCameraPosition(location.latLng())
        } catch (e: Exception) {
            // todo add kermit logging
        }
    }

    private fun animateCameraPosition(target: LatLng, zoom: Float? = null) {
        viewModelScope.launch(dispatcher.main) {
            cameraState.animate(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition(
                        target,
                        zoom ?: StartZoomLevel,
                        0f,
                        0f,
                    ),
                ),
            )
        }
    }

    private val _viewState: MutableStateFlow<MapViewState> = MutableStateFlow(
        MapViewState(
            stations = persistentListOf(),
            isLoading = true,
            stationDirectory = persistentListOf(),
            directoryLoading = false,
            isMapLoaded = false,
            showEmptyState = false,
            listOfTideDays = null,
            stationDetailPresentationId = null,
            marineConditionsViewed = false,
            marineConditions = null,
            isMarineConditionsLoading = false,
            selectedStation = null,
            isSelectedStationFavorite = false,
            favorites = persistentListOf(),
            tideAlerts = persistentListOf(),
            settings = AppSettings(),
            showFavorites = false,
            showSettings = false,
            isRadarOverlayEnabled = false,
            isWeatherOverlayEnabled = false,
            isSatelliteOverlayEnabled = false,
            menuState = MenuState(
                centerButton = mainButton,
                outsideButtons = listOfButtons,
                expanded = false,
            ),
        ),
    )

    val viewState: StateFlow<MapViewState> = _viewState.asStateFlow()

    private fun updateViewState(viewState: MapViewState.() -> MapViewState) {
        _viewState.update { current -> viewState.invoke(current) }
    }

    companion object {
        private const val DEFAULT_TIDE_ALERT_LEAD_TIME_MINUTES = 30
        private const val StartZoomLevel = 11f
        private val StartLocation = LatLng(41.32797202698443, -71.98954043241064)
    }
}

data class MapViewState(
    val isLoading: Boolean,
    val stationDirectory: ImmutableList<Station> = persistentListOf(),
    val directoryLoading: Boolean,
    val isMapLoaded: Boolean,
    val showEmptyState: Boolean,
    val stations: ImmutableList<StationClusterItem>,
    val listOfTideDays: ImmutableList<TideDay>?,
    val stationDetailPresentationId: Long?,
    val marineConditionsViewed: Boolean,
    val marineConditions: MarineConditions?,
    val isMarineConditionsLoading: Boolean,
    val selectedStation: Station?,
    val isSelectedStationFavorite: Boolean,
    val favorites: ImmutableList<Station>,
    val tideAlerts: ImmutableList<TideAlertPreference>,
    val settings: AppSettings,
    val showFavorites: Boolean,
    val showSettings: Boolean,
    val isRadarOverlayEnabled: Boolean,
    val isWeatherOverlayEnabled: Boolean,
    val isSatelliteOverlayEnabled: Boolean,
    val menuState: MenuState,
)

data class MenuState(
    val expanded: Boolean,
    val centerButton: MenuItem,
    val outsideButtons: ImmutableList<MenuItem>,
)

sealed interface MapAction : Action {
    data class Initialize(val hasLocationPermission: Boolean) : MapAction
    data object MapLoaded : MapAction
    data class HandleMapMotion(val isMoving: Boolean, val bounds: LatLngBounds? = null) : MapAction
    data object GetUserLocation : MapAction
    data class GetTidesForStation(val stationId: String) : MapAction
    data object NavigateToNearestStation : MapAction
    data class OpenStation(val stationId: String) : MapAction
    data object ToggleFavorite : MapAction
    data class ToggleTideAlert(val stationId: String) : MapAction
    data class SetTideAlertLeadTime(val stationId: String, val leadTimeMinutes: Int) : MapAction
    data class SetTideAlertFilter(val stationId: String, val tideAlertFilter: TideAlertFilter) : MapAction
    data class SetTideUnit(val tideUnit: TideUnit) : MapAction
    data class SetTempUnit(val tempUnit: TempUnit) : MapAction
    data class SetTimeFormat(val timeFormat: TimeFormat) : MapAction
    data class SetAnalyticsEnabled(val enabled: Boolean) : MapAction
    data class SetHomeStation(val stationId: String) : MapAction
    data object ClearHomeStation : MapAction
    data object OpenFavorites : MapAction
    data object CloseFavorites : MapAction
    data class OpenFavorite(val stationId: String) : MapAction
    data object OpenSettings : MapAction
    data object CloseSettings : MapAction
    data object ToggleRadarOverlay : MapAction
    data object ToggleWeatherOverlay : MapAction
    data object ToggleSatelliteOverlay : MapAction

    data object CloseTides : MapAction

    data object CloseClicked : MapAction

    data object MenuClicked : MapAction
}

// todo move this to its own home
fun Location.latLng(): LatLng = LatLng(latitude, longitude)
