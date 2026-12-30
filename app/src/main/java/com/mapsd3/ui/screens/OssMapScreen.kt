package com.mapsd3.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mapsd3.AppViewModel
import com.mapsd3.data.MetroData
import com.mapsd3.data.MetroLine
import com.mapsd3.data.TransitData
import com.mapsd3.data.TransitMode
import com.mapsd3.geo.GeoConfig
import com.mapsd3.geo.GeoLatLon
import com.mapsd3.geo.GeoPlace
import com.mapsd3.geo.GeoRepository
import com.mapsd3.metro.MetroColorContrast
import com.mapsd3.metro.MetroHubLayout
import com.mapsd3.ui.components.BrandMark
import com.mapsd3.ui.components.InfoPill
import com.mapsd3.ui.map.MapStyleMode
import com.mapsd3.ui.map.ossMapStyleSpec
import com.mapsd3.ui.oss.CompassMapButton
import com.mapsd3.ui.oss.OssAttributionPill
import com.mapsd3.ui.oss.OssBounds
import com.mapsd3.ui.oss.OssMap
import com.mapsd3.ui.oss.OssMapMarker
import com.mapsd3.ui.oss.OssMapPolyline
import com.mapsd3.ui.oss.OssMarkerKind
import com.mapsd3.ui.oss.rememberGeoRepository
import com.mapsd3.ui.oss.rememberOssMapController
import com.mapsd3.ui.yandex.GeoPoint
import com.mapsd3.ui.yandex.OnlineEndpoint
import com.mapsd3.ui.yandex.RussiaCity
import com.mapsd3.ui.yandex.russiaCities
import java.util.Locale
import kotlin.math.roundToInt

private const val METRO_LINES_MIN_ZOOM = 9.5f
private const val METRO_HUBS_MIN_ZOOM = 11.0f
private const val METRO_ALL_HUBS_MIN_ZOOM = 13.0f
private const val TRANSIT_STOPS_MIN_ZOOM = 12.0f

private fun dimColor(color: Long, alpha: Int = 0x38): Long =
    (alpha.toLong() shl 24) or (color and 0xFFFFFFL)

/**
 * OSS map screen: MapLibre Native + OpenStreetMap tiles/style, Photon/Nominatim search,
 * Valhalla/OSRM routes. No Yandex MapKit dependency; no fake traffic layer in OSS mode.
 * Also renders interactive Moscow transit stops, routes and the metro network.
 */
@Composable
fun OssMapScreen(
    vm: AppViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    repository: GeoRepository = rememberGeoRepository(),
) {
    val scheme = MaterialTheme.colorScheme
    val inspection = LocalInspectionMode.current
    val controller = rememberOssMapController()
    val locationAccess = rememberOssLocationAccess()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var initialSearchQuery by remember { mutableStateOf("") }
    var selectedPlace by remember { mutableStateOf<GeoPlace?>(null) }
    var selectedCity by remember { mutableStateOf<RussiaCity?>(null) }
    var pendingLocationFocus by remember { mutableStateOf(false) }
    var selectedStopId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTransitRouteId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedMetroHubId by rememberSaveable { mutableStateOf<String?>(null) }
    var highlightedLineId by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraZoom by remember { mutableFloatStateOf(GeoConfig.DEFAULT_MAP_ZOOM) }

    val metroHubs = remember { MetroHubLayout.build(MetroData.lines) }
    val metroHubsById = remember(metroHubs) { metroHubs.associateBy { it.id } }
    val metroLineColors = remember {
        MetroData.lines.associate { line ->
            line.id to MetroColorContrast.ensureContrast(
                color = line.color,
                background = 0xFFFFFFFFL,
                minRatio = 2.4,
                darkTheme = false,
            )
        }
    }
    val selectedStop = selectedStopId?.let { TransitData.stopById(it) }
    val selectedTransitRoute = selectedTransitRouteId?.let { TransitData.routeById(it) }
    val selectedMetroHub = selectedMetroHubId?.let { metroHubsById[it] }
    val highlightedLine = highlightedLineId?.let { MetroData.lineById(it) }

    fun clearTransitSelection() {
        selectedStopId = null
        selectedTransitRouteId = null
        selectedMetroHubId = null
        highlightedLineId = null
    }

    BackHandler(enabled = selectedStopId == null && selectedTransitRouteId == null && (selectedPlace != null || selectedCity != null || selectedMetroHubId != null)) {
        selectedPlace = null
        selectedCity = null
        clearTransitSelection()
    }

    // Metro screen's "На карте" request: open OSS search for the station name.
    val focusRequest = vm.pendingMapFocus
    LaunchedEffect(focusRequest?.token) {
        if (focusRequest != null) {
            initialSearchQuery = "${focusRequest.title} метро"
            selectedPlace = null
            selectedCity = null
            clearTransitSelection()
            searchOpen = true
            vm.consumeMapFocus(focusRequest.token)
        }
    }

    val styleSpec = remember(vm.mapStyle, darkTheme) { ossMapStyleSpec(vm.mapStyle, darkTheme) }
    val night = styleSpec.night

    LaunchedEffect(controller.isReady) {
        if (controller.isReady) {
            controller.moveTo(GeoConfig.DEFAULT_MAP_CENTER_LAT, GeoConfig.DEFAULT_MAP_CENTER_LON, GeoConfig.DEFAULT_MAP_ZOOM, animate = false)
        }
    }

    LaunchedEffect(OssLocationHolder.lastPoint, pendingLocationFocus, locationAccess.granted) {
        if (pendingLocationFocus && locationAccess.granted) {
            val point = OssLocationHolder.lastPoint
            if (point != null) {
                pendingLocationFocus = false
                selectedPlace = null
                selectedCity = null
                clearTransitSelection()
                controller.moveTo(point.lat, point.lon, 15.5f)
            }
        }
    }

    // Fit the selected transit route (with all its stops) and highlighted metro line.
    LaunchedEffect(selectedTransitRouteId, controller.isReady) {
        val route = selectedTransitRoute ?: return@LaunchedEffect
        val points = transitRoutePoints(route).map { it.second }
        if (controller.isReady) {
            OssBounds.of(points)?.let { controller.fitBounds(it, paddingPx = 150) }
        }
    }
    LaunchedEffect(highlightedLineId, selectedMetroHubId, controller.isReady) {
        if (selectedMetroHubId == null) return@LaunchedEffect
        val line = highlightedLine ?: return@LaunchedEffect
        val points = line.stations.map { GeoLatLon(it.lat, it.lon) }
        if (controller.isReady) {
            OssBounds.of(points)?.let { controller.fitBounds(it, paddingPx = 96) }
        }
    }

    val markers = buildList {
        selectedPlace?.let { place ->
            add(
                OssMapMarker(
                    id = "place:${place.id}",
                    lat = place.lat,
                    lon = place.lon,
                    color = scheme.primary.toArgb().toLong() and 0xFFFFFFFFL,
                    title = place.name,
                ),
            )
        }
        selectedCity?.let { city ->
            add(
                OssMapMarker(
                    id = "city:${city.name}",
                    lat = city.point.lat,
                    lon = city.point.lon,
                    color = scheme.primary.toArgb().toLong() and 0xFFFFFFFFL,
                    title = city.name,
                ),
            )
        }
        if (vm.stopsOnMap) {
            val route = selectedTransitRoute
            if (route != null && selectedStop != null) {
                // Route detail mode: numbered stops along the chosen route.
                transitRoutePoints(route).forEachIndexed { index, (stop, point) ->
                    add(
                        OssMapMarker(
                            id = "route_stop:$index:${stop.id}",
                            lat = point.lat,
                            lon = point.lon,
                            label = "${index + 1}",
                            color = route.color,
                            title = stop.name,
                            kind = OssMarkerKind.STOP,
                            sizeDp = if (stop.id == selectedStopId) 30f else 24f,
                        ),
                    )
                }
            } else {
                if (cameraZoom >= METRO_HUBS_MIN_ZOOM) {
                    val showAllHubs = cameraZoom >= METRO_ALL_HUBS_MIN_ZOOM
                    metroHubs.forEach { hub ->
                        if (!showAllHubs && !hub.isInterchange && hub.id != selectedMetroHubId &&
                            highlightedLine?.let { hub.containsLine(it.id) } != true
                        ) {
                            return@forEach
                        }
                        val primaryStation = hub.members.firstOrNull() ?: return@forEach
                        val line = highlightedLine
                            ?.takeIf { hub.containsLine(it.id) }
                            ?: hub.lineIds.firstNotNullOfOrNull { MetroData.lineById(it) }
                            ?: return@forEach
                        val onHighlighted = highlightedLine == null || hub.containsLine(highlightedLine.id)
                        val mappedColor = metroLineColors[line.id] ?: line.color
                        val lineColor = if (onHighlighted) mappedColor else dimColor(mappedColor)
                        val stationWithGeo = hub.members.firstNotNullOfOrNull { member ->
                            MetroData.stationById(member.stationId)?.takeIf { it.lat != 0.0 && it.lon != 0.0 }
                        } ?: return@forEach
                        add(
                            OssMapMarker(
                                id = "metro_hub:${hub.id}",
                                lat = stationWithGeo.lat,
                                lon = stationWithGeo.lon,
                                label = "М",
                                color = lineColor,
                                title = primaryStation.stationName,
                                kind = OssMarkerKind.CIRCLE,
                                sizeDp = if (hub.id == selectedMetroHubId) 30f else if (onHighlighted) 24f else 18f,
                            ),
                        )
                    }
                }
                if (cameraZoom >= TRANSIT_STOPS_MIN_ZOOM) {
                    TransitData.stops.forEach { stop ->
                        val point = TransitMapGeo.stopPoint(stop)
                        val mode = stop.modes.firstOrNull() ?: TransitMode.BUS
                        add(
                            OssMapMarker(
                                id = "transit_stop:${stop.id}",
                                lat = point.lat,
                                lon = point.lon,
                                label = transitModeLetter(mode),
                                color = transitModeColor(mode),
                                title = stop.name,
                                kind = OssMarkerKind.STOP,
                                sizeDp = if (stop.id == selectedStopId) 30f else 24f,
                            ),
                        )
                    }
                }
            }
        }
    }

    val polylines = buildList {
        if (vm.stopsOnMap) {
            val route = selectedTransitRoute
            if (route != null && selectedStop != null) {
                val points = transitRoutePoints(route).map { it.second }
                if (points.size >= 2) {
                    add(
                        OssMapPolyline(
                            id = "transit_route:${route.id}",
                            points = points,
                            color = route.color,
                            width = 8f,
                            outlineColor = if (night) 0xFF0E1518 else 0xFFFFFFFF,
                        ),
                    )
                }
            } else if (cameraZoom >= METRO_LINES_MIN_ZOOM) {
                MetroData.lines.forEach { line ->
                    val base = line.stations.map { GeoLatLon(it.lat, it.lon) }
                    val points = if (line.isCircle && base.size > 1) base + base.first() else base
                    if (points.size >= 2) {
                        val isHighlighted = highlightedLine?.id == line.id
                        val dimmed = highlightedLine != null && !isHighlighted
                        val mappedColor = metroLineColors[line.id] ?: line.color
                        add(
                            OssMapPolyline(
                                id = "metro_line:${line.id}",
                                points = points,
                                color = if (dimmed) dimColor(mappedColor, 0x45) else mappedColor,
                                width = when {
                                    isHighlighted -> 8f
                                    dimmed -> 3f
                                    else -> 4.5f
                                },
                                outlineColor = if (isHighlighted) (if (night) 0xFF0E1518 else 0xFFFFFFFF) else null,
                            ),
                        )
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        OssMap(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
            markers = markers,
            polylines = polylines,
            styleUrl = styleSpec.styleUrl,
            styleJson = styleSpec.fallbackStyleJson,
            nightMode = night,
            onMarkerTap = { id ->
                when {
                    id.startsWith("transit_stop:") -> {
                        val stopId = id.removePrefix("transit_stop:")
                        selectedPlace = null
                        selectedCity = null
                        selectedMetroHubId = null
                        highlightedLineId = null
                        selectedTransitRouteId = null
                        selectedStopId = if (selectedStopId == stopId) null else stopId
                    }
                    id.startsWith("metro_hub:") -> {
                        val hubId = id.removePrefix("metro_hub:")
                        val hub = metroHubsById[hubId] ?: return@OssMap
                        val lines = hub.members.mapNotNull { member -> MetroData.lineById(member.lineId) }.distinctBy { it.id }
                        val nextLine = lines.firstOrNull { it.id == highlightedLineId } ?: lines.firstOrNull()
                        selectedPlace = null
                        selectedCity = null
                        selectedStopId = null
                        selectedTransitRouteId = null
                        selectedMetroHubId = hub.id
                        highlightedLineId = nextLine?.id
                    }
                    id.startsWith("route_stop:") -> Unit
                }
            },
            onMapTap = {
                selectedPlace = null
                selectedCity = null
                clearTransitSelection()
            },
            onCameraChanged = { _, zoom ->
                val quantized = (zoom * 2f).roundToInt() / 2f
                if (quantized != cameraZoom) cameraZoom = quantized
            },
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandMark(size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("mapsd3", style = MaterialTheme.typography.titleLargeEmphasized, color = scheme.onSurface)
                    Text(
                        "OpenStreetMap · MapLibre · Open data",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                MapRoundButton(
                    icon = Icons.Rounded.Palette,
                    contentDescription = "Оформление",
                    onClick = { vm.settingsOpen = true },
                )
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = {
                    initialSearchQuery = ""
                    searchOpen = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerHigh.copy(alpha = 0.97f),
                contentColor = scheme.onSurface,
                shadowElevation = 5.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = scheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Город, адрес или место",
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = CircleShape,
                        color = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Фильтры", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                russiaCities.take(8).forEach { city ->
                    val selected = selectedCity?.name == city.name
                    OssCityChip(
                        label = city.name,
                        selected = selected,
                        onClick = {
                            selectedPlace = null
                            selectedCity = city
                            clearTransitSelection()
                            controller.moveTo(city.point.lat, city.point.lon, city.zoom)
                        },
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
                .padding(
                    top = 40.dp,
                    bottom = when {
                        selectedPlace != null || selectedCity != null -> 250.dp
                        selectedMetroHub != null -> 120.dp
                        else -> 40.dp
                    },
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompassMapButton(
                bearingDegrees = controller.cameraBearing,
                onClick = { controller.resetNorth() },
            )
            MapRoundButton(Icons.Rounded.Add, "Приблизить") { controller.zoomBy(1f) }
            MapRoundButton(Icons.Rounded.Remove, "Отдалить") { controller.zoomBy(-1f) }
            MapRoundButton(Icons.Rounded.MyLocation, "Где я") {
                val known = OssLocationHolder.lastPoint
                if (locationAccess.granted && known != null) {
                    selectedPlace = null
                    selectedCity = null
                    clearTransitSelection()
                    controller.moveTo(known.lat, known.lon, 15.5f)
                } else {
                    pendingLocationFocus = true
                }
                locationAccess.request()
            }
            MapRoundButton(Icons.Rounded.Public, "Показать Россию") {
                selectedPlace = null
                selectedCity = null
                clearTransitSelection()
                controller.fitBounds(OssBounds(41.2, 81.0, 19.0, 179.0), paddingPx = 64)
            }
        }

        OssAttributionPill(
            text = styleSpec.attribution,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = when {
                    selectedPlace != null || selectedCity != null -> 262.dp
                    selectedMetroHub != null -> 108.dp
                    else -> 12.dp
                }),
        )

        if (selectedMetroHub != null && highlightedLine != null) {
            val hub = selectedMetroHub
            val line = highlightedLine
            val choices = remember(hub) {
                hub.members.mapNotNull { member -> MetroData.lineById(member.lineId) }.distinctBy { it.id }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                MetroLineHighlightCard(
                    line = line,
                    stationName = hub.name,
                    lineChoices = choices,
                    onSelectLine = { highlightedLineId = it.id },
                    onClose = { clearTransitSelection() },
                )
            }
        }

        if (selectedPlace != null || selectedCity != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                AnimatedContent(
                    targetState = when {
                        selectedPlace != null -> "place:${selectedPlace?.id}"
                        selectedCity != null -> "city:${selectedCity?.name}"
                        else -> "none"
                    },
                    transitionSpec = {
                        (slideInVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 3 } + fadeIn()) togetherWith
                            (slideOutVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 4 } + fadeOut())
                    },
                    label = "ossMapBottomCard",
                ) { key ->
                    when {
                        key.startsWith("place:") && selectedPlace != null -> OssPlaceCard(
                            place = selectedPlace!!,
                            onRoute = {
                                val place = selectedPlace ?: return@OssPlaceCard
                                vm.openOnlineRoute(
                                    OnlineEndpoint(
                                        id = place.id,
                                        name = place.name,
                                        address = place.address,
                                        point = GeoPoint(place.lat, place.lon),
                                    ),
                                )
                            },
                            onClose = { selectedPlace = null },
                        )
                        key.startsWith("city:") && selectedCity != null -> OssCityCard(
                            city = selectedCity!!,
                            onRoute = {
                                selectedCity?.let { city ->
                                    vm.openOnlineRoute(
                                        OnlineEndpoint(
                                            id = "city:${city.name}",
                                            name = city.name,
                                            address = city.region,
                                            point = city.point,
                                        ),
                                    )
                                }
                            },
                            onSearchHere = {
                                initialSearchQuery = "${selectedCity?.name.orEmpty()} достопримечательности".trim()
                                searchOpen = true
                            },
                            onClose = { selectedCity = null },
                        )
                        else -> Unit
                    }
                }
            }
        }
    }

    if (searchOpen) {
        OssPlaceSearchSheet(
            title = "Поиск по OpenStreetMap",
            subtitle = "Photon / Nominatim · Open data",
            initialQuery = initialSearchQuery,
            search = { query ->
                repository.search(
                    query = query,
                    limit = 12,
                    bias = selectedCity?.let { GeoLatLon(it.point.lat, it.point.lon) },
                )
            },
            onSelect = { place ->
                selectedPlace = place
                selectedCity = null
                clearTransitSelection()
                searchOpen = false
                controller.moveTo(place.lat, place.lon, 16f)
            },
            onDismiss = { searchOpen = false },
            onSelectCity = { city ->
                selectedPlace = null
                selectedCity = city
                clearTransitSelection()
                searchOpen = false
                controller.moveTo(city.point.lat, city.point.lon, city.zoom)
            },
            onUseMyLocation = {
                searchOpen = false
                pendingLocationFocus = true
                locationAccess.request()
            },
            myLocationAvailable = locationAccess.granted,
            previewPlaces = emptyList(),
        )
    }

    val stopForSheet = selectedStop
    if (stopForSheet != null) {
        TransitStopRoutesSheet(
            stop = stopForSheet,
            selectedRouteId = selectedTransitRouteId,
            onSelectRoute = { route -> selectedTransitRouteId = route.id },
            onBackToRoutes = { selectedTransitRouteId = null },
            onDismiss = {
                selectedStopId = null
                selectedTransitRouteId = null
            },
        )
    }
}

@Composable
private fun OssCityChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        selected = selected,
        shape = RoundedCornerShape(50),
        color = if (selected) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = 0.95f),
        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        shadowElevation = 2.dp,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun OssPlaceCard(
    place: GeoPlace,
    onRoute: () -> Unit,
    onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        shadowElevation = 12.dp,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(
                    modifier = Modifier.size(50.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(26.dp))
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, top = 1.dp),
                ) {
                    Text(place.name, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (place.address.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(place.address, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Surface(
                    onClick = onClose,
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", modifier = Modifier.size(20.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (place.category.isNotBlank()) {
                    InfoPill(icon = Icons.Rounded.Public, text = place.category)
                }
                InfoPill(
                    icon = Icons.Rounded.Public,
                    text = String.format(Locale.US, "%.4f, %.4f", place.lat, place.lon),
                )
                InfoPill(icon = Icons.Rounded.Public, text = "OpenStreetMap · ${place.source}")
            }
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = {
                    val lon = String.format(Locale.US, "%.6f", place.lon)
                    val lat = String.format(Locale.US, "%.6f", place.lat)
                    uriHandler.openUri("https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=16/$lat/$lon")
                },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Открыть в OpenStreetMap", style = MaterialTheme.typography.labelLargeEmphasized)
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onRoute,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Маршрут", style = MaterialTheme.typography.titleMediumEmphasized)
                }
                Surface(
                    onClick = onClose,
                    modifier = Modifier.size(52.dp),
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                    }
                }
            }
        }
    }
}

@Composable
private fun OssCityCard(
    city: RussiaCity,
    onRoute: () -> Unit,
    onSearchHere: () -> Unit,
    onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        shadowElevation = 12.dp,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(
                    modifier = Modifier.size(50.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(26.dp))
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, top = 1.dp),
                ) {
                    Text(city.name, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(city.region, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Surface(
                    onClick = onClose,
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", modifier = Modifier.size(20.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRoute,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Маршрут сюда", style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1)
                }
                Surface(
                    onClick = onSearchHere,
                    modifier = Modifier.height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    color = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Искать", style = MaterialTheme.typography.titleSmallEmphasized)
                    }
                }
            }
        }
    }
}
