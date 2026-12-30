package com.mapsd3.ui.yandex

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mapsd3.AppViewModel
import com.mapsd3.ui.components.InfoPill
import com.mapsd3.ui.components.ScreenHeader
import com.mapsd3.ui.components.pluralRu
import com.mapsd3.ui.map.MapStyleMode
import com.mapsd3.ui.map.resolveMapStyleMode
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.roundToInt

private val defaultOnlineDestination = OnlineEndpoint(
    id = "spb-palace-square",
    name = "Санкт-Петербург, Дворцовая площадь",
    address = "Россия, Санкт-Петербург",
    point = GeoPoint(59.9398, 30.3146),
)

private fun OnlineTravelMode.icon(): ImageVector = when (this) {
    OnlineTravelMode.DRIVING -> Icons.Rounded.DirectionsCar
    OnlineTravelMode.TRANSIT -> Icons.Rounded.DirectionsTransit
    OnlineTravelMode.WALKING -> Icons.Rounded.DirectionsWalk
}

private fun OnlineStepKind.icon(): ImageVector = when (this) {
    OnlineStepKind.START -> Icons.Rounded.Flag
    OnlineStepKind.STRAIGHT -> Icons.Rounded.ArrowUpward
    OnlineStepKind.LEFT -> Icons.Rounded.TurnLeft
    OnlineStepKind.RIGHT -> Icons.Rounded.TurnRight
    OnlineStepKind.SLIGHT_LEFT -> Icons.Rounded.TurnSlightLeft
    OnlineStepKind.SLIGHT_RIGHT -> Icons.Rounded.TurnSlightRight
    OnlineStepKind.TRANSIT -> Icons.Rounded.DirectionsTransit
    OnlineStepKind.WALK -> Icons.Rounded.DirectionsWalk
    OnlineStepKind.TRANSFER -> Icons.Rounded.SwapHoriz
    OnlineStepKind.ARRIVE -> Icons.Rounded.Place
}

/**
 * Online route planner powered by Yandex MapKit: driving, public transport and walking routes
 * between any two points in Russia, drawn on the real Yandex map.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnlineNavigatorScreen(
    vm: AppViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary.toArgbLong()
    val alternateColor = scheme.outline.toArgbLong()
    val routeController = remember { YandexRouteController() }
    val mapController = rememberYandexMapController()
    val density = LocalDensity.current
    val locationAccess = rememberLocationAccess()
    val inspection = LocalInspectionMode.current

    var from by remember {
        mutableStateOf(
            currentLocationEndpoint(fallbackName = "Москва, центр").let { endpoint ->
                // Even when the fallback point is used, keep the "my location" semantics so a later GPS fix updates it.
                if (YandexLocationHolder.lastPoint == null) {
                    OnlineEndpoint(
                        id = "my-location",
                        name = "Моё местоположение",
                        address = "Москва, центр · GPS уточняется",
                        point = moscowCenter,
                        isUserLocation = true,
                    )
                } else {
                    endpoint
                }
            },
        )
    }
    var to by remember { mutableStateOf(vm.pendingOnlineDestination ?: defaultOnlineDestination) }
    var modeName by rememberSaveable { mutableStateOf(OnlineTravelMode.DRIVING.name) }
    val mode = remember(modeName) { OnlineTravelMode.valueOf(modeName) }
    var pickerTarget by remember { mutableStateOf<String?>(null) }
    var routes by remember { mutableStateOf<List<OnlineRoute>>(emptyList()) }
    var selectedRouteId by rememberSaveable { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retryNonce by remember { mutableIntStateOf(0) }
    var activeRoute by remember { mutableStateOf<OnlineRoute?>(null) }

    val resolvedMapStyle = resolveMapStyleMode(vm.mapStyle, darkTheme)
    val night = resolvedMapStyle == MapStyleMode.NIGHT || resolvedMapStyle == MapStyleMode.RETRO || resolvedMapStyle == MapStyleMode.NEON

    DisposableEffect(Unit) {
        onDispose {
            routeController.cancel()
            vm.navigationActive = false
        }
    }

    // Destination passed from the online map / city card.
    LaunchedEffect(vm.pendingOnlineDestination) {
        val pending = vm.pendingOnlineDestination ?: return@LaunchedEffect
        to = pending
        vm.consumeOnlineDestination()
    }

    // Once location permission yields a real fix, update the "Моё местоположение" origin.
    LaunchedEffect(YandexLocationHolder.lastPoint) {
        val point = YandexLocationHolder.lastPoint ?: return@LaunchedEffect
        if (from.isUserLocation) {
            from = from.copy(
                name = "Моё местоположение",
                address = "Координаты получены с устройства",
                point = point,
            )
        }
    }

    LaunchedEffect(from.point, to?.point, modeName, retryNonce) {
        val destination = to
        if (destination == null) {
            loading = false
            return@LaunchedEffect
        }
        routes = emptyList()
        selectedRouteId = null
        error = null
        loading = true
        if (inspection) {
            // Design-time previews cannot reach Yandex servers; show representative sample routes.
            val sample = sampleOnlineRoutes(from, destination, mode)
            routes = sample
            selectedRouteId = sample.firstOrNull()?.id
            loading = false
            return@LaunchedEffect
        }
        routeController.buildRoutes(
            from = from,
            to = destination,
            mode = mode,
            onLoading = { loading = true },
            onRoutes = { result ->
                routes = result
                selectedRouteId = (result.firstOrNull { it.isRecommended } ?: result.firstOrNull())?.id
                loading = false
                error = null
            },
            onError = { message ->
                error = message
                loading = false
            },
        )
    }

    val selectedRoute = routes.firstOrNull { it.id == selectedRouteId } ?: routes.firstOrNull()

    // Fit the selected route on the Yandex map whenever it changes.
    LaunchedEffect(selectedRoute?.id, mapController.isReady, to?.point) {
        val route = selectedRoute ?: return@LaunchedEffect
        val bounds = boundsOf(route.points) ?: return@LaunchedEffect
        if (mapController.isReady) {
            mapController.fitBounds(
                bounds = bounds,
                paddingTopPx = with(density) { 64.dp.roundToPx() },
                paddingBottomPx = with(density) { 64.dp.roundToPx() },
                paddingSidePx = with(density) { 44.dp.roundToPx() },
            )
        }
    }

    val active = activeRoute
    if (active != null) {
        OnlineNavigationActiveView(
            route = active,
            from = from,
            to = to ?: defaultOnlineDestination,
            darkTheme = darkTheme,
            modifier = modifier.fillMaxSize(),
            onFinish = {
                activeRoute = null
                vm.navigationActive = false
            },
        )
        return
    }

    val markers = buildList {
        add(
            YandexMapMarker(
                id = "start",
                point = from.point,
                style = YandexMarkerStyle.START,
                title = from.name,
                showLabel = true,
                label = "А",
                tint = accent,
            ),
        )
        to?.let { destination ->
            add(
                YandexMapMarker(
                    id = "end",
                    point = destination.point,
                    style = YandexMarkerStyle.END,
                    title = destination.name,
                    showLabel = true,
                    label = "Б",
                    tint = scheme.tertiary.toArgbLong(),
                ),
            )
        }
    }
    val polylines = routes.map { route ->
        val isSelected = route.id == selectedRoute?.id
        YandexMapPolyline(
            id = route.id,
            points = route.points,
            color = if (isSelected) accent else alternateColor,
            width = if (isSelected) 8f else 6f,
            outlineColor = if (isSelected) (if (night) 0xFF0E1518 else 0xFFFFFFFF) else null,
            dashed = !isSelected,
            zIndex = if (isSelected) 20f else 10f,
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.surface)
            .statusBarsPadding(),
    ) {
        ScreenHeader(
            title = "Маршрут",
            subtitle = "Яндекс Маршруты · вся Россия",
            trailing = {
                Surface(
                    onClick = { vm.settingsOpen = true },
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurface,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Palette, contentDescription = "Оформление")
                    }
                }
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            OnlineEndpointsCard(
                from = from,
                to = to,
                onFromClick = { pickerTarget = "from" },
                onToClick = { pickerTarget = "to" },
                onSwap = {
                    val oldFrom = from
                    from = to ?: oldFrom
                    to = oldFrom.copy(isUserLocation = false, id = "swapped:${oldFrom.id}")
                },
            )
            Spacer(Modifier.height(12.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val modes = OnlineTravelMode.entries
                modes.forEachIndexed { index, travelMode ->
                    SegmentedButton(
                        selected = mode == travelMode,
                        onClick = { modeName = travelMode.name },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        label = { Text(travelMode.label, maxLines = 1, style = MaterialTheme.typography.labelLarge) },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            when {
                to == null -> OnlineEmptyDestinationCard(onPick = { pickerTarget = "to" })
                loading -> OnlineRoutesLoadingCard()
                error != null -> OnlineRoutesErrorCard(
                    message = error ?: "Не удалось построить маршрут",
                    onRetry = { retryNonce++ },
                )
                selectedRoute != null -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        routes.forEachIndexed { index, route ->
                            OnlineRouteOptionCard(
                                route = route,
                                index = index,
                                selected = route.id == selectedRoute.id,
                                onClick = { selectedRouteId = route.id },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(32.dp),
                        color = scheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
                        shadowElevation = 2.dp,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                                .clip(RoundedCornerShape(32.dp)),
                        ) {
                            YandexMap(
                                controller = mapController,
                                modifier = Modifier.fillMaxSize(),
                                markers = markers,
                                polylines = polylines,
                                showUserLocation = locationAccess.granted,
                                showTraffic = mode == OnlineTravelMode.DRIVING && vm.trafficOnMap,
                                nightMode = night,
                                accentColor = accent,
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                InfoPill(
                                    icon = mode.icon(),
                                    text = "${selectedRoute.distanceText} · ${selectedRoute.durationText}",
                                    container = scheme.surfaceContainerLowest.copy(alpha = 0.94f),
                                )
                                Spacer(Modifier.weight(1f))
                                InfoPill(
                                    icon = Icons.Rounded.Navigation,
                                    text = "Яндекс Маршруты",
                                    container = scheme.primaryContainer.copy(alpha = 0.95f),
                                    content = scheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            activeRoute = selectedRoute
                            vm.navigationActive = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp),
                        shape = RoundedCornerShape(29.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                    ) {
                        Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Начать маршрут", style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.weight(1f))
                        Text("≈ ${selectedRoute.durationText}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(16.dp))
                    OnlineStepsCard(route = selectedRoute)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Маршрут, время и расстояние рассчитаны Яндекс Маршрутами. Дорожная ситуация и расписание могут меняться.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (pickerTarget != null) {
        val target = pickerTarget
        OnlineSearchSheet(
            title = if (target == "from") "Откуда поедем?" else "Куда поедем?",
            subtitle = "Поиск по России · Яндекс Карты",
            onSelect = { place ->
                val endpoint = OnlineEndpoint(
                    id = place.id,
                    name = place.name,
                    address = place.address,
                    point = place.point,
                )
                if (target == "from") from = endpoint else to = endpoint
                pickerTarget = null
            },
            onDismiss = { pickerTarget = null },
            onUseMyLocation = if (target == "from") {
                {
                    pickerTarget = null
                    from = OnlineEndpoint(
                        id = "my-location",
                        name = "Моё местоположение",
                        address = "Определяем координаты…",
                        point = YandexLocationHolder.lastPoint ?: moscowCenter,
                        isUserLocation = true,
                    )
                    locationAccess.request()
                }
            } else {
                null
            },
            myLocationAvailable = locationAccess.granted,
        )
    }
}

@Composable
private fun OnlineEndpointsCard(
    from: OnlineEndpoint,
    to: OnlineEndpoint?,
    onFromClick: () -> Unit,
    onToClick: () -> Unit,
    onSwap: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                OnlineEndpointRow(
                    label = "Откуда",
                    endpoint = from,
                    dotColor = scheme.primary,
                    dotContent = scheme.onPrimary,
                    letter = "А",
                    onClick = onFromClick,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 50.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                    thickness = 1.dp,
                    color = scheme.outlineVariant,
                )
                OnlineEndpointRow(
                    label = "Куда",
                    endpoint = to,
                    dotColor = scheme.tertiary,
                    dotContent = scheme.onTertiary,
                    letter = "Б",
                    onClick = onToClick,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = onSwap,
                modifier = Modifier.size(46.dp),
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
}

@Composable
private fun OnlineEndpointRow(
    label: String,
    endpoint: OnlineEndpoint?,
    dotColor: Color,
    dotContent: Color,
    letter: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                color = dotColor,
                contentColor = dotContent,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(letter, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                Text(
                    text = endpoint?.name ?: "Выберите место",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = if (endpoint == null) scheme.onSurfaceVariant else scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!endpoint?.address.isNullOrBlank()) {
                    Text(
                        text = endpoint?.address.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun OnlineEmptyDestinationCard(onPick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("Куда поедем?", style = MaterialTheme.typography.titleLargeEmphasized)
            Spacer(Modifier.height(4.dp))
            Text(
                "Найдите город, адрес или достопримечательность в любой точке России.",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onPick, shape = RoundedCornerShape(50)) {
                Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Указать место", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnlineRoutesLoadingCard() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ContainedLoadingIndicator()
            Spacer(Modifier.height(14.dp))
            Text("Строим маршрут в Яндекс Картах…", style = MaterialTheme.typography.titleMediumEmphasized)
            Text(
                "Учитываем дороги, транспорт и пробки",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnlineRoutesErrorCard(message: String, onRetry: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(18.dp),
                color = scheme.errorContainer,
                contentColor = scheme.onErrorContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Маршрут не построен", style = MaterialTheme.typography.titleLargeEmphasized)
            Spacer(Modifier.height(4.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = onRetry, shape = RoundedCornerShape(50)) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Повторить", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
    }
}

@Composable
private fun OnlineRouteOptionCard(
    route: OnlineRoute,
    index: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        selected = selected,
        modifier = Modifier.width(226.dp),
        shape = RoundedCornerShape(24.dp),
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainerLow,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) scheme.primary else scheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (selected) scheme.primary else scheme.secondaryContainer,
                contentColor = if (selected) scheme.onPrimary else scheme.onSecondaryContainer,
            ) {
                Text(
                    text = if (route.isRecommended) "Рекомендуем" else "Вариант ${index + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(9.dp))
            Text(route.title, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(route.durationText, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                Text(
                    route.distanceText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) scheme.onPrimaryContainer.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Text(
                route.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) scheme.onPrimaryContainer.copy(alpha = 0.78f) else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OnlineStepsCard(route: OnlineRoute) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Детали маршрута", style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.weight(1f))
                InfoPill(
                    icon = Icons.Rounded.Navigation,
                    text = "${route.steps.size} ${pluralRu(route.steps.size, "шаг", "шага", "шагов")}",
                )
            }
            Spacer(Modifier.height(14.dp))
            route.steps.forEachIndexed { index, step ->
                Row(verticalAlignment = Alignment.Top) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            modifier = Modifier.size(42.dp),
                            shape = RoundedCornerShape(15.dp),
                            color = if (index == 0) scheme.primary else scheme.secondaryContainer,
                            contentColor = if (index == 0) scheme.onPrimary else scheme.onSecondaryContainer,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(step.icon.icon(), contentDescription = null, modifier = Modifier.size(21.dp))
                            }
                        }
                        if (index < route.steps.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(22.dp)
                                    .background(scheme.outlineVariant),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 2.dp, bottom = if (index < route.steps.lastIndex) 12.dp else 0.dp),
                    ) {
                        Text(step.instruction, style = MaterialTheme.typography.titleSmallEmphasized)
                        if (step.detail.isNotBlank()) {
                            Text(
                                step.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Active navigation simulation along the Yandex route geometry
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OnlineNavigationActiveView(
    route: OnlineRoute,
    from: OnlineEndpoint,
    to: OnlineEndpoint,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    onFinish: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary.toArgbLong()
    val controller = rememberYandexMapController()
    val density = LocalDensity.current
    val locationAccess = rememberLocationAccess()
    var progress by remember { mutableFloatStateOf(0f) }
    var stepIndex by remember { mutableIntStateOf(0) }
    val steps = route.steps
    val step = steps.getOrElse(stepIndex) { steps.last() }
    val arrived = progress >= 0.999f
    val night = when {
        darkTheme -> true
        else -> false
    }

    BackHandler(onBack = onFinish)

    LaunchedEffect(route.id) {
        while (progress < 1f) {
            delay(130)
            progress = (progress + 0.0036f).coerceAtMost(1f)
        }
    }
    LaunchedEffect(progress) {
        val computed = (progress * steps.size).toInt().coerceIn(0, steps.lastIndex)
        if (computed != stepIndex) stepIndex = computed
    }

    val mePoint = remember(progress, route.id) { geoPointAlong(route.points, progress) }
    val bucket = (progress * 24).toInt()
    val followPoint = remember(bucket, route.id) { geoPointAlong(route.points, (bucket / 24f + 0.02f).coerceAtMost(1f)) }

    LaunchedEffect(bucket, controller.isReady, route.id) {
        if (controller.isReady) {
            controller.moveTo(followPoint, zoom = 15.5f, animate = true)
        }
    }
    LaunchedEffect(controller.isReady) {
        if (controller.isReady) {
            controller.moveTo(geoPointAlong(route.points, 0.02f), zoom = 15.5f, animate = false)
        }
    }

    val startColor = accent
    val markers = buildList {
        add(
            YandexMapMarker(
                id = "me",
                point = mePoint,
                style = YandexMarkerStyle.START,
                label = "Я",
                tint = accent,
                title = "Вы здесь",
                showLabel = false,
                zIndex = 100f,
            ),
        )
        add(
            YandexMapMarker(
                id = "dest",
                point = to.point,
                style = YandexMarkerStyle.END,
                title = to.name,
                showLabel = true,
                label = "Б",
                tint = scheme.tertiary.toArgbLong(),
            ),
        )
    }
    val polylines = listOf(
        YandexMapPolyline(
            id = "active-route",
            points = route.points,
            color = startColor,
            width = 8f,
            outlineColor = if (night) 0xFF0E1518 else 0xFFFFFFFF,
            zIndex = 20f,
        ),
    )

    Box(modifier = modifier.background(scheme.surface)) {
        YandexMap(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
            markers = markers,
            polylines = polylines,
            showUserLocation = false,
            showTraffic = route.mode == OnlineTravelMode.DRIVING,
            nightMode = night,
            accentColor = accent,
            // Move the built-in Yandex logo/copyright below the top instruction card, above the bottom card.
            logoPosition = MapLogoPosition(
                horizontal = com.yandex.mapkit.logo.HorizontalAlignment.LEFT,
                vertical = com.yandex.mapkit.logo.VerticalAlignment.TOP,
                horizontalPaddingDp = 16,
                verticalPaddingDp = 260,
            ),
        )

        // Top instruction card.
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            shadowElevation = 12.dp,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier.size(50.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (arrived) Icons.Rounded.Navigation else step.icon.icon(),
                                contentDescription = null,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (arrived) "Прибытие" else "Шаг ${stepIndex + 1} из ${steps.size} · Яндекс Маршруты",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (arrived) "Вы на месте!" else step.instruction,
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (step.detail.isNotBlank() && !arrived) {
                        Surface(shape = RoundedCornerShape(50), color = scheme.primary, contentColor = scheme.onPrimary) {
                            Text(
                                text = step.detail.substringBefore(" · "),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = scheme.primary,
                    trackColor = scheme.primary.copy(alpha = 0.2f),
                )
            }
        }

        // Bottom trip card.
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = scheme.surfaceContainerLow,
            contentColor = scheme.onSurface,
            shadowElevation = 12.dp,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        val remainingMin = ceil(route.durationMinutes * (1f - progress)).toInt().coerceAtLeast(0)
                        Text(
                            text = if (arrived) "Вы прибыли" else "Осталось $remainingMin мин",
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                        )
                        Text(
                            text = if (arrived) {
                                "Маршрут в «${to.name}» завершён"
                            } else {
                                "${formatKm(route.distanceKm * (1.0 - progress))} · ${from.name} → ${to.name}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    FilledTonalButton(
                        onClick = onFinish,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Завершить", style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                }
                val nextStep = steps.getOrNull(stepIndex + 1)
                if (nextStep != null && !arrived) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurface,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(nextStep.icon.icon(), contentDescription = null, modifier = Modifier.size(20.dp), tint = scheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Затем", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                                Text(
                                    text = nextStep.instruction,
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Representative route shapes used only inside Android Studio @Preview (no network / MapKit calls). */
private fun sampleOnlineRoutes(from: OnlineEndpoint, to: OnlineEndpoint, mode: OnlineTravelMode): List<OnlineRoute> {
    val directKm = polylineLengthKm(listOf(from.point, to.point)).coerceAtLeast(0.4)
    fun curve(variant: Int): List<GeoPoint> {
        val dLat = to.point.lat - from.point.lat
        val dLon = to.point.lon - from.point.lon
        val bend = when (variant) {
            0 -> 0.07
            1 -> -0.11
            else -> 0.02
        }
        return (0..18).map { i ->
            val t = i / 18.0
            val arc = kotlin.math.sin(t * Math.PI) * bend
            GeoPoint(
                lat = from.point.lat + dLat * t - dLon * arc,
                lon = from.point.lon + dLon * t + dLat * arc * 1.15,
            )
        }
    }
    fun route(
        index: Int,
        title: String,
        subtitle: String,
        minutes: Int,
        km: Double,
        steps: List<OnlineRouteStep>,
        transfers: Int = 0,
    ): OnlineRoute = OnlineRoute(
        id = "preview-${mode.name}-$index",
        mode = mode,
        title = title,
        subtitle = subtitle,
        durationMinutes = minutes,
        durationText = if (minutes >= 60) "${minutes / 60} ч ${minutes % 60} мин" else "$minutes мин",
        distanceKm = km,
        distanceText = formatKm(km),
        points = curve(index),
        steps = steps,
        transfers = transfers,
        isRecommended = index == 0,
    )
    val start = OnlineRouteStep("Начните движение: ${from.name}", "Яндекс Маршруты", OnlineStepKind.START)
    val arrive = OnlineRouteStep("Вы прибыли: ${to.name}", "Конец маршрута", OnlineStepKind.ARRIVE)
    return when (mode) {
        OnlineTravelMode.DRIVING -> listOf(
            route(
                index = 0,
                title = "Быстрый маршрут",
                subtitle = "С учётом пробок",
                minutes = (directKm * 1.16 / 78.0 * 60).roundToInt().coerceAtLeast(3),
                km = directKm * 1.16,
                steps = listOf(
                    start,
                    OnlineRouteStep("Выезжайте на Тверскую улицу", "2,1 км", OnlineStepKind.STRAIGHT),
                    OnlineRouteStep("Поверните направо на Садовое кольцо", "3,4 км", OnlineStepKind.RIGHT),
                    OnlineRouteStep("Плавно перестройтесь на Ленинградский проспект", "8,2 км", OnlineStepKind.SLIGHT_LEFT),
                    OnlineRouteStep("Поверните налево к цели", "600 м", OnlineStepKind.LEFT),
                    arrive,
                ),
            ),
            route(
                index = 1,
                title = "Вариант 2",
                subtitle = "Свободно",
                minutes = (directKm * 1.3 / 68.0 * 60).roundToInt().coerceAtLeast(4),
                km = directKm * 1.3,
                steps = listOf(
                    start,
                    OnlineRouteStep("Следуйте по набережной", "6,1 км", OnlineStepKind.STRAIGHT),
                    OnlineRouteStep("Поверните налево на ТТК", "9,4 км", OnlineStepKind.LEFT),
                    OnlineRouteStep("Съезд к центру города", "1,2 км", OnlineStepKind.SLIGHT_RIGHT),
                    arrive,
                ),
            ),
        )

        OnlineTravelMode.TRANSIT -> listOf(
            route(
                index = 0,
                title = "Пересадок: 1",
                subtitle = "Пешком 650 м",
                minutes = (directKm * 1.22 / 58.0 * 60).roundToInt().coerceAtLeast(12) + 9,
                km = directKm * 1.22,
                transfers = 1,
                steps = listOf(
                    start,
                    OnlineRouteStep("Пешком до станции метро", "6 мин", OnlineStepKind.WALK),
                    OnlineRouteStep("Метро 5", "В пути 14 мин", OnlineStepKind.TRANSIT),
                    OnlineRouteStep("Переход", "3 мин", OnlineStepKind.TRANSFER),
                    OnlineRouteStep("Автобус м1", "В пути 18 мин", OnlineStepKind.TRANSIT),
                    OnlineRouteStep("Пешком до цели", "4 мин", OnlineStepKind.WALK),
                    arrive,
                ),
            ),
            route(
                index = 1,
                title = "Пересадок: 2",
                subtitle = "Пешком 400 м",
                minutes = (directKm * 1.3 / 52.0 * 60).roundToInt().coerceAtLeast(14) + 14,
                km = directKm * 1.3,
                transfers = 2,
                steps = listOf(
                    start,
                    OnlineRouteStep("Пешком до остановки", "4 мин", OnlineStepKind.WALK),
                    OnlineRouteStep("Трамвай 3", "В пути 11 мин", OnlineStepKind.TRANSIT),
                    OnlineRouteStep("Переход", "2 мин", OnlineStepKind.TRANSFER),
                    OnlineRouteStep("Метро 2", "В пути 16 мин", OnlineStepKind.TRANSIT),
                    OnlineRouteStep("Переход", "3 мин", OnlineStepKind.TRANSFER),
                    OnlineRouteStep("Электробус т34", "В пути 12 мин", OnlineStepKind.TRANSIT),
                    arrive,
                ),
            ),
        )

        OnlineTravelMode.WALKING -> listOf(
            route(
                index = 0,
                title = "Пеший маршрут",
                subtitle = "По тротуарам и переходам",
                minutes = (directKm * 1.12 / 4.8 * 60).roundToInt().coerceAtLeast(2),
                km = directKm * 1.12,
                steps = listOf(
                    start,
                    OnlineRouteStep("Идите прямо по бульвару", "800 м", OnlineStepKind.STRAIGHT),
                    OnlineRouteStep("Поверните налево на перекрёстке", "450 м", OnlineStepKind.LEFT),
                    OnlineRouteStep("Перейдите по пешеходному переходу", "120 м", OnlineStepKind.SLIGHT_RIGHT),
                    OnlineRouteStep("Поверните направо к цели", "260 м", OnlineStepKind.RIGHT),
                    arrive,
                ),
            ),
        )
    }
}

/** Linear interpolation along a geographic polyline by cumulative distance. */
fun geoPointAlong(points: List<GeoPoint>, fraction: Float): GeoPoint {
    if (points.isEmpty()) return moscowCenter
    if (points.size == 1) return points[0]
    val clamped = fraction.coerceIn(0f, 1f)
    val lengths = points.zipWithNext { a, b ->
        val dLat = b.lat - a.lat
        // Longitude degrees get shorter towards the poles; scale by cos(mid-latitude) so progress
        // along the route is proportional to real ground distance, not raw degrees.
        val dLon = (b.lon - a.lon) * Math.cos(Math.toRadians((a.lat + b.lat) / 2.0))
        kotlin.math.hypot(dLat, dLon)
    }
    val total = lengths.sum().coerceAtLeast(1e-12)
    var target = clamped * total
    for (i in lengths.indices) {
        val len = lengths[i]
        if (target <= len || i == lengths.lastIndex) {
            val t = if (len <= 0.0) 0f else (target / len).toFloat().coerceIn(0f, 1f)
            val a = points[i]
            val b = points[i + 1]
            return GeoPoint(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t)
        }
        target -= len
    }
    return points.last()
}
