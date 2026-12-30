package com.mapsd3.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mapsd3.AppViewModel
import com.mapsd3.geo.GeoLatLon
import com.mapsd3.geo.GeoMode
import com.mapsd3.geo.GeoRepository
import com.mapsd3.geo.GeoResult
import com.mapsd3.geo.GeoRoute
import com.mapsd3.geo.GeoStep
import com.mapsd3.navigation.RouteTracker
import com.mapsd3.ui.components.BrandMark
import com.mapsd3.ui.components.InfoPill
import com.mapsd3.ui.map.MapStyleMode
import com.mapsd3.ui.map.OssMapStyleSpec
import com.mapsd3.ui.map.ossMapStyleSpec
import com.mapsd3.ui.oss.CompassMapButton
import com.mapsd3.ui.oss.OssAttributionPill
import com.mapsd3.ui.oss.OssBounds
import com.mapsd3.ui.oss.OssMap
import com.mapsd3.ui.oss.OssMapMarker
import com.mapsd3.ui.oss.OssMapPolyline
import com.mapsd3.ui.oss.rememberGeoRepository
import com.mapsd3.ui.oss.rememberOssMapController
import com.mapsd3.ui.yandex.GeoPoint
import com.mapsd3.ui.yandex.OnlineNavigationActiveView
import com.mapsd3.ui.yandex.OnlineRoute
import com.mapsd3.ui.yandex.OnlineRouteStep
import com.mapsd3.ui.yandex.OnlineStepKind
import com.mapsd3.ui.yandex.OnlineTravelMode
import com.mapsd3.ui.yandex.geoPointAlong
import com.mapsd3.ui.yandex.moscowCenter
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * OSS route planner: Photon/Nominatim endpoints, Valhalla routes with OSRM fallback,
 * OTP2 transit with honest schedule-only degradation. Uses MapLibre for the map.
 */
@Composable
fun OssNavigatorScreen(
    vm: AppViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    repository: GeoRepository = rememberGeoRepository(),
) {
    val scheme = MaterialTheme.colorScheme
    val inspection = LocalInspectionMode.current
    val controller = rememberOssMapController()
    val locationAccess = rememberOssLocationAccess()
    val density = LocalDensity.current

    var from by remember {
        mutableStateOf(
            OssEndpoint(
                id = "my-location",
                name = "Моё местоположение",
                address = "Москва, центр · координаты уточняются",
                point = GeoLatLon(moscowCenter.lat, moscowCenter.lon),
                isUserLocation = true,
            ),
        )
    }
    var to by remember { mutableStateOf<OssEndpoint?>(vm.pendingOnlineDestination?.toOssEndpoint()) }
    var modeName by rememberSaveable { mutableStateOf(OssTravelMode.CAR.name) }
    val mode = remember(modeName) { OssTravelMode.valueOf(modeName) }
    var pickerTarget by remember { mutableStateOf<String?>(null) }
    var routes by remember { mutableStateOf<List<GeoRoute>>(emptyList()) }
    var selectedRouteId by rememberSaveable { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var degradedReason by remember { mutableStateOf<String?>(null) }
    var retryNonce by remember { mutableIntStateOf(0) }
    var activeRoute by remember { mutableStateOf<GeoRoute?>(null) }
    var pendingFromLocation by remember { mutableStateOf(false) }

    val styleSpec = remember(vm.mapStyle, darkTheme) { ossMapStyleSpec(vm.mapStyle, darkTheme) }
    val night = styleSpec.night

    DisposableEffect(Unit) {
        onDispose { vm.navigationActive = false }
    }

    // Destination passed from the OSS map / city card.
    LaunchedEffect(vm.pendingOnlineDestination) {
        val pending = vm.pendingOnlineDestination ?: return@LaunchedEffect
        to = pending.toOssEndpoint()
        vm.consumeOnlineDestination()
    }

    // Real device coordinates replace the "my location" placeholder.
    LaunchedEffect(OssLocationHolder.lastPoint, locationAccess.granted) {
        val point = OssLocationHolder.lastPoint ?: return@LaunchedEffect
        if (from.isUserLocation) {
            from = from.copy(
                name = "Моё местоположение",
                address = "Координаты получены с устройства",
                point = point,
            )
        }
        if (pendingFromLocation) {
            pendingFromLocation = false
            from = from.copy(
                name = "Моё местоположение",
                address = "Координаты получены с устройства",
                point = point,
                isUserLocation = true,
            )
        }
    }

    LaunchedEffect(from.point, to?.point, modeName, retryNonce, inspection) {
        val destination = to
        if (destination == null) {
            routes = emptyList()
            selectedRouteId = null
            loading = false
            error = null
            degradedReason = null
            return@LaunchedEffect
        }
        loading = true
        error = null
        degradedReason = null
        if (inspection) {
            val sample = sampleOssRoutes(from, destination, mode)
            routes = sample
            selectedRouteId = sample.firstOrNull()?.id
            degradedReason = sample.firstOrNull()?.takeIf { it.degraded }?.degradationReason
            loading = false
            return@LaunchedEffect
        }
        val outcome = if (mode == OssTravelMode.TRANSIT) {
            repository.transit(from.point, destination.point)
        } else {
            repository.route(from.point, destination.point, mode.toGeoMode())
        }
        when (outcome) {
            is GeoResult.Success -> {
                routes = outcome.value
                selectedRouteId = (outcome.value.firstOrNull())?.id
                degradedReason = when {
                    outcome.value.any { it.degraded } -> outcome.value.firstOrNull { it.degradationReason != null }?.degradationReason
                    outcome.degraded -> outcome.reason
                    else -> null
                }
                error = null
            }
            is GeoResult.Failure -> {
                routes = emptyList()
                selectedRouteId = null
                error = outcome.message
            }
        }
        loading = false
    }

    val selectedRoute = routes.firstOrNull { it.id == selectedRouteId } ?: routes.firstOrNull()

    // Fit the selected route on the MapLibre map.
    LaunchedEffect(selectedRoute?.id, controller.isReady, to?.point) {
        val route = selectedRoute ?: return@LaunchedEffect
        val bounds = OssBounds.of(route.geometry) ?: return@LaunchedEffect
        if (controller.isReady) {
            controller.fitBounds(bounds, paddingPx = with(density) { 64.dp.roundToPx() })
        }
    }

    val active = activeRoute
    if (active != null) {
        OssNavigationActiveView(
            route = active,
            from = from,
            to = to ?: from,
            styleSpec = styleSpec,
            locationAccess = locationAccess,
            onFinish = {
                activeRoute = null
                vm.navigationActive = false
            },
        )
        return
    }

    val accent = scheme.primary.toArgb().toLong() and 0xFFFFFFFFL
    val alternate = scheme.outline.toArgb().toLong() and 0xFFFFFFFFL
    val markers = buildList {
        add(
            OssMapMarker(
                id = "start",
                lat = from.point.lat,
                lon = from.point.lon,
                label = "А",
                color = accent,
                title = from.name,
            ),
        )
        to?.let { destination ->
            add(
                OssMapMarker(
                    id = "end",
                    lat = destination.point.lat,
                    lon = destination.point.lon,
                    label = "Б",
                    color = scheme.tertiary.toArgb().toLong() and 0xFFFFFFFFL,
                    title = destination.name,
                ),
            )
        }
    }
    val polylines = routes.map { route ->
        val isSelected = route.id == selectedRoute?.id
        OssMapPolyline(
            id = route.id,
            points = route.geometry,
            color = if (isSelected) accent else alternate,
            width = if (isSelected) 8f else 5f,
            outlineColor = if (isSelected) (if (night) 0xFF0E1518 else 0xFFFFFFFF) else null,
        )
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
            onMapTap = {},
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandMark(size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Маршрут", style = MaterialTheme.typography.titleLargeEmphasized, color = scheme.onSurface)
                    Text(
                        "OpenStreetMap · Valhalla / OSRM · OTP / GTFS",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MapRoundButton(
                    icon = Icons.Rounded.Palette,
                    contentDescription = "Оформление",
                    onClick = { vm.settingsOpen = true },
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerLow.copy(alpha = 0.97f),
                contentColor = scheme.onSurface,
                shadowElevation = 8.dp,
                tonalElevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        OssEndpointRow(
                            badge = "А",
                            badgeColor = scheme.primary,
                            label = "Откуда",
                            endpoint = from,
                            onClick = { pickerTarget = "from" },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 54.dp, top = 2.dp, bottom = 2.dp)
                                .height(1.dp)
                                .background(scheme.outlineVariant),
                        )
                        OssEndpointRow(
                            badge = "Б",
                            badgeColor = scheme.tertiary,
                            label = "Куда",
                            endpoint = to,
                            onClick = { pickerTarget = "to" },
                        )
                    }
                    Surface(
                        onClick = {
                            val oldFrom = from
                            val target = to
                            if (target != null) {
                                from = target.copy(isUserLocation = false)
                                to = oldFrom.copy(isUserLocation = false)
                            }
                        },
                        modifier = Modifier.size(44.dp),
                        shape = CircleShape,
                        color = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = "Поменять местами")
                        }
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val modes = OssTravelMode.entries
                modes.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = mode == item,
                        onClick = { modeName = item.name },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        icon = {
                            Icon(
                                imageVector = when (item) {
                                    OssTravelMode.CAR -> Icons.Rounded.DirectionsCar
                                    OssTravelMode.TRANSIT -> Icons.Rounded.DirectionsTransit
                                    OssTravelMode.FOOT -> Icons.Rounded.DirectionsWalk
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        label = { Text(item.label, maxLines = 1, style = MaterialTheme.typography.labelLarge) },
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
                .padding(top = 230.dp, bottom = 230.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompassMapButton(
                bearingDegrees = controller.cameraBearing,
                onClick = { controller.resetNorth() },
            )
            MapRoundButton(Icons.Rounded.Add, "Приблизить") { controller.zoomBy(1f) }
            MapRoundButton(Icons.Rounded.Remove, "Отдалить") { controller.zoomBy(-1f) }
            MapRoundButton(Icons.Rounded.Navigation, "К маршруту") {
                selectedRoute?.let { route -> OssBounds.of(route.geometry)?.let { controller.fitBounds(it, 64) } }
            }
        }

        OssAttributionPill(
            text = styleSpec.attribution,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = if (selectedRoute != null) 250.dp else 12.dp),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            AnimatedContent(
                targetState = when {
                    to == null -> "empty"
                    loading -> "loading"
                    error != null -> "error"
                    selectedRoute != null -> "route:${selectedRoute.id}"
                    else -> "empty"
                },
                transitionSpec = {
                    (slideInVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 3 } + fadeIn()) togetherWith
                        (slideOutVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 4 } + fadeOut())
                },
                label = "ossRouteCard",
            ) { key ->
                when {
                    key == "loading" -> OssLoadingCard()
                    key == "error" -> OssRouteErrorCard(
                        message = error.orEmpty(),
                        onRetry = { retryNonce++ },
                    )
                    key.startsWith("route:") && selectedRoute != null -> OssRouteCard(
                        route = selectedRoute,
                        mode = mode,
                        from = from,
                        to = to ?: from,
                        degradedReason = degradedReason,
                        onStart = {
                            vm.navigationActive = true
                            activeRoute = selectedRoute
                            if (!locationAccess.granted) locationAccess.request()
                        },
                    )
                    else -> OssEmptyRouteCard()
                }
            }
        }
    }

    val target = pickerTarget
    if (target != null) {
        OssPlaceSearchSheet(
            title = if (target == "from") "Откуда" else "Куда",
            subtitle = "Photon / Nominatim · OpenStreetMap",
            initialQuery = "",
            search = { query ->
                repository.search(
                    query = query,
                    limit = 10,
                    bias = (if (target == "from") from.point else to?.point)
                        ?: GeoLatLon(moscowCenter.lat, moscowCenter.lon),
                )
            },
            onSelect = { place ->
                val endpoint = place.toOssEndpoint()
                if (target == "from") from = endpoint else to = endpoint
                pickerTarget = null
            },
            onDismiss = { pickerTarget = null },
            onSelectCity = { city ->
                val endpoint = OssEndpoint(
                    id = "city:${city.name}",
                    name = city.name,
                    address = city.region,
                    point = GeoLatLon(city.point.lat, city.point.lon),
                )
                if (target == "from") from = endpoint else to = endpoint
                pickerTarget = null
            },
            onUseMyLocation = {
                val endpoint = OssEndpoint(
                    id = "my-location",
                    name = "Моё местоположение",
                    address = "Определяем координаты…",
                    point = OssLocationHolder.lastPoint ?: from.point,
                    isUserLocation = true,
                )
                if (target == "from") from = endpoint else to = endpoint
                pendingFromLocation = target == "from"
                locationAccess.request()
                pickerTarget = null
            },
            myLocationAvailable = locationAccess.granted,
            previewPlaces = emptyList(),
        )
    }
}

@Composable
private fun OssEndpointRow(
    badge: String,
    badgeColor: Color,
    label: String,
    endpoint: OssEndpoint?,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = CircleShape,
            color = badgeColor,
            contentColor = Color.White,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(badge, style = MaterialTheme.typography.titleSmallEmphasized, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            Text(
                endpoint?.name ?: "Выберите место",
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = if (endpoint == null) scheme.onSurfaceVariant else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (endpoint != null && endpoint.address.isNotBlank()) {
                Text(endpoint.address, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun OssLoadingCard() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        shadowElevation = 12.dp,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Строим маршрут в OpenStreetMap…", style = MaterialTheme.typography.titleMediumEmphasized)
                Text("Valhalla / OSRM · Photon / Nominatim", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun OssEmptyRouteCard() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        shadowElevation = 12.dp,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("Куда поедем?", style = MaterialTheme.typography.titleLargeEmphasized)
            Spacer(Modifier.height(4.dp))
            Text(
                "Выберите пункт назначения — маршрут построится через OSS-сервисы OpenStreetMap. Трафик в OSS-режиме отключён.",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OssRouteErrorCard(message: String, onRetry: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val isTransitUnavailable = message.contains("otp_not_configured") || message.contains("otp_unavailable") || message.contains("OTP")
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        shadowElevation = 12.dp,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                if (isTransitUnavailable) "Общественный транспорт: онлайн-маршруты недоступны" else "Не удалось построить маршрут",
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (isTransitUnavailable) {
                    "Для онлайн-планирования нужен OTP2 (GEO_OTP_URL). Без него доступны LIVE-транспорт, прогнозы прибытия и остановки во вкладке «Транспорт»."
                } else {
                    "$message. Проверьте интернет или повторите попытку; при сбое Valhalla используется резервный OSRM."
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = onRetry,
                shape = RoundedCornerShape(24.dp),
                color = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Повторить", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
        }
    }
}

@Composable
private fun OssRouteCard(
    route: GeoRoute,
    mode: OssTravelMode,
    from: OssEndpoint,
    to: OssEndpoint,
    degradedReason: String?,
    onStart: () -> Unit,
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when (mode) {
                                OssTravelMode.CAR -> Icons.Rounded.DirectionsCar
                                OssTravelMode.TRANSIT -> Icons.Rounded.DirectionsTransit
                                OssTravelMode.FOOT -> Icons.Rounded.DirectionsWalk
                            },
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (route.degraded || degradedReason != null) "Резервный маршрут · ${route.source.uppercase()}" else "Маршрут · ${route.source.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${formatOssDuration(route.durationMinutes)} · ${String.format(java.util.Locale.US, "%.1f", route.distanceKm)} км",
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "${from.name} → ${to.name}",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (route.steps.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    route.steps.first().instruction,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (route.degraded || degradedReason != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = scheme.tertiaryContainer,
                    contentColor = scheme.onTertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        when {
                            degradedReason == "valhalla_fallback_osrm" -> "Valhalla недоступна — маршрут построен резервным OSRM (OpenStreetMap)."
                            degradedReason == "cache_stale" -> "Нет сети: показан сохранённый маршрут из кэша."
                            degradedReason == "cache_fallback" -> "Сервис недоступен: показан сохранённый маршрут из кэша."
                            else -> "Маршрут получен из резервного источника: ${degradedReason ?: route.source}."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onStart,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(27.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                ) {
                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Начать маршрут", style = MaterialTheme.typography.titleMediumEmphasized)
                }
                InfoPill(icon = Icons.Rounded.Public, text = "${route.steps.size} ${if (route.steps.size == 1) "шаг" else "шагов"}")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OssNavigationActiveView(
    route: GeoRoute,
    from: OssEndpoint,
    to: OssEndpoint,
    styleSpec: OssMapStyleSpec,
    locationAccess: OssLocationAccess,
    onFinish: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val controller = rememberOssMapController()
    val liveLocation = rememberOssLiveLocation(enabled = locationAccess.granted)
    val match = remember(route.id, liveLocation?.point) {
        liveLocation?.point?.let { point -> RouteTracker.match(route.geometry, point) }
    }
    val steps = remember(route) {
        route.steps.ifEmpty { listOf(GeoStep("Следуйте по маршруту", route.distanceKm * 1000)) }
    }
    val arrived = match != null && RouteTracker.isArrived(match)
    val offRoute = match != null && RouteTracker.isOffRoute(match)
    // Off-route fixes must not advance the route or show a fake 100% progress at an endpoint.
    val onRouteMatch = match?.takeIf { !RouteTracker.isOffRoute(it) }
    val progress = onRouteMatch?.progress ?: 0f
    val stepIndex = onRouteMatch?.let { RouteTracker.stepIndex(steps, it.progress) } ?: 0
    val step = steps.getOrElse(stepIndex) { steps.last() }
    val accent = scheme.primary.toArgb().toLong() and 0xFFFFFFFFL
    val muted = 0x668A94A0L

    BackHandler(onBack = onFinish)

    // Initial overview of the whole route; afterwards the camera follows real device fixes only.
    LaunchedEffect(route.id, controller.isReady) {
        if (controller.isReady) {
            OssBounds.of(route.geometry)?.let { bounds ->
                controller.fitBounds(bounds, paddingPx = 96)
            }
        }
    }
    var lastFollowedPoint by remember(route.id) { mutableStateOf<GeoLatLon?>(null) }
    LaunchedEffect(liveLocation?.point, controller.isReady) {
        val point = liveLocation?.point ?: return@LaunchedEffect
        val previous = lastFollowedPoint
        if (controller.isReady && (previous == null || RouteTracker.haversineMeters(previous, point) >= 12.0)) {
            lastFollowedPoint = point
            controller.moveTo(point.lat, point.lon, 16f, animate = true)
        }
    }

    val remainingMinutes = ceil((1f - progress) * route.durationMinutes).toInt().coerceAtLeast(0)
    val remainingKm = (1f - progress) * route.distanceKm
    val headerLabel = when {
        !locationAccess.granted -> "Нужна геолокация"
        liveLocation == null -> "Определяем местоположение…"
        arrived -> "Вы прибыли"
        offRoute -> "Вы вне маршрута"
        else -> "Шаг ${stepIndex + 1} из ${steps.size}"
    }
    val headerText = when {
        !locationAccess.granted -> "Разрешите доступ к геолокации"
        liveLocation == null -> "Ожидаем GPS или сеть"
        arrived -> "Прибытие: ${to.name}"
        offRoute -> "Вернитесь на линию маршрута"
        else -> step.instruction
    }
    val headerSubtitle = when {
        !locationAccess.granted -> "Навигация не начнётся, пока нет доступа к вашему местоположению"
        liveLocation == null -> "Маршрут показан целиком · ${route.source.uppercase()}"
        offRoute -> "До линии маршрута ≈ ${formatOssDistance(match!!.distanceToRouteMeters)}"
        else -> "OpenStreetMap · ${route.source.uppercase()} · ${from.name} → ${to.name}"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        OssMap(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
            markers = buildList {
                add(
                    OssMapMarker(
                        id = "end",
                        lat = to.point.lat,
                        lon = to.point.lon,
                        label = "Б",
                        color = scheme.tertiary.toArgb().toLong() and 0xFFFFFFFFL,
                        title = to.name,
                    ),
                )
                liveLocation?.let { fix ->
                    add(
                        OssMapMarker(
                            id = "me",
                            lat = fix.point.lat,
                            lon = fix.point.lon,
                            label = "Я",
                            color = accent,
                            title = "Вы здесь",
                        ),
                    )
                }
            },
            polylines = buildList {
                val remaining = onRouteMatch?.remainingGeometry?.takeIf { it.size >= 2 }
                if (remaining != null) {
                    add(
                        OssMapPolyline(
                            id = "${route.id}:base",
                            points = route.geometry,
                            color = muted,
                            width = 6f,
                        ),
                    )
                }
                add(
                    OssMapPolyline(
                        id = route.id,
                        points = remaining ?: route.geometry,
                        color = accent,
                        width = 8f,
                        outlineColor = if (styleSpec.night) 0xFF0E1518 else 0xFFFFFFFF,
                    ),
                )
            },
            styleUrl = styleSpec.styleUrl,
            styleJson = styleSpec.fallbackStyleJson,
            nightMode = styleSpec.night,
            onMapTap = {},
        )

        OssAttributionPill(
            text = styleSpec.attribution,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = 128.dp),
        )

        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = scheme.surfaceContainerLow.copy(alpha = 0.97f),
            contentColor = scheme.onSurface,
            shadowElevation = 12.dp,
            tonalElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(50.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.primary,
                    contentColor = scheme.onPrimary,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                arrived -> Icons.Rounded.Navigation
                                !locationAccess.granted || liveLocation == null -> Icons.Rounded.MyLocation
                                else -> Icons.Rounded.DirectionsCar
                            },
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        headerLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (offRoute) scheme.error else scheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        headerText,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        headerSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!locationAccess.granted) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            onClick = { locationAccess.request() },
                            shape = RoundedCornerShape(18.dp),
                            color = scheme.primary,
                            contentColor = scheme.onPrimary,
                        ) {
                            Text(
                                "Разрешить доступ",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = scheme.surfaceContainerLow.copy(alpha = 0.97f),
            contentColor = scheme.onSurface,
            shadowElevation = 12.dp,
            tonalElevation = 1.dp,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                !locationAccess.granted -> "Геолокация выключена"
                                liveLocation == null -> "Ожидание геолокации"
                                arrived -> "Прибытие"
                                else -> "Осталось ${formatOssDuration(remainingMinutes)}"
                            },
                            style = MaterialTheme.typography.titleLargeEmphasized,
                        )
                        Text(
                            text = when {
                                match == null -> "${formatOssKm(route.distanceKm)} км · ${route.source.uppercase()}"
                                offRoute -> "${formatOssKm(route.distanceKm)} км · ${route.source.uppercase()} · вне маршрута"
                                arrived -> "0 км · ${route.source.uppercase()}"
                                else -> "${formatOssKm(remainingKm)} км · ${route.source.uppercase()}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Button(onClick = onFinish, shape = RoundedCornerShape(26.dp), modifier = Modifier.height(50.dp)) {
                        Text(if (arrived) "Готово" else "Завершить", style = MaterialTheme.typography.titleSmallEmphasized)
                    }
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                )
            }
        }
    }
}

private fun formatOssKm(km: Double): String = String.format(java.util.Locale.US, "%.1f", km)

private fun formatOssDistance(meters: Double): String =
    if (meters >= 1000.0) "${formatOssKm(meters / 1000.0)} км" else "${meters.roundToInt()} м"

private fun OssTravelMode.toGeoMode(): GeoMode = when (this) {
    OssTravelMode.CAR -> GeoMode.CAR
    OssTravelMode.TRANSIT -> GeoMode.TRANSIT
    OssTravelMode.FOOT -> GeoMode.FOOT
}

private fun formatOssDuration(minutes: Int): String {
    if (minutes < 60) return "$minutes мин"
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0) "$h ч" else "$h ч $m мин"
}

/** Preview-only representative routes (no network in @Preview). */
private fun sampleOssRoutes(from: OssEndpoint, to: OssEndpoint, mode: OssTravelMode): List<GeoRoute> {
    val geometry = listOf(
        from.point,
        GeoLatLon((from.point.lat + to.point.lat) / 2 + 0.01, (from.point.lon + to.point.lon) / 2 - 0.01),
        to.point,
    )
    val km = kotlin.math.hypot(to.point.lat - from.point.lat, to.point.lon - from.point.lon) * 111.0
    val duration = when (mode) {
        OssTravelMode.CAR -> (km * 1.6).toInt().coerceAtLeast(4)
        OssTravelMode.TRANSIT -> (km * 2.6).toInt().coerceAtLeast(8)
        OssTravelMode.FOOT -> (km * 12.5).toInt().coerceAtLeast(3)
    }
    return listOf(
        GeoRoute(
            id = "preview:${mode.name}",
            mode = mode.toGeoMode(),
            distanceKm = km,
            durationMinutes = duration,
            summary = "Демо-превью маршрута",
            geometry = geometry,
            steps = listOf(
                GeoStep("Начните движение: ${from.name}", 800.0),
                GeoStep("Следуйте по маршруту OpenStreetMap", km * 700),
                GeoStep("Прибытие: ${to.name}", 0.0),
            ),
            source = "valhalla",
        ),
    )
}
