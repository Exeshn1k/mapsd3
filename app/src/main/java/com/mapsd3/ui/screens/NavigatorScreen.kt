package com.mapsd3.ui.screens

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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mapsd3.AppViewModel
import com.mapsd3.data.MapData
import com.mapsd3.ui.components.InfoPill
import com.mapsd3.ui.components.LiveDot
import com.mapsd3.ui.components.ScreenHeader
import com.mapsd3.ui.components.icon
import com.mapsd3.ui.components.pluralRu
import com.mapsd3.ui.map.CityMap
import com.mapsd3.ui.map.MapCameraState
import com.mapsd3.ui.map.MapMarker
import com.mapsd3.ui.map.MapMarkerKind
import com.mapsd3.ui.map.MapRenderStyle
import com.mapsd3.ui.map.MapRouteOverlay
import com.mapsd3.ui.map.rememberMapRenderStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.hypot
import kotlinx.coroutines.delay

/**
 * Entry point of the Route tab. OSS mode (Valhalla/OSRM + OTP/GTFS) is the default; legacy Yandex
 * Marshruty stay available only with GEO_PROVIDER=yandex and a MapKit key. Previews/offline use Canvas.
 */
@Composable
fun NavigatorScreen(
    vm: AppViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val inspection = LocalInspectionMode.current
    val useOss = !inspection && com.mapsd3.geo.GeoConfig.useOss && vm.onlineMapsEnabled
    val useYandex = !inspection && !com.mapsd3.geo.GeoConfig.useOss && com.mapsd3.ui.yandex.YandexConfig.hasApiKey && vm.onlineMapsEnabled
    when {
        useOss -> OssNavigatorScreen(vm = vm, darkTheme = darkTheme, modifier = modifier)
        useYandex -> com.mapsd3.ui.yandex.OnlineNavigatorScreen(vm = vm, darkTheme = darkTheme, modifier = modifier)
        else -> OfflineNavigatorScreen(vm = vm, darkTheme = darkTheme, modifier = modifier)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OfflineNavigatorScreen(
    vm: AppViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val style = rememberMapRenderStyle(scheme, darkTheme, vm.mapStyle)

    val defaultFrom = remember { MapData.placeById("red-square") ?: MapData.places.first() }
    val defaultTo = remember {
        MapData.placeById("zaryadye-park") ?: MapData.places.firstOrNull { it.id != defaultFrom.id } ?: defaultFrom
    }
    var fromId by rememberSaveable { mutableStateOf(defaultFrom.id) }
    var toId by rememberSaveable { mutableStateOf(defaultTo.id) }
    val from = MapData.placeById(fromId) ?: defaultFrom
    val to = MapData.placeById(toId) ?: defaultTo

    var modeName by rememberSaveable { mutableStateOf(MapData.NavTransport.CAR.name) }
    val mode = remember(modeName) { MapData.NavTransport.valueOf(modeName) }
    val inspection = LocalInspectionMode.current

    var allRoutes by remember {
        mutableStateOf(if (inspection) MapData.routes(defaultFrom.id, defaultTo.id) else emptyList())
    }
    var isSearching by remember { mutableStateOf(!inspection) }
    var selectedRouteId by rememberSaveable { mutableStateOf<String?>(null) }
    var pickerTarget by remember { mutableStateOf<String?>(null) }
    var activeRoute by remember { mutableStateOf<MapData.NavRoute?>(null) }

    DisposableEffect(Unit) {
        onDispose { vm.navigationActive = false }
    }

    LaunchedEffect(vm.pendingDestinationId) {
        val queued = vm.pendingDestinationId ?: return@LaunchedEffect
        if (MapData.placeById(queued) != null) {
            if (queued == fromId) {
                fromId = toId
                toId = queued
            } else {
                toId = queued
            }
            pickerTarget = null
        }
        vm.consumeDestination()
    }

    LaunchedEffect(fromId, toId) {
        if (inspection) {
            allRoutes = MapData.routes(fromId, toId)
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        selectedRouteId = null
        delay(360)
        allRoutes = MapData.routes(fromId, toId)
        isSearching = false
    }

    val availableRoutes = remember(allRoutes, mode) { allRoutes.filter { it.transport == mode } }
    LaunchedEffect(allRoutes, modeName) {
        if (availableRoutes.none { it.id == selectedRouteId }) {
            selectedRouteId = (availableRoutes.firstOrNull { it.isRecommended } ?: availableRoutes.firstOrNull())?.id
        }
    }
    val selectedRoute = availableRoutes.firstOrNull { it.id == selectedRouteId } ?: availableRoutes.firstOrNull()

    val active = activeRoute
    if (active != null) {
        NavigationActiveView(
            route = active,
            style = style,
            darkTheme = darkTheme,
            modifier = modifier.fillMaxSize(),
            onFinish = {
                activeRoute = null
                vm.navigationActive = false
            },
        )
        return
    }

    val camera = remember { MapCameraState(initialZoom = 1.6f) }
    val route = selectedRoute
    LaunchedEffect(route?.id, camera.viewport) {
        if (route != null) {
            val bounds = routeBounds(route.points)
            camera.focusBounds(bounds[0], bounds[1], bounds[2], bounds[3], fillX = 0.7f, fillY = 0.64f, verticalBias = -0.02f)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.surface)
            .statusBarsPadding(),
    ) {
        ScreenHeader(
            title = "Маршрут",
            subtitle = "Навигатор по Москве",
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
            EndpointsCard(
                from = from,
                to = to,
                onFromClick = { pickerTarget = "from" },
                onToClick = { pickerTarget = "to" },
                onSwap = {
                    val oldFrom = fromId
                    fromId = toId
                    toId = oldFrom
                },
            )
            Spacer(Modifier.height(12.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(
                    MapData.NavTransport.CAR to "Авто",
                    MapData.NavTransport.TRANSIT to "Транспорт",
                    MapData.NavTransport.WALK to "Пешком",
                )
                options.forEachIndexed { index, (transport, label) ->
                    SegmentedButton(
                        selected = mode == transport,
                        onClick = { modeName = transport.name },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            when {
                isSearching -> LoadingRoutesCard()
                route == null -> NoRoutesCard(mode = mode, from = from, to = to)
                else -> {
                    RouteOptionsRow(
                        routes = availableRoutes,
                        selectedId = route.id,
                        onSelect = { selectedRouteId = it },
                    )
                    Spacer(Modifier.height(12.dp))
                    RouteMapCard(
                        route = route,
                        from = from,
                        to = to,
                        camera = camera,
                        style = style,
                        showTraffic = route.transport == MapData.NavTransport.CAR && vm.trafficOnMap,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            activeRoute = route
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
                        Text(
                            text = "Начать маршрут",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "≈ ${route.durationMinutes} мин",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    StepsCard(route = route)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (pickerTarget != null) {
        val target = pickerTarget
        PlacePickerSheet(
            title = if (target == "from") "Откуда поедем?" else "Куда поедем?",
            subtitle = "Выберите место на карте города",
            favorites = vm.favoritePlaces,
            excludePlaceId = if (target == "from") toId else fromId,
            onSelect = { place ->
                if (target == "from") fromId = place.id else toId = place.id
                pickerTarget = null
            },
            onDismiss = { pickerTarget = null },
        )
    }
}

@Composable
private fun EndpointsCard(
    from: MapData.MapPlace,
    to: MapData.MapPlace,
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
                EndpointRow(
                    label = "Откуда",
                    place = from,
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
                EndpointRow(
                    label = "Куда",
                    place = to,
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
private fun EndpointRow(
    label: String,
    place: MapData.MapPlace,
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
                    text = place.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoadingRoutesCard() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp),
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
            Text("Строим варианты маршрута…", style = MaterialTheme.typography.titleMediumEmphasized)
            Text(
                "Учитываем пробки, интервалы и пересадки",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NoRoutesCard(
    mode: MapData.NavTransport,
    from: MapData.MapPlace,
    to: MapData.MapPlace,
) {
    val scheme = MaterialTheme.colorScheme
    val distanceKm = hypot((to.x - from.x).toDouble(), (to.y - from.y).toDouble()) * 14.0 / 1000.0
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
                color = scheme.tertiaryContainer,
                contentColor = scheme.onTertiaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (mode == MapData.NavTransport.WALK) Icons.Rounded.DirectionsWalk else Icons.Rounded.DirectionsCar,
                        contentDescription = null,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (mode == MapData.NavTransport.WALK) "Пешком далековато" else "Маршрут не найден",
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (mode == MapData.NavTransport.WALK) {
                    "От «${from.name}» до «${to.name}» примерно ${"%.1f".format(distanceKm).replace('.', ',')} км по прямой. Выберите авто или общественный транспорт."
                } else {
                    "Попробуйте выбрать другие точки отправления и назначения."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RouteOptionsRow(
    routes: List<MapData.NavRoute>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        routes.forEachIndexed { index, route ->
            val selected = route.id == selectedId
            val scheme = MaterialTheme.colorScheme
            Surface(
                onClick = { onSelect(route.id) },
                selected = selected,
                modifier = Modifier.width(210.dp),
                shape = RoundedCornerShape(24.dp),
                color = if (selected) scheme.primaryContainer else scheme.surfaceContainerLow,
                contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) scheme.primary else scheme.outlineVariant,
                ),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                    }
                    Spacer(Modifier.height(9.dp))
                    Text(
                        text = route.title,
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${route.durationMinutes} мин",
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${formatKm(route.distanceKm)} км",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) scheme.onPrimaryContainer.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    Text(
                        text = "${route.traffic} · ${route.steps.size} шагов",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) scheme.onPrimaryContainer.copy(alpha = 0.78f) else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteMapCard(
    route: MapData.NavRoute,
    from: MapData.MapPlace,
    to: MapData.MapPlace,
    camera: MapCameraState,
    style: MapRenderStyle,
    showTraffic: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val routeColor = when (route.transport) {
        MapData.NavTransport.TRANSIT -> scheme.tertiary
        else -> scheme.primary
    }
    val transportIcon: ImageVector = when (route.transport) {
        MapData.NavTransport.CAR -> Icons.Rounded.DirectionsCar
        MapData.NavTransport.TRANSIT -> Icons.Rounded.DirectionsTransit
        else -> Icons.Rounded.DirectionsWalk
    }
    val markers = listOf(
        MapMarker(
            id = "start",
            x = from.x,
            y = from.y,
            kind = MapMarkerKind.START,
            title = from.name,
            letter = "А",
            showLabel = true,
        ),
        MapMarker(
            id = "end",
            x = to.x,
            y = to.y,
            kind = MapMarkerKind.END,
            title = to.name,
            letter = "Б",
            showLabel = true,
        ),
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = style.land,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
        shadowElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(288.dp)
                .clip(RoundedCornerShape(32.dp)),
        ) {
            CityMap(
                camera = camera,
                style = style,
                markers = markers,
                routes = listOf(
                    MapRouteOverlay(
                        points = route.points,
                        color = routeColor,
                        primary = true,
                        dashed = route.transport == MapData.NavTransport.WALK,
                    ),
                ),
                showTraffic = showTraffic,
                modifier = Modifier.fillMaxSize(),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfoPill(
                    icon = transportIcon,
                    text = "${formatKm(route.distanceKm)} км · ${route.steps.size} ${pluralRu(route.steps.size, "шаг", "шага", "шагов")}",
                    container = scheme.surfaceContainerLowest.copy(alpha = 0.94f),
                )
                Spacer(Modifier.weight(1f))
                LiveDot(label = route.traffic)
            }
            InfoPill(
                icon = Icons.Rounded.Navigation,
                text = "Прибытие в ${arrivalLabel(route.durationMinutes)}",
                container = scheme.primaryContainer.copy(alpha = 0.95f),
                content = scheme.onPrimaryContainer,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
            )
        }
    }
}

@Composable
private fun StepsCard(route: MapData.NavRoute) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Детали маршрута",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    modifier = Modifier.weight(1f),
                )
                InfoPill(icon = Icons.Rounded.Navigation, text = "${route.steps.size} ${pluralRu(route.steps.size, "шаг", "шага", "шагов")}")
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
                        Text(
                            text = step.instruction,
                            style = MaterialTheme.typography.titleSmallEmphasized,
                        )
                        Text(
                            text = buildString {
                                append("${step.distanceMeters} м · ${step.durationMinutes} мин")
                                if (step.detail.isNotBlank()) append(" · ${step.detail}")
                            },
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NavigationActiveView(
    route: MapData.NavRoute,
    style: MapRenderStyle,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    onFinish: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val camera = remember { MapCameraState(initialZoom = 2.2f) }
    var progress by remember { mutableFloatStateOf(0f) }
    var stepIndex by remember { mutableIntStateOf(0) }
    val steps = route.steps
    val step = steps.getOrElse(stepIndex) { steps.last() }
    val arrived = progress >= 0.999f

    BackHandler(onBack = onFinish)

    LaunchedEffect(route.id) {
        while (progress < 1f) {
            delay(140)
            progress = (progress + 0.005f).coerceAtMost(1f)
        }
    }
    LaunchedEffect(progress) {
        val computed = (progress * steps.size).toInt().coerceIn(0, steps.lastIndex)
        if (computed != stepIndex) stepIndex = computed
    }

    val userPoint = remember(progress, route.id) { pointAlong(route.points, progress) }
    val remaining = remember(progress, route.id) { splitRoute(route.points, progress).first }
    val traveled = remember(progress, route.id) { splitRoute(route.points, progress).second }

    LaunchedEffect(stepIndex, camera.viewport) {
        val anchor = pointAlong(route.points, (stepIndex + 0.42f) / steps.size)
        if (camera.viewport.width > 0) {
            camera.focusOn(anchor.first, anchor.second, targetZoom = 2.25f, verticalBias = -0.015f)
        }
    }

    val routeColor = when (route.transport) {
        MapData.NavTransport.TRANSIT -> scheme.tertiary
        else -> scheme.primary
    }
    val markers = buildList {
        add(
            MapMarker(
                id = "destination",
                x = route.points.last().first,
                y = route.points.last().second,
                kind = MapMarkerKind.END,
                title = "Финиш",
                letter = "Б",
                showLabel = true,
            ),
        )
        add(
            MapMarker(
                id = "me",
                x = userPoint.first,
                y = userPoint.second,
                kind = MapMarkerKind.USER,
                title = "Вы",
            ),
        )
    }

    Box(modifier = modifier.background(style.land)) {
        CityMap(
            camera = camera,
            style = style,
            markers = markers,
            routes = listOf(
                MapRouteOverlay(points = traveled, color = scheme.outline.copy(alpha = 0.55f), primary = false),
                MapRouteOverlay(
                    points = remaining,
                    color = if (arrived) scheme.tertiary else routeColor,
                    primary = true,
                    dashed = route.transport == MapData.NavTransport.WALK,
                ),
            ),
            showTraffic = route.transport == MapData.NavTransport.CAR && !arrived,
            modifier = Modifier.fillMaxSize(),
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
                            text = if (arrived) "Прибытие" else "Шаг ${stepIndex + 1} из ${steps.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.75f),
                        )
                        Text(
                            text = if (arrived) "Вы на месте!" else step.instruction,
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                    ) {
                        Text(
                            text = if (arrived) "0 м" else "${step.distanceMeters} м",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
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
                        Text(
                            text = if (arrived) "Вы прибыли" else "Осталось ${remainingMinutes(route, progress)} мин",
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                        )
                        Text(
                            text = if (arrived) {
                                "Маршрут «${route.title}» завершён"
                            } else {
                                "Прибытие в ${arrivalLabel(remainingMinutes(route, progress))} · ${formatKm(route.distanceKm * (1f - progress).toDouble())} км"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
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

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

private fun routeBounds(points: List<Pair<Float, Float>>): FloatArray {
    if (points.isEmpty()) return floatArrayOf(460f, 340f, 540f, 420f)
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    points.forEach { (x, y) ->
        if (x < minX) minX = x
        if (y < minY) minY = y
        if (x > maxX) maxX = x
        if (y > maxY) maxY = y
    }
    val pad = 46f
    return floatArrayOf(minX - pad, minY - pad, maxX + pad, maxY + pad)
}

private fun formatKm(km: Double): String = "%.1f".format(Locale.US, km).replace('.', ',')

private fun arrivalLabel(minutes: Int): String {
    val format = SimpleDateFormat("HH:mm", Locale.getDefault())
    return format.format(Date(System.currentTimeMillis() + minutes * 60_000L))
}

private fun remainingMinutes(route: MapData.NavRoute, progress: Float): Int =
    ceil(route.durationMinutes * (1f - progress)).toInt().coerceAtLeast(0)

private fun pointAlong(points: List<Pair<Float, Float>>, fraction: Float): Pair<Float, Float> {
    if (points.isEmpty()) return 500f to 380f
    if (points.size == 1) return points[0]
    val clamped = fraction.coerceIn(0f, 1f)
    val segmentLengths = points.zipWithNext { a, b -> hypot((b.first - a.first).toDouble(), (b.second - a.second).toDouble()) }
    val total = segmentLengths.sum().coerceAtLeast(0.0001)
    var target = clamped * total
    for (i in segmentLengths.indices) {
        val len = segmentLengths[i]
        if (target <= len || i == segmentLengths.lastIndex) {
            val t = if (len <= 0.0) 0f else (target / len).toFloat().coerceIn(0f, 1f)
            val a = points[i]
            val b = points[i + 1]
            return (a.first + (b.first - a.first) * t) to (a.second + (b.second - a.second) * t)
        }
        target -= len
    }
    return points.last()
}

/** Returns (remaining, traveled) polylines split at [fraction] of total length. */
private fun splitRoute(
    points: List<Pair<Float, Float>>,
    fraction: Float,
): Pair<List<Pair<Float, Float>>, List<Pair<Float, Float>>> {
    if (points.isEmpty()) return emptyList<Pair<Float, Float>>() to emptyList()
    if (points.size == 1) return points to points
    val clamped = fraction.coerceIn(0f, 1f)
    val lengths = points.zipWithNext { a, b -> hypot((b.first - a.first).toDouble(), (b.second - a.second).toDouble()) }
    val total = lengths.sum().coerceAtLeast(0.0001)
    var target = clamped * total
    for (i in lengths.indices) {
        val len = lengths[i]
        if (target <= len || i == lengths.lastIndex) {
            val t = if (len <= 0.0) 0f else (target / len).toFloat().coerceIn(0f, 1f)
            val a = points[i]
            val b = points[i + 1]
            val split = (a.first + (b.first - a.first) * t) to (a.second + (b.second - a.second) * t)
            val traveled = points.take(i + 1) + split
            val remaining = listOf(split) + points.drop(i + 1)
            return remaining to traveled
        }
        target -= len
    }
    return listOf(points.last()) to points
}
