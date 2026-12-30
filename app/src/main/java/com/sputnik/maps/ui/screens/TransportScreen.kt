package com.sputnik.maps.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sputnik.maps.AppViewModel
import com.sputnik.maps.data.Departure
import com.sputnik.maps.data.LiveTransit
import com.sputnik.maps.data.LiveVehicle
import com.sputnik.maps.data.ScheduleDay
import com.sputnik.maps.data.StopArrival
import com.sputnik.maps.data.TransitData
import com.sputnik.maps.data.TransitMode
import com.sputnik.maps.data.TransitRoute
import com.sputnik.maps.data.TransitStop
import com.sputnik.maps.ui.components.InfoPill
import com.sputnik.maps.ui.components.LabelValue
import com.sputnik.maps.ui.components.LiveDot
import com.sputnik.maps.ui.components.ModeChip
import com.sputnik.maps.ui.components.RouteBadge
import com.sputnik.maps.ui.components.ScreenHeader
import com.sputnik.maps.ui.components.asColor
import com.sputnik.maps.ui.components.displayLabel
import com.sputnik.maps.ui.components.icon
import com.sputnik.maps.ui.components.onColor
import com.sputnik.maps.ui.components.pluralRu
import com.sputnik.maps.ui.components.shortLabel
import java.util.Calendar
import kotlinx.coroutines.delay

private val filterModes = listOf<TransitMode?>(null, TransitMode.BUS, TransitMode.TRAM, TransitMode.TROLLEYBUS, TransitMode.ELECTRIC_BUS)

@Composable
fun TransportScreen(
    vm: AppViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var modeName by rememberSaveable { mutableStateOf<String?>(null) }
    val modeFilter = modeName?.let { runCatching { TransitMode.valueOf(it) }.getOrNull() }
    var selectedStopId by remember { mutableStateOf<String?>(null) }
    var selectedRouteId by remember { mutableStateOf<String?>(null) }
    var liveTargetVehicleId by remember { mutableStateOf<String?>(null) }
    var liveFollowRouteId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(vm.pendingStopId) {
        val queued = vm.pendingStopId ?: return@LaunchedEffect
        query = ""
        modeName = null
        tab = 0
        selectedRouteId = null
        selectedStopId = queued
        vm.consumeStop()
    }

    LaunchedEffect(vm.pendingLiveVehicleId, vm.pendingLiveRouteId) {
        val vehicleId = vm.pendingLiveVehicleId
        val routeId = vm.pendingLiveRouteId
        if (vehicleId != null) {
            query = ""
            modeName = null
            tab = 2
            selectedStopId = null
            selectedRouteId = null
            liveFollowRouteId = null
            liveTargetVehicleId = vehicleId
            vm.consumeLiveVehicle()
        } else if (routeId != null) {
            query = ""
            modeName = null
            tab = 2
            selectedStopId = null
            selectedRouteId = null
            liveTargetVehicleId = null
            liveFollowRouteId = routeId
            vm.consumeLiveRoute()
        }
    }

    var listTick by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(tab) {
        if (tab != 2) {
            while (true) {
                delay(5000)
                listTick = System.currentTimeMillis() / 1000L
            }
        }
    }
    val listMinuteOfDay = remember(listTick) {
        Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }
    }

    val stops = remember(query, modeName, vm.favoriteStops) {
        val q = normalize(query)
        TransitData.allStops()
            .filter { stop ->
                val matchesMode = modeFilter == null || stop.modes.contains(modeFilter)
                val matchesQuery = q.isBlank() || normalize(stop.name).contains(q) || normalize(stop.district).contains(q)
                matchesMode && matchesQuery
            }
            .sortedByDescending { it.id in vm.favoriteStops }
    }
    val routes = remember(query, modeName, vm.favoriteRoutes) {
        val q = normalize(query)
        TransitData.allRoutes()
            .filter { route ->
                val matchesMode = modeFilter == null || route.mode == modeFilter
                val matchesQuery = q.isBlank() || normalize(route.number).contains(q) || normalize(route.name).contains(q)
                matchesMode && matchesQuery
            }
            .sortedByDescending { it.id in vm.favoriteRoutes }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.surface)
            .statusBarsPadding(),
    ) {
        ScreenHeader(
            title = "Транспорт",
            subtitle = "Расписания и онлайн-табло",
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
        PrimaryTabRow(
            selectedTabIndex = tab,
            containerColor = Color.Transparent,
            contentColor = scheme.primary,
        ) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0; query = "" },
                text = { Text("Остановки", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                icon = { Icon(Icons.Rounded.DirectionsBus, contentDescription = null, modifier = Modifier.size(20.dp)) },
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1; query = "" },
                text = { Text("Маршруты", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                icon = { Icon(Icons.Rounded.Route, contentDescription = null, modifier = Modifier.size(20.dp)) },
            )
            Tab(
                selected = tab == 2,
                onClick = {
                    tab = 2
                    query = ""
                    selectedStopId = null
                    selectedRouteId = null
                },
                text = { Text("Онлайн", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                icon = { Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(20.dp)) },
            )
        }

        if (tab == 2) {
            LiveTransitTab(
                vm = vm,
                darkTheme = darkTheme,
                filterMode = modeFilter,
                onFilterChange = { modeName = it?.name },
                targetVehicleId = liveTargetVehicleId,
                targetRouteId = liveFollowRouteId,
                onTargetConsumed = {
                    liveTargetVehicleId = null
                    liveFollowRouteId = null
                },
                onOpenRoute = { selectedRouteId = it },
                onOpenStop = { selectedStopId = it },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp),
                placeholder = { Text("Остановка или номер маршрута") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = scheme.primary,
                    unfocusedBorderColor = scheme.outlineVariant,
                    focusedContainerColor = scheme.surfaceContainerLow,
                    unfocusedContainerColor = scheme.surfaceContainerLow,
                ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                filterModes.forEach { mode ->
                    val selected = mode == modeFilter
                    TransportFilterChip(
                        label = mode?.shortLabel() ?: "Все",
                        icon = mode?.icon(),
                        selected = selected,
                        onClick = {
                            val next = if (selected) null else mode?.name
                            modeName = next
                        },
                    )
                }
            }

            if (tab == 0) {
                if (stops.isEmpty()) {
                    EmptyTransport(
                        title = "Остановки не найдены",
                        text = "Измените запрос или выберите другой вид транспорта.",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(stops, key = { it.id }) { stop ->
                            StopCard(
                                stop = stop,
                                isFavorite = stop.id in vm.favoriteStops,
                                nowSeconds = listTick,
                                minuteOfDay = listMinuteOfDay,
                                onClick = { selectedStopId = stop.id },
                            )
                        }
                    }
                }
            } else {
                if (routes.isEmpty()) {
                    EmptyTransport(
                        title = "Маршруты не найдены",
                        text = "Попробуйте «м1», «трамвай» или сбросьте фильтр.",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(routes, key = { it.id }) { route ->
                            RouteCard(
                                route = route,
                                isFavorite = route.id in vm.favoriteRoutes,
                                onClick = { selectedRouteId = route.id },
                            )
                        }
                    }
                }
            }
        }
    }

    val stopId = selectedStopId
    if (stopId != null) {
        StopBoardSheet(
            stopId = stopId,
            isFavorite = stopId in vm.favoriteStops,
            onToggleFavorite = { vm.toggleFavoriteStop(stopId) },
            onRouteClick = { routeId ->
                selectedStopId = null
                selectedRouteId = routeId
            },
            onOpenLiveMap = {
                selectedStopId = null
                modeName = null
                tab = 2
            },
            onDismiss = { selectedStopId = null },
        )
    }
    val routeId = selectedRouteId
    if (routeId != null) {
        RouteDetailSheet(
            routeId = routeId,
            isFavorite = routeId in vm.favoriteRoutes,
            onToggleFavorite = { vm.toggleFavoriteRoute(routeId) },
            onTrackVehicle = { vehicleId ->
                selectedRouteId = null
                modeName = null
                tab = 2
                liveFollowRouteId = null
                liveTargetVehicleId = vehicleId
            },
            onTrackRoute = { trackedRouteId ->
                selectedRouteId = null
                modeName = null
                tab = 2
                liveTargetVehicleId = null
                liveFollowRouteId = trackedRouteId
            },
            onDismiss = { selectedRouteId = null },
        )
    }
}

private fun normalize(value: String): String = value.trim().lowercase().replace('ё', 'е')

@Composable
fun TransportFilterChip(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (selected) scheme.primary else scheme.surfaceContainerHigh,
        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
        label = "filterContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) scheme.onPrimary else scheme.onSurface,
        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
        label = "filterContent",
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun StopCard(
    stop: TransitStop,
    isFavorite: Boolean,
    nowSeconds: Long,
    minuteOfDay: Int,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val next: StopArrival? = remember(stop.id, nowSeconds) {
        LiveTransit.stopArrivals(stop.id, nowSeconds, minuteOfDay, 1).firstOrNull()
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(46.dp),
                shape = RoundedCornerShape(16.dp),
                color = if (isFavorite) scheme.tertiaryContainer else scheme.secondaryContainer,
                contentColor = if (isFavorite) scheme.onTertiaryContainer else scheme.onSecondaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = stop.modes.firstOrNull()?.icon() ?: Icons.Rounded.DirectionsBus,
                        contentDescription = null,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stop.name,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isFavorite) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.Bookmark,
                            contentDescription = "В избранном",
                            tint = scheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${stop.district} · ${stop.modes.joinToString(" · ") { it.shortLabel() }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (next != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(next.color),
                            contentColor = Color(next.color).onColor(),
                        ) {
                            Text(
                                text = next.routeNumber,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "до «${next.destination}»",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            if (next != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = next.clockTime,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = scheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = if (next.etaMinutes <= 0) "на подходе" else "через ${next.etaMinutes} мин",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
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

@Composable
private fun RouteCard(
    route: TransitRoute,
    isFavorite: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RouteBadge(text = route.number, color = Color(route.color), size = 50.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = route.name,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isFavorite) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.Bookmark,
                            contentDescription = "В избранном",
                            tint = scheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${route.mode.shortLabel()} · каждые ${route.intervalMinutes} мин${if (route.isNight) " · ночной" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoPill(icon = Icons.Rounded.DirectionsBus, text = "${route.firstDeparture}–${route.lastDeparture}")
                    InfoPill(icon = Icons.Rounded.ChevronRight, text = "${route.fare} ₽")
                }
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

@Composable
private fun EmptyTransport(title: String, text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.size(88.dp),
            shape = CircleShape,
            color = scheme.surfaceContainerHigh,
            contentColor = scheme.onSurfaceVariant,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SearchOff, contentDescription = null, modifier = Modifier.size(40.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLargeEmphasized, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StopBoardSheet(
    stopId: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onRouteClick: (String) -> Unit,
    onOpenLiveMap: () -> Unit,
    onDismiss: () -> Unit,
) {
    val stop = TransitData.stopById(stopId) ?: return
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val routesHere = remember(stopId) { TransitData.routesForStop(stopId) }
    var nowSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            nowSeconds = System.currentTimeMillis() / 1000L
        }
    }
    val calendar = remember(nowSeconds) { Calendar.getInstance() }
    val minuteOfDay = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    val liveClock = LiveTransit.formatClock(minuteOfDay) + ":" + calendar.get(Calendar.SECOND).toString().padStart(2, '0')
    val arrivals = remember(stopId, nowSeconds) { LiveTransit.stopArrivals(stopId, nowSeconds, minuteOfDay, 12) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(
                    modifier = Modifier.size(54.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = stop.modes.firstOrNull()?.icon() ?: Icons.Rounded.DirectionsBus,
                            contentDescription = null,
                            modifier = Modifier.size(27.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stop.name, style = MaterialTheme.typography.headlineSmallEmphasized, color = scheme.onSurface)
                    Text(stop.district, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        stop.modes.forEach { ModeChip(mode = it, compact = true) }
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                }
            }
            Spacer(Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Прибытия в реальном времени", style = MaterialTheme.typography.titleSmallEmphasized)
                        Text(
                            "Табло обновляется каждую секунду · $liveClock",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = scheme.surfaceContainerLowest.copy(alpha = 0.92f),
                        contentColor = Color(0xFF2E9B62),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(Color(0xFF2E9B62), CircleShape),
                            )
                            Text("LIVE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onOpenLiveMap,
                    shape = RoundedCornerShape(50),
                    color = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(17.dp))
                        Text("На онлайн-карте", style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onToggleFavorite,
                    shape = RoundedCornerShape(50),
                    color = if (isFavorite) scheme.tertiaryContainer else scheme.surfaceContainerHigh,
                    contentColor = if (isFavorite) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isFavorite) "В избранном" else "Сохранить",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Ближайшие рейсы",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${arrivals.size} ${pluralRu(arrivals.size, "маршрут", "маршрута", "маршрутов")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                arrivals.forEach { arrival ->
                    ArrivalRow(arrival = arrival, onClick = { onRouteClick(arrival.routeId) })
                }
            }
            if (routesHere.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Text("Маршруты остановки", style = MaterialTheme.typography.titleLargeEmphasized, color = scheme.onSurface)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    routesHere.forEach { route ->
                        Surface(
                            onClick = { onRouteClick(route.id) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = scheme.surfaceContainerLowest,
                            contentColor = scheme.onSurface,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RouteBadge(text = route.number, color = Color(route.color), size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(route.name, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${route.mode.shortLabel()} · каждые ${route.intervalMinutes} мин",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun ArrivalRow(arrival: StopArrival, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color = Color(arrival.color)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RouteBadge(text = arrival.routeNumber, color = color, size = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = arrival.routeNumber,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                    )
                    Text(
                        text = " · ${arrival.mode.shortLabel()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "до «${arrival.destination}»",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = buildString {
                        append(if (arrival.etaMinutes <= 0) "уже на остановке" else "через ${arrival.etaMinutes} мин")
                        append(" · следующая через ${arrival.followingTimes.firstOrNull() ?: "—"}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = arrival.clockTime,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = scheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = arrival.followingTimes.joinToString(", "),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RouteDetailSheet(
    routeId: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onTrackVehicle: (String) -> Unit,
    onTrackRoute: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val route = TransitData.routeById(routeId) ?: return
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val schedule = remember(routeId) { TransitData.scheduleForRoute(routeId) }
    val stops = remember(routeId) { route.stops.mapNotNull { TransitData.stopById(it) } }
    val routeColor = Color(route.color)
    var nowSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            nowSeconds = System.currentTimeMillis() / 1000L
        }
    }
    val liveVehicles = remember(routeId, nowSeconds) { LiveTransit.vehiclesForRoute(routeId, nowSeconds) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                RouteBadge(text = route.number, color = routeColor, size = 60.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(route.name, style = MaterialTheme.typography.headlineSmallEmphasized, color = scheme.onSurface)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "${route.mode.displayLabel()} · маршрут № ${route.number}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    if (route.isNight) {
                        Spacer(Modifier.height(6.dp))
                        InfoPill(icon = Icons.Rounded.DirectionsBus, text = "Ночной маршрут")
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                    }
                    Surface(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(42.dp),
                        shape = CircleShape,
                        color = if (isFavorite) scheme.tertiaryContainer else scheme.secondaryContainer,
                        contentColor = if (isFavorite) scheme.onTertiaryContainer else scheme.onSecondaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (isFavorite) "Убрать из избранного" else "В избранное",
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }

            if (liveVehicles.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("На линии прямо сейчас", style = MaterialTheme.typography.titleMediumEmphasized)
                                Text(
                                    "LIVE · ${liveVehicles.size} ${pluralRu(liveVehicles.size, "машина", "машины", "машин")} · обновляется каждую секунду",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                            Surface(
                                onClick = { onTrackRoute(routeId) },
                                shape = RoundedCornerShape(50),
                                color = scheme.primary,
                                contentColor = scheme.onPrimary,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Следить", style = MaterialTheme.typography.labelLargeEmphasized)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        liveVehicles.forEachIndexed { index, vehicle ->
                            Surface(
                                onClick = { onTrackVehicle(vehicle.id) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = scheme.surfaceContainerLowest.copy(alpha = 0.93f),
                                contentColor = scheme.onSurface,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        modifier = Modifier.size(36.dp),
                                        shape = RoundedCornerShape(13.dp),
                                        color = Color(vehicle.color),
                                        contentColor = Color(vehicle.color).onColor(),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(vehicle.mode.icon(), contentDescription = null, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Следующая · ${vehicle.nextStopName}",
                                            style = MaterialTheme.typography.titleSmallEmphasized,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = buildString {
                                                append(if (vehicle.etaNextStopMinutes <= 0) "уже на остановке" else "через ${vehicle.etaNextStopMinutes} мин")
                                                append(" · ${vehicle.speedKmh} км/ч · салон ${vehicle.occupancyPercent}%")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(Icons.Rounded.MyLocation, contentDescription = "Следить за машиной", tint = scheme.primary, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (index < liveVehicles.lastIndex) Spacer(Modifier.height(6.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(label = "Интервал", value = "${route.intervalMinutes} мин", modifier = Modifier.weight(1f))
                StatTile(label = "Проезд", value = "${route.fare} ₽", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(label = "Первый рейс", value = route.firstDeparture, modifier = Modifier.weight(1f))
                StatTile(label = "Последний рейс", value = route.lastDeparture, modifier = Modifier.weight(1f))
            }

            Spacer(Modifier.height(22.dp))
            Text("Расписание", style = MaterialTheme.typography.titleLargeEmphasized, color = scheme.onSurface)
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = scheme.surfaceContainerLowest,
                contentColor = scheme.onSurface,
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    schedule.forEachIndexed { index, day ->
                        ScheduleRow(day = day, isLast = index == schedule.lastIndex)
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Остановки", style = MaterialTheme.typography.titleLargeEmphasized, color = scheme.onSurface, modifier = Modifier.weight(1f))
                InfoPill(icon = Icons.Rounded.DirectionsBus, text = "${stops.size} ${pluralRu(stops.size, "остановка", "остановки", "остановок")}")
            }
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = scheme.surfaceContainerLowest,
                contentColor = scheme.onSurface,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    stops.forEachIndexed { index, stop ->
                        val isFirst = index == 0
                        val isLast = index == stops.lastIndex
                        Row(verticalAlignment = Alignment.Top) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    modifier = Modifier.size(if (isFirst || isLast) 16.dp else 12.dp),
                                    shape = CircleShape,
                                    color = if (isFirst || isLast) routeColor else scheme.outlineVariant,
                                    contentColor = routeColor.onColor(),
                                    border = BorderStroke(2.dp, scheme.surfaceContainerLowest),
                                ) {}
                                if (!isLast) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(26.dp)
                                            .background(routeColor.copy(alpha = 0.45f)),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.padding(top = if (isFirst || isLast) 0.dp else 0.dp)) {
                                Text(stop.name, style = MaterialTheme.typography.titleSmallEmphasized)
                                if (isFirst) {
                                    Text("Начало маршрута", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                                } else if (isLast) {
                                    Text("Конечная остановка", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleLargeEmphasized)
        }
    }
}

@Composable
private fun ScheduleRow(day: ScheduleDay, isLast: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val today = remember {
        when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> "Суббота"
            Calendar.SUNDAY -> "Воскресенье"
            else -> "Будни"
        }
    }
    val isToday = day.dayType.equals(today, ignoreCase = true)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(day.dayType, style = MaterialTheme.typography.titleSmallEmphasized)
                if (isToday) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                    ) {
                        Text(
                            "сегодня",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = "${day.start} – ${day.end}",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("каждые ${day.intervalMinutes} мин", style = MaterialTheme.typography.titleSmallEmphasized, color = scheme.primary)
        }
    }
}
