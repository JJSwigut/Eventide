package com.jjswigut.eventide.map.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jjswigut.eventide.R
import com.jjswigut.eventide.data.models.Station
import com.jjswigut.eventide.map.MapAction
import com.jjswigut.eventide.map.MapViewState
import com.jjswigut.eventide.map.searchStations
import com.jjswigut.eventide.ui.components.Action
import com.jjswigut.eventide.ui.components.MenuButton
import com.jjswigut.eventide.ui.components.MenuItem
import com.jjswigut.eventide.ui.components.rememberEventideMotionEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val DeepTeal = Color(0xFF062D33)
private val Mint = Color(0xFF70E6CE)
private val SoftWhite = Color(0xFFF7FFFD)

private object ToggleMapMenu : Action
private object OpenLayers : Action

private val mapMenuItems = listOf(
    MenuItem("Settings", R.drawable.settings_icon, MapAction.OpenSettings),
    MenuItem("Favorites", R.drawable.star_filled, MapAction.OpenFavorites),
    MenuItem("Layers", R.drawable.layers_icon, OpenLayers),
)

@Composable
fun MapNavigation(state: MapViewState, onAction: (MapAction) -> Unit) {
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var layersExpanded by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val motionEnabled = rememberEventideMotionEnabled()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LaunchedEffect(searching) {
        if (searching) focusRequester.requestFocus()
    }

    BackHandler(searching || layersExpanded || menuExpanded) {
        if (searching) {
            searching = false
            query = ""
            keyboard?.hide()
            focusManager.clearFocus()
        } else if (layersExpanded) {
            layersExpanded = false
        } else {
            menuExpanded = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = !menuExpanded,
            modifier = Modifier.align(Alignment.BottomStart),
            enter = fadeIn(tween(if (motionEnabled) 140 else 0, delayMillis = if (motionEnabled) 150 else 0)) +
                slideInHorizontally(tween(if (motionEnabled) 160 else 0, delayMillis = if (motionEnabled) 150 else 0)) { -it / 12 },
            exit = fadeOut(tween(if (motionEnabled) 90 else 0)) +
                slideOutHorizontally(tween(if (motionEnabled) 90 else 0)) { -it / 12 },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = if (searching) 24.dp else 100.dp, top = topInset + 12.dp, bottom = 24.dp)
                    .imePadding(),
            ) {
                if (searching) {
                    val input = query
                    val results by produceState<List<Station>?>(null, state.stationDirectory, input) {
                        value = null
                        value = withContext(Dispatchers.Default) { searchStations(state.stationDirectory, input) }
                    }
                    val matches = results
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .background(DeepTeal, RoundedCornerShape(14.dp))
                            .padding(vertical = 8.dp),
                    ) {
                        when {
                            state.directoryLoading || matches == null -> Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Mint, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            }
                            query.isBlank() -> Text("Search by station, state, or ID", color = SoftWhite.copy(alpha = .72f), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                            state.stationDirectory.isEmpty() -> Text("Station directory unavailable", color = SoftWhite, modifier = Modifier.padding(16.dp))
                            matches.isEmpty() -> Text("No stations found", color = SoftWhite.copy(alpha = .72f), fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
                            else -> LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                                items(matches, key = { it.id }) { station ->
                                    StationResult(station) {
                                        keyboard?.hide()
                                        focusManager.clearFocus()
                                        searching = false
                                        query = ""
                                        onAction(MapAction.OpenStation(station.id))
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .widthIn(max = if (searching) 600.dp else 360.dp)
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(DeepTeal, RoundedCornerShape(18.dp))
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (searching) {
                        Icon(painterResource(R.drawable.search_icon), null, tint = Mint, modifier = Modifier.size(48.dp).padding(13.dp))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text("Find a station", color = SoftWhite.copy(alpha = .62f), fontSize = 15.sp)
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                                singleLine = true,
                                cursorBrush = SolidColor(Mint),
                                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Search,
                                ),
                                textStyle = TextStyle(color = SoftWhite, fontSize = 15.sp),
                            )
                        }
                        ActionIcon(R.drawable.close_icon, "Close search", Modifier.size(48.dp)) {
                            searching = false
                            query = ""
                            keyboard?.hide()
                            focusManager.clearFocus()
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable(enabled = !menuExpanded) {
                                    searching = true
                                    layersExpanded = false
                                    menuExpanded = false
                                }
                                .padding(start = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(painterResource(R.drawable.search_icon), null, tint = Mint, modifier = Modifier.size(21.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Find a station", color = SoftWhite.copy(alpha = .78f), fontSize = 15.sp)
                        }
                    }
                }
            }
        }

        if (!searching) {
            if (layersExpanded) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .navigationBarsPadding()
                        .padding(start = 24.dp, end = 24.dp, top = topInset + 12.dp, bottom = 96.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DeepTeal, RoundedCornerShape(14.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Layers", color = SoftWhite, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            ActionIcon(R.drawable.close_icon, "Close layers", Modifier.size(48.dp)) { layersExpanded = false }
                        }
                        LayerToggle("Radar", state.isRadarOverlayEnabled) { onAction(MapAction.ToggleRadarOverlay) }
                        LayerToggle("Sky cover forecast", state.isWeatherOverlayEnabled) { onAction(MapAction.ToggleWeatherOverlay) }
                        LayerToggle("Satellite clouds", state.isSatelliteOverlayEnabled) { onAction(MapAction.ToggleSatelliteOverlay) }
                    }
                }
            }
            MenuButton(
                expanded = menuExpanded,
                modifier = Modifier.align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .navigationBarsPadding(),
                centerButton = MenuItem("Map menu", R.drawable.menu_icon, ToggleMapMenu),
                menuButtons = mapMenuItems,
                selectedActions = if (layersExpanded || state.isRadarOverlayEnabled || state.isWeatherOverlayEnabled || state.isSatelliteOverlayEnabled) {
                    setOf(OpenLayers)
                } else {
                    emptySet()
                },
                actionHandler = { action ->
                    when (action) {
                        ToggleMapMenu -> {
                            layersExpanded = false
                            menuExpanded = !menuExpanded
                        }
                        OpenLayers -> {
                            menuExpanded = false
                            layersExpanded = true
                        }
                        is MapAction -> {
                            menuExpanded = false
                            layersExpanded = false
                            onAction(action)
                        }
                        else -> Unit
                    }
                },
            )
        }
    }
}

@Composable
private fun ActionIcon(resource: Int, description: String, modifier: Modifier, onClick: () -> Unit = {}) {
    Box(
        modifier = modifier.clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(resource), description, tint = Mint, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun StationResult(station: Station, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(station.name, color = SoftWhite, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(listOf(station.state, station.id).filter { it.isNotBlank() }.joinToString(" · "), color = Mint, fontSize = 12.sp)
        }
    }
}

@Composable
private fun LayerToggle(label: String, checked: Boolean, onCheckedChange: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = SoftWhite, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = { onCheckedChange() })
    }
}
