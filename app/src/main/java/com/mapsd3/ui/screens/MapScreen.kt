package com.mapsd3.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subway
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mapsd3.AppViewModel
import com.mapsd3.MapFocusRequest
import com.mapsd3.ui.yandex.YandexConfig
import com.mapsd3.data.MapData
import com.mapsd3.data.TransitData
import com.mapsd3.data.TransitRoute
import com.mapsd3.ui.components.BrandMark
import com.mapsd3.ui.components.InfoPill
import com.mapsd3.ui.components.LiveDot
import com.mapsd3.ui.components.RatingPill
import com.mapsd3.ui.components.RouteBadge
import com.mapsd3.ui.components.displayLabel
import com.mapsd3.ui.components.icon
import com.mapsd3.ui.components.onColor
import com.mapsd3.ui.components.shortLabel
import com.mapsd3.ui.map.CityMap
import com.mapsd3.ui.map.MapCameraState
import com.mapsd3.ui.map.MapMarker
import com.mapsd3.ui.map.MapMarkerKind
import com.mapsd3.ui.map.MapRouteOverlay
import com.mapsd3.ui.map.rememberMapRenderStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

private const val USER_X = 548f
private const val USER_Y = 402f

/** Curated set shown in the "Все" filter so the overview stays readable; every place is in its category. */
private val featuredPlaceIds = setOf(
    "red-square",
    "bolshoi-theatre",
    "zaryadye-park",
    "cafe-pushkin",
    "tretyakov-gallery",
    "cathedral-christ-saviour",
    "old-arbat",
    "gorky-park",
)

/**
 * Entry point of the Map tab. OSS mode (MapLibre + OpenStreetMap) is the default; legacy Yandex MapKit
 * stays available only when GEO_PROVIDER=yandex and the MapKit key is configured. Without network/key
 * or in @Preview the offline Canvas map is used.
 */
@Composable
fun MapScreen(
    vm: AppViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val inspection = androidx.compose.ui.platform.LocalInspectionMode.current
    val useOss = !inspection && com.mapsd3.geo.GeoConfig.useOss && vm.onlineMapsEnabled
    val useYandex = !inspection && !com.mapsd3.geo.GeoConfig.useOss && YandexConfig.hasApiKey && vm.onlineMapsEnabled
    when {
        useOss -> OssMapScreen(vm = vm, darkTheme = darkTheme, modifier = modifier)
        useYandex -> com.mapsd3.ui.yandex.OnlineMapScreen(vm = vm, darkTheme = darkTheme, modifier = modifier)
        else -> OfflineMapScreen(vm = vm, darkTheme = darkTheme, modifier = modifier)
    }
}

@Composable
private fun OfflineMapScreen(
    vm: AppViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val camera = remember { MapCameraState(initialZoom = 1.62f) }
    val scope = rememberCoroutineScope()
    val mapStyle = rememberMapRenderStyle(scheme, darkTheme, vm.mapStyle)

    var selectedPlaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedStopId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTransitRouteId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedVehicleId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedCategory by rememberSaveable { mutableStateOf<MapData.PlaceCategory?>(null) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var focusedStation by remember { mutableStateOf<MapFocusRequest?>(null) }

    val selectedPlace = selectedPlaceId?.let { MapData.placeById(it) }
    val selectedStop = selectedStopId?.let { TransitData.stopById(it) }
    val selectedTransitRoute = selectedTransitRouteId?.let { TransitData.routeById(it) }
    val focus = vm.pendingMapFocus
    LaunchedEffect(selectedTransitRouteId) {
        val route = selectedTransitRoute ?: return@LaunchedEffect
        val stops = route.stops.mapNotNull { TransitData.stopById(it) }
        if (stops.isNotEmpty()) {
            scope.launch {
                camera.focusBounds(
                    stops.minOf { it.x } - 45f,
                    stops.minOf { it.y } - 45f,
                    stops.maxOf { it.x } + 45f,
                    stops.maxOf { it.y } + 45f,
                    fillX = 0.86f,
                    fillY = 0.62f,
                    verticalBias = -0.1f,
                )
            }
        }
    }
    LaunchedEffect(focus?.token) {
        if (focus != null) {
            selectedPlaceId = null
            selectedStopId = null
            selectedVehicleId = null
            focusedStation = focus
            camera.focusOn(focus.x, focus.y, targetZoom = 2.1f, verticalBias = -0.08f)
            vm.consumeMapFocus(focus.token)
        }
    }
    LaunchedEffect(selectedPlaceId) {
        val place = selectedPlace
        if (place != null) {
            camera.focusOn(place.x, place.y, targetZoom = 2.2f, verticalBias = -0.12f)
        }
    }

    val placesToShow = if (selectedCategory == null) {
        MapData.places.filter { it.id in featuredPlaceIds || it.id in vm.favoritePlaces }
    } else {
        MapData.placesByCategory(selectedCategory)
    }

    val markers = buildList {
        if (selectedPlace == null && selectedTransitRoute == null) {
            placesToShow.forEach { place ->
                add(
                    MapMarker(
                        id = "place:${place.id}",
                        x = place.x,
                        y = place.y,
                        kind = MapMarkerKind.PLACE,
                        title = place.name,
                        icon = place.category.icon(),
                        tint = categoryTint(place.category, scheme.primary, scheme.secondary, scheme.tertiary),
                        selected = place.id == selectedPlaceId,
                        showLabel = place.id == "red-square" && selectedCategory == null,
                    ),
                )
            }
        }
        add(
            MapMarker(
                id = "user",
                x = USER_X,
                y = USER_Y,
                kind = MapMarkerKind.USER,
                title = "Вы здесь",
            ),
        )
        if (vm.stopsOnMap) {
            val route = selectedTransitRoute
            if (route != null && selectedStop != null) {
                route.stops.forEachIndexed { index, stopId ->
                    val stop = TransitData.stopById(stopId) ?: return@forEachIndexed
                    add(
                        MapMarker(
                            id = "route_stop:$index:$stopId",
                            x = stop.x,
                            y = stop.y,
                            kind = MapMarkerKind.STOP,
                            title = stop.name,
                            letter = "${index + 1}",
                            tint = Color(route.color.toInt()),
                            selected = stopId == selectedStopId,
                            showLabel = stopId == selectedStopId,
                        ),
                    )
                }
            } else if (camera.zoom >= 1.95f) {
                TransitData.stops.forEach { stop ->
                    val mode = stop.modes.firstOrNull() ?: com.mapsd3.data.TransitMode.BUS
                    add(
                        MapMarker(
                            id = "stop:${stop.id}",
                            x = stop.x,
                            y = stop.y,
                            kind = MapMarkerKind.STOP,
                            title = stop.name,
                            letter = transitModeLetter(mode),
                            tint = Color(transitModeColor(mode).toInt()),
                            selected = stop.id == selectedStopId,
                            showLabel = stop.id == selectedStopId,
                        ),
                    )
                }
            }
        }
        focusedStation?.let { station ->
            add(
                MapMarker(
                    id = "metro-focus:${station.token}",
                    x = station.x,
                    y = station.y,
                    kind = MapMarkerKind.START,
                    title = station.title,
                    icon = Icons.Rounded.Subway,
                    showLabel = true,
                ),
            )
        }
    }

    val routeOverlays = remember(selectedTransitRoute) {
        val route = selectedTransitRoute
        if (route == null) emptyList() else {
            val points = route.stops.mapNotNull { id -> TransitData.stopById(id)?.let { it.x to it.y } }
            if (points.size < 2) emptyList() else listOf(
                MapRouteOverlay(points = points, color = Color(route.color.toInt()), primary = true),
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        CityMap(
            camera = camera,
            style = mapStyle,
            markers = markers,
            routes = routeOverlays,
            showTraffic = vm.trafficOnMap,
            modifier = Modifier.fillMaxSize(),
            onMapTap = { _, _ ->
                selectedPlaceId = null
                selectedStopId = null
                selectedTransitRouteId = null
                selectedVehicleId = null
                focusedStation = null
            },
            onMarkerClick = { marker ->
                when {
                    marker.id.startsWith("place:") -> {
                        val id = marker.id.removePrefix("place:")
                        selectedStopId = null
                        selectedTransitRouteId = null
                        selectedVehicleId = null
                        focusedStation = null
                        selectedPlaceId = if (selectedPlaceId == id) null else id
                    }
                    marker.id.startsWith("route_stop:") -> {
                        val stopId = marker.id.substringAfterLast(':')
                        if (TransitData.stopById(stopId) != null) {
                            selectedStopId = stopId
                        }
                    }
                    marker.id.startsWith("stop:") -> {
                        val id = marker.id.removePrefix("stop:")
                        selectedPlaceId = null
                        selectedVehicleId = null
                        focusedStation = null
                        selectedTransitRouteId = null
                        selectedStopId = if (selectedStopId == id) null else id
                        if (selectedStopId != null) {
                            TransitData.stopById(id)?.let { stop ->
                                scope.launch {
                                    camera.focusOn(stop.x, stop.y, targetZoom = 2.25f, verticalBias = -0.12f)
                                }
                            }
                        }
                    }
                    marker.id.startsWith("metro-focus:") -> focusedStation = null
                }
            },
        )

        // Top overlay: brand row, search field, category chips.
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
                    Text(
                        text = "mapsd3",
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Москва · центр города",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                MapRoundButton(
                    icon = Icons.Rounded.Layers,
                    contentDescription = if (vm.trafficOnMap) "Скрыть пробки" else "Показать пробки",
                    active = vm.trafficOnMap,
                    onClick = { vm.updateTraffic(!vm.trafficOnMap) },
                )
                Spacer(Modifier.width(8.dp))
                MapRoundButton(
                    icon = Icons.Rounded.Palette,
                    contentDescription = "Оформление и темы",
                    onClick = { vm.settingsOpen = true },
                )
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = { searchOpen = true },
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
                        text = "Место, адрес или остановка",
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
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val categories = listOf<MapData.PlaceCategory?>(null) + MapData.PlaceCategory.entries
                items(categories, key = { it?.name ?: "all" }) { category ->
                    CategoryChip(
                        label = category?.shortLabel() ?: "Все",
                        icon = category?.icon() ?: Icons.Rounded.Tune,
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                            selectedPlaceId = null
                            selectedStopId = null
                            selectedVehicleId = null
                            focusedStation = null
                        },
                    )
                }
            }
        }

        // Map controls.
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
                .padding(top = 30.dp, bottom = if (selectedPlace != null || selectedStop != null) 250.dp else 140.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MapRoundButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Приблизить",
                onClick = { camera.zoomBy(1.32f) },
            )
            MapRoundButton(
                icon = Icons.Rounded.Remove,
                contentDescription = "Отдалить",
                onClick = { camera.zoomBy(0.76f) },
            )
            MapRoundButton(
                icon = Icons.Rounded.MyLocation,
                contentDescription = "Где я",
                onClick = {
                    selectedPlaceId = null
                    selectedStopId = null
                    selectedVehicleId = null
                    focusedStation = null
                    scope.launch { camera.focusOn(USER_X, USER_Y, targetZoom = 2.0f, verticalBias = -0.02f) }
                },
            )
        }

        // Bottom overlay card.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            AnimatedContent(
                targetState = when {
                    selectedPlace != null -> "place:${selectedPlace.id}"
                    else -> "nearby"
                },
                transitionSpec = {
                    (slideInVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 3 } + fadeIn()) togetherWith
                        (slideOutVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 4 } + fadeOut())
                },
                label = "mapBottomCard",
            ) { key ->
                when {
                    key.startsWith("place:") && selectedPlace != null -> PlacePreviewCard(
                        place = selectedPlace,
                        isFavorite = selectedPlace.id in vm.favoritePlaces,
                        onToggleFavorite = { vm.toggleFavoritePlace(selectedPlace.id) },
                        onRoute = { vm.openRouteTo(selectedPlace.id) },
                        onClose = { selectedPlaceId = null },
                    )
                    else -> NearbyCard(
                        favorites = vm.favoritePlaces,
                        trafficOn = vm.trafficOnMap,
                        onSelectPlace = { id ->
                            selectedCategory = null
                            selectedStopId = null
                            selectedPlaceId = id
                        },
                    )
                }
            }
        }

        if (searchOpen) {
            PlaceSearchSheet(
                favorites = vm.favoritePlaces,
                onToggleFavorite = vm::toggleFavoritePlace,
                onSelect = { place ->
                    selectedCategory = null
                    selectedStopId = null
                    selectedTransitRouteId = null
                    selectedPlaceId = place.id
                    searchOpen = false
                    scope.launch {
                        camera.focusOn(place.x, place.y, targetZoom = 2.25f, verticalBias = -0.12f)
                    }
                },
                onDismiss = { searchOpen = false },
            )
        }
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

private fun categoryTint(
    category: MapData.PlaceCategory,
    primary: Color,
    secondary: Color,
    tertiary: Color,
): Color = when (category) {
    MapData.PlaceCategory.ATTRACTION -> primary
    MapData.PlaceCategory.METRO -> primary
    MapData.PlaceCategory.CAFE -> tertiary
    MapData.PlaceCategory.PARK -> secondary
    MapData.PlaceCategory.SHOP -> tertiary
    MapData.PlaceCategory.MUSEUM -> tertiary
    MapData.PlaceCategory.STATION -> primary
    MapData.PlaceCategory.PHARMACY -> secondary
}

@Composable
private fun CategoryChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (selected) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = 0.95f),
        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
        label = "chipContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) scheme.onPrimary else scheme.onSurface,
        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
        label = "chipContent",
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content,
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun MapRoundButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = if (active) scheme.primaryContainer else scheme.surfaceContainerHigh.copy(alpha = 0.96f),
        contentColor = if (active) scheme.onPrimaryContainer else scheme.onSurface,
        shadowElevation = 4.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun PlacePreviewCard(
    place: MapData.MapPlace,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onRoute: () -> Unit,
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
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(place.category.icon(), contentDescription = null, modifier = Modifier.size(26.dp))
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, top = 1.dp),
                ) {
                    Text(
                        text = place.name,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${place.category.shortLabel()} · открыто до ${place.openUntil}",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LiveDot(label = "Топ")
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RatingPill(place.rating)
                InfoPill(icon = place.category.icon(), text = place.address)
            }
            if (place.description.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = place.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(14.dp))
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
                    contentPadding = PaddingValues(horizontal = 18.dp),
                ) {
                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Маршрут", style = MaterialTheme.typography.titleMediumEmphasized)
                }
                Surface(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(52.dp),
                    shape = CircleShape,
                    color = if (isFavorite) scheme.tertiaryContainer else scheme.secondaryContainer,
                    contentColor = if (isFavorite) scheme.onTertiaryContainer else scheme.onSecondaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = if (isFavorite) "Убрать из избранного" else "В избранное",
                        )
                    }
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
private fun StopPreviewCard(
    stopId: String,
    onOpenSchedule: () -> Unit,
    onClose: () -> Unit,
) {
    val stop = TransitData.stopById(stopId) ?: return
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
                        Icon(Icons.Rounded.DirectionsBus, contentDescription = null, modifier = Modifier.size(26.dp))
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, top = 1.dp),
                ) {
                    Text(stop.name, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${stop.district} · ${stop.modes.joinToString(" · ") { it.displayLabel() }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    "Офлайн-схема",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Онлайн-табло остановок, LIVE-карта транспорта и маршруты — в разделе «Транспорт».",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenSchedule,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                ) {
                    Icon(Icons.Rounded.DirectionsBus, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Открыть транспорт", style = MaterialTheme.typography.titleMediumEmphasized)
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
private fun NearbyCard(
    favorites: Set<String>,
    trafficOn: Boolean,
    onSelectPlace: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val suggestions = remember(favorites) {
        val ids = listOf("red-square", "zaryadye-park", "cafe-pushkin", "tretyakov-gallery", "gorky-park")
        val favoritesPlaces = favorites.mapNotNull { MapData.placeById(it) }.take(3)
        (favoritesPlaces + ids.mapNotNull { MapData.placeById(it) })
            .distinctBy { it.id }
            .take(5)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow.copy(alpha = 0.97f),
        contentColor = scheme.onSurface,
        shadowElevation = 8.dp,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(top = 14.dp, bottom = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (favorites.isEmpty()) "Рядом с вами" else "Ваши места и рядом",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    modifier = Modifier.weight(1f),
                )
                LiveDot(label = if (trafficOn) "Слой пробок включён" else "Слой пробок выключен")
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(suggestions, key = { it.id }) { place ->
                    val distance = remember(place.id) {
                        val units = hypot((place.x - USER_X).toDouble(), (place.y - USER_Y).toDouble())
                        val meters = units * 14.0
                        if (meters < 1000) "${(meters / 10).toInt() * 10} м" else "${"%.1f".format(meters / 1000).replace('.', ',')} км"
                    }
                    Surface(
                        onClick = { onSelectPlace(place.id) },
                        shape = RoundedCornerShape(20.dp),
                        color = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurface,
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                modifier = Modifier.size(34.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = scheme.primaryContainer,
                                contentColor = scheme.onPrimaryContainer,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(place.category.icon(), contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(Modifier.width(9.dp))
                            Column {
                                Text(
                                    text = place.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(132.dp),
                                )
                                Text(
                                    text = "$distance · ${place.category.shortLabel()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun trafficScore(): Int = 4
