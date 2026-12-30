package com.sputnik.maps.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sputnik.maps.AppViewModel
import com.sputnik.maps.data.LiveTransit
import com.sputnik.maps.data.LiveVehicle
import com.sputnik.maps.data.TransitData
import com.sputnik.maps.data.TransitMode
import com.sputnik.maps.ui.components.LiveDot
import com.sputnik.maps.ui.components.ModeChip
import com.sputnik.maps.ui.components.RouteBadge
import com.sputnik.maps.ui.components.displayLabel
import com.sputnik.maps.ui.components.icon
import com.sputnik.maps.ui.components.onColor
import com.sputnik.maps.ui.components.pluralRu
import com.sputnik.maps.ui.components.shortLabel
import com.sputnik.maps.ui.map.CityMap
import com.sputnik.maps.ui.map.MapCameraState
import com.sputnik.maps.ui.map.MapMarker
import com.sputnik.maps.ui.map.MapMarkerKind
import com.sputnik.maps.ui.map.MapRouteOverlay
import com.sputnik.maps.ui.map.rememberMapRenderStyle
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val liveFilterModes = listOf<TransitMode?>(null, TransitMode.BUS, TransitMode.TRAM, TransitMode.TROLLEYBUS, TransitMode.ELECTRIC_BUS)

/**
 * Real-time transit map: vehicles move along their routes every second, can be selected and
 * followed, and stops open the live arrival board.
 */
@Composable
fun LiveTransitTab(
    vm: AppViewModel,
    darkTheme: Boolean,
    filterMode: TransitMode?,
    onFilterChange: (TransitMode?) -> Unit,
    targetVehicleId: String?,
    targetRouteId: String?,
    onTargetConsumed: () -> Unit,
    onOpenRoute: (String) -> Unit,
    onOpenStop: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val style = rememberMapRenderStyle(scheme, darkTheme, vm.mapStyle)
    val camera = remember { MapCameraState(initialZoom = 1.72f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var nowSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    var selectedVehicleId by rememberSaveable { mutableStateOf<String?>(null) }
    var followVehicle by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            nowSeconds = System.currentTimeMillis() / 1000L
        }
    }

    val vehicles = remember(nowSeconds) { LiveTransit.vehiclesAt(nowSeconds) }
    val filteredVehicles = remember(vehicles, filterMode) {
        if (filterMode == null) vehicles else vehicles.filter { it.mode == filterMode }
    }
    val selectedVehicle = filteredVehicles.firstOrNull { it.id == selectedVehicleId }

    // External "track this vehicle / route" requests from the map, stop board or route sheet.
    LaunchedEffect(targetVehicleId, targetRouteId) {
        if (targetVehicleId != null) {
            val vehicle = LiveTransit.vehicleById(targetVehicleId, nowSeconds)
            if (vehicle != null) {
                selectedVehicleId = vehicle.id
                followVehicle = true
                if (camera.viewport.width > 0) {
                    camera.focusOn(vehicle.x, vehicle.y, targetZoom = 2.45f, verticalBias = -0.11f)
                }
            }
            onTargetConsumed()
        } else if (targetRouteId != null) {
            val vehicle = LiveTransit.vehiclesForRoute(targetRouteId, nowSeconds).firstOrNull()
            if (vehicle != null) {
                selectedVehicleId = vehicle.id
                followVehicle = true
                if (camera.viewport.width > 0) {
                    camera.focusOn(vehicle.x, vehicle.y, targetZoom = 2.45f, verticalBias = -0.11f)
                }
            }
            onTargetConsumed()
        }
    }

    // If the user switches the transport filter, close the tracking card when its vehicle no longer matches.
    // The check runs only on filter changes, so it can never race with the external tracking request above.
    LaunchedEffect(filterMode) {
        if (filterMode != null) {
            val currentId = selectedVehicleId ?: return@LaunchedEffect
            val live = LiveTransit.vehicleById(currentId, System.currentTimeMillis() / 1000L)
            if (live == null || live.mode != filterMode) {
                selectedVehicleId = null
                followVehicle = false
            }
        }
    }

    // Camera follows the selected vehicle as it moves. Only the one-second tick restarts this effect,
    // so the initial "fly to vehicle" animation is never cancelled by a second concurrent animation.
    LaunchedEffect(nowSeconds) {
        if (followVehicle && camera.viewport.width > 0) {
            val vehicle = filteredVehicles.firstOrNull { it.id == selectedVehicleId } ?: return@LaunchedEffect
            // Keep the zoom the user has chosen (or the initial 2.45x) while the centre follows the vehicle.
            camera.focusOn(
                x = vehicle.x,
                y = vehicle.y,
                targetZoom = camera.zoom.coerceIn(1.15f, 4.6f),
                verticalBias = -0.11f,
            )
        }
    }

    val selectedRouteStopIds = selectedVehicle?.let { vehicle ->
        TransitData.routeById(vehicle.routeId)?.stops?.toSet() ?: emptySet()
    } ?: emptySet()

    val markers = buildList {
        // Small stop dots: on the tracked route when a vehicle is selected, otherwise all stops.
        TransitData.stops.forEach { stop ->
            if (selectedVehicle == null || stop.id in selectedRouteStopIds) {
                add(
                    MapMarker(
                        id = "stop:${stop.id}",
                        x = stop.x,
                        y = stop.y,
                        kind = MapMarkerKind.STOP_DOT,
                        title = stop.name,
                        selected = selectedVehicle?.nextStopId == stop.id,
                    ),
                )
            }
        }
        filteredVehicles.forEach { vehicle ->
            add(
                MapMarker(
                    id = "vehicle:${vehicle.id}",
                    x = vehicle.x,
                    y = vehicle.y,
                    kind = MapMarkerKind.VEHICLE,
                    title = "${vehicle.mode.shortLabel()} ${vehicle.routeNumber}",
                    icon = vehicle.mode.icon(),
                    tint = Color(vehicle.color),
                    selected = vehicle.id == selectedVehicleId,
                ),
            )
        }
    }

    val routes = buildList {
        // When a transport mode filter is active, show the network of that mode as thin lines.
        if (filterMode != null) {
            TransitData.allRoutes()
                .filter { it.mode == filterMode && it.id != selectedVehicle?.routeId }
                .forEach { route ->
                    add(MapRouteOverlay(LiveTransit.routePoints(route), Color(route.color), primary = false))
                }
        }
        selectedVehicle?.let { vehicle ->
            TransitData.routeById(vehicle.routeId)?.let { route ->
                add(MapRouteOverlay(LiveTransit.routePoints(route), Color(vehicle.color), primary = true))
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        CityMap(
            camera = camera,
            style = style,
            markers = markers,
            routes = routes,
            showTraffic = false,
            showLabels = false,
            modifier = Modifier.fillMaxSize(),
            onMapTap = { _, _ ->
                selectedVehicleId = null
                followVehicle = false
            },
            onMarkerClick = { marker ->
                when {
                    marker.id.startsWith("vehicle:") -> {
                        val id = marker.id.removePrefix("vehicle:")
                        val vehicle = filteredVehicles.firstOrNull { it.id == id }
                        if (id == selectedVehicleId) {
                            selectedVehicleId = null
                            followVehicle = false
                        } else if (vehicle != null) {
                            selectedVehicleId = id
                            followVehicle = true
                            scope.launch {
                                camera.focusOn(vehicle.x, vehicle.y, targetZoom = 2.45f, verticalBias = -0.11f)
                            }
                        }
                    }
                    marker.id.startsWith("stop:") -> onOpenStop(marker.id.removePrefix("stop:"))
                }
            },
        )

        // Top overlay: live counter, clock, transport filters.
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val vehicleCount = filteredVehicles.size
                LiveDot(label = "LIVE · $vehicleCount ${pluralRu(vehicleCount, "машина", "машины", "машин")} в движении")
                Spacer(Modifier.weight(1f))
                val cal = remember(nowSeconds) { Calendar.getInstance() }
                val clock = buildString {
                    append(LiveTransit.formatClock(cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)))
                    append(':')
                    append(cal.get(Calendar.SECOND).toString().padStart(2, '0'))
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = scheme.surfaceContainerLowest.copy(alpha = 0.95f),
                    contentColor = scheme.onSurface,
                    shadowElevation = 2.dp,
                ) {
                    Text(
                        text = clock,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                liveFilterModes.forEach { mode ->
                    val selected = mode == filterMode
                    TransportFilterChip(
                        label = mode?.shortLabel() ?: "Все",
                        icon = mode?.icon(),
                        selected = selected,
                        onClick = { onFilterChange(if (selected) null else mode) },
                    )
                }
            }
        }

        // Map controls.
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
                .padding(top = 70.dp, bottom = if (selectedVehicle != null) 290.dp else 70.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MapRoundButton(icon = Icons.Rounded.Add, contentDescription = "Приблизить") { camera.zoomBy(1.3f) }
            MapRoundButton(icon = Icons.Rounded.Remove, contentDescription = "Отдалить") { camera.zoomBy(0.77f) }
            MapRoundButton(icon = Icons.Rounded.Map, contentDescription = "Показать весь транспорт") {
                selectedVehicleId = null
                followVehicle = false
                val xs = filteredVehicles.map { it.x }
                val ys = filteredVehicles.map { it.y }
                if (xs.isNotEmpty()) {
                    scope.launch {
                        val pad = 70f
                        camera.focusBounds(xs.min() - pad, ys.min() - pad, xs.max() + pad, ys.max() + pad, fillX = 0.8f, fillY = 0.62f, verticalBias = 0.02f)
                    }
                }
            }
        }

        // Bottom tracking card.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            AnimatedContent(
                targetState = selectedVehicle?.id ?: "none",
                transitionSpec = {
                    (slideInVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 3 } + fadeIn()) togetherWith
                        (slideOutVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 4 } + fadeOut())
                },
                label = "liveVehicleCard",
            ) { vehicleId ->
                val vehicle = filteredVehicles.firstOrNull { it.id == vehicleId }
                if (vehicle != null) {
                    LiveVehicleCard(
                        vehicle = vehicle,
                        routeOrigin = TransitData.routeById(vehicle.routeId)?.stops?.firstOrNull()?.let { TransitData.stopById(it)?.name }.orEmpty(),
                        routeDestination = TransitData.routeById(vehicle.routeId)?.stops?.lastOrNull()?.let { TransitData.stopById(it)?.name }.orEmpty(),
                        follow = followVehicle,
                        isFavorite = vehicle.routeId in vm.favoriteRoutes,
                        onToggleFollow = {
                            val next = !followVehicle
                            followVehicle = next
                            if (next) {
                                scope.launch { camera.focusOn(vehicle.x, vehicle.y, 2.45f, -0.11f) }
                            }
                        },
                        onToggleFavorite = { vm.toggleFavoriteRoute(vehicle.routeId) },
                        onOpenRoute = { onOpenRoute(vehicle.routeId) },
                        onClose = {
                            selectedVehicleId = null
                            followVehicle = false
                        },
                    )
                }
            }
        }

        if (selectedVehicle == null) {
            // Small helper pill at the bottom of the map so first-time users know what to tap.
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
                shape = RoundedCornerShape(50),
                color = scheme.surfaceContainerLowest.copy(alpha = 0.95f),
                contentColor = scheme.onSurface,
                shadowElevation = 4.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(17.dp))
                    Text(
                        "Коснитесь транспорта, чтобы следить за ним",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveVehicleCard(
    vehicle: LiveVehicle,
    routeOrigin: String,
    routeDestination: String,
    follow: Boolean,
    isFavorite: Boolean,
    onToggleFollow: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenRoute: () -> Unit,
    onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val vehicleColor = Color(vehicle.color)
    val etaText = if (vehicle.etaNextStopMinutes <= 0) "на подходе" else "через ${vehicle.etaNextStopMinutes} мин"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        shadowElevation = 12.dp,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(bottom = 14.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(4.dp)
                        .background(scheme.outlineVariant, RoundedCornerShape(50)),
                )
            }
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${vehicle.mode.displayLabel()} ${vehicle.routeNumber}",
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = buildString {
                                if (routeOrigin.isNotBlank()) append("«$routeOrigin»")
                                if (routeOrigin.isNotBlank() && routeDestination.isNotBlank()) append("  →  ")
                                if (routeDestination.isNotBlank()) append("«$routeDestination»")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        onClick = onClose,
                        modifier = Modifier.size(38.dp),
                        shape = CircleShape,
                        color = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurfaceVariant,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть", modifier = Modifier.size(19.dp))
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = scheme.surfaceContainerLowest,
                    contentColor = scheme.onSurface,
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = vehicleColor,
                                contentColor = vehicleColor.onColor(),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(vehicle.mode.icon(), contentDescription = null, modifier = Modifier.size(22.dp))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Следующая · ${vehicle.nextStopName}",
                                        style = MaterialTheme.typography.titleSmallEmphasized,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                Text(
                                    text = "До конечной · ${vehicle.etaDestinationMinutes} мин",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = etaText,
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    color = scheme.primary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "${vehicle.speedKmh} км/ч · ${vehicle.occupancyPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            LiveDot(label = "В эфире")
                            ModeChip(mode = vehicle.mode, compact = true)
                            Spacer(Modifier.weight(1f))
                            RouteBadge(text = vehicle.routeNumber, color = vehicleColor, size = 28.dp)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onOpenRoute,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(Icons.Rounded.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Маршрут", style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onOpenRoute,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Расписание", style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1)
                    }
                    Surface(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = if (isFavorite) scheme.tertiaryContainer else scheme.surfaceContainerHigh,
                        contentColor = if (isFavorite) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (isFavorite) "Убрать из избранного" else "В избранное",
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onToggleFollow,
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = if (follow) scheme.primary else scheme.secondaryContainer,
                        contentColor = if (follow) scheme.onPrimary else scheme.onSecondaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = if (follow) "Остановить слежение" else "Следить за транспортом",
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
