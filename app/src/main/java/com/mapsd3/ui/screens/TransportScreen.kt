package com.mapsd3.ui.screens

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tram
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mapsd3.AppViewModel
import com.mapsd3.data.TransitMode
import com.mapsd3.transport.LatLon
import com.mapsd3.transport.MoscowAppApi
import com.mapsd3.transport.MoscowArrival
import com.mapsd3.transport.MoscowDirection
import com.mapsd3.transport.MoscowRouteDetail
import com.mapsd3.transport.MoscowRouteSuggestion
import com.mapsd3.transport.MoscowStop
import com.mapsd3.transport.MoscowStopForecast
import com.mapsd3.transport.SpbOrgpApi
import com.mapsd3.transport.SpbRoute
import com.mapsd3.transport.SpbRouteDetail
import com.mapsd3.transport.SpbStop
import com.mapsd3.transport.SpbStopBoard
import com.mapsd3.transport.SpbVehicle
import com.mapsd3.ui.components.ScreenHeader
import com.mapsd3.ui.components.displayLabel
import com.mapsd3.ui.components.icon
import com.mapsd3.ui.components.onColor
import com.mapsd3.ui.components.pluralRu
import com.mapsd3.ui.yandex.GeoPoint
import com.mapsd3.ui.yandex.MapLogoPosition
import com.mapsd3.ui.yandex.YandexConfig
import com.mapsd3.ui.yandex.YandexMap
import com.mapsd3.ui.yandex.YandexMapMarker
import com.mapsd3.ui.yandex.YandexMarkerStyle
import com.mapsd3.ui.yandex.rememberYandexMapController
import com.yandex.mapkit.logo.HorizontalAlignment
import com.yandex.mapkit.logo.VerticalAlignment
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private const val SPB_SOURCE = "transport.orgp.spb.ru · Портал общественного транспорта Санкт-Петербурга"
private const val MOSCOW_SOURCE = "api.moscowapp.mos.ru · Московский транспорт"

private val BusColor = 0xFF006B5E
private val TramColor = 0xFFB45309
private val TrolleybusColor = 0xFF1D4ED8
private val ElectroBusColor = 0xFF2E7D32

private fun modeTint(mode: TransitMode): Long = when (mode) {
    TransitMode.TRAM -> TramColor
    TransitMode.TROLLEYBUS -> TrolleybusColor
    TransitMode.ELECTRIC_BUS -> ElectroBusColor
    else -> BusColor
}

private fun modeTitle(mode: TransitMode): String = when (mode) {
    TransitMode.BUS -> "Автобус"
    TransitMode.TRAM -> "Трамвай"
    TransitMode.TROLLEYBUS -> "Троллейбус"
    TransitMode.ELECTRIC_BUS -> "Электробус"
    TransitMode.METRO -> "Метро"
    TransitMode.MCC -> "МЦК"
}

private fun normalize(value: String): String = value.trim().lowercase().replace('ё', 'е')

private fun formatIsoTime(value: String): String = runCatching {
    Instant.parse(value).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))
}.getOrDefault(value.takeLast(8))

private fun nowTime(): String = java.time.LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransportScreen(
    vm: AppViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val inspection = LocalInspectionMode.current
    // Live Yandex map is used when MapKit is configured and online maps are enabled.
    val mapAvailable = !inspection && YandexConfig.hasApiKey && vm.onlineMapsEnabled
    var city by rememberSaveable { mutableStateOf("spb") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.surface)
            .statusBarsPadding(),
    ) {
        ScreenHeader(
            title = "Транспорт",
            subtitle = if (city == "spb") "Санкт-Петербург · онлайн-карта транспорта" else "Москва · онлайн-прогнозы и маршруты",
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CityPill(
                title = "Санкт-Петербург",
                subtitle = "LIVE-карта",
                selected = city == "spb",
                onClick = { city = "spb" },
            )
            CityPill(
                title = "Москва",
                subtitle = "онлайн-прогнозы",
                selected = city == "msk",
                onClick = { city = "msk" },
            )
        }
        if (city == "spb") {
            SpbTransportContent(
                darkTheme = darkTheme,
                mapAvailable = mapAvailable,
                inspection = inspection,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            MoscowTransportContent(
                inspection = inspection,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CityPill(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        selected = selected,
        shape = RoundedCornerShape(24.dp),
        color = if (selected) scheme.primary else scheme.surfaceContainerLow,
        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        tonalElevation = if (selected) 0.dp else 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (title == "Москва") Icons.Rounded.DirectionsBus else Icons.Rounded.Tram,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Column {
                Text(title, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) scheme.onPrimary.copy(alpha = 0.82f) else scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

// ===========================================================================
// Saint Petersburg: live map + routes from the official ORGP portal
// ===========================================================================

@Composable
private fun SpbTransportContent(
    darkTheme: Boolean,
    mapAvailable: Boolean,
    inspection: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var vehicles by remember { mutableStateOf(if (inspection) previewSpbVehicles else emptyList()) }
    var loading by remember { mutableStateOf(!inspection) }
    var error by remember { mutableStateOf<String?>(null) }
    var updatedAt by remember { mutableStateOf(if (inspection) "12:00:00" else "") }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var filterName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedVehicleId by rememberSaveable { mutableStateOf<String?>(null) }

    var routes by remember { mutableStateOf(if (inspection) previewSpbRoutes else emptyList()) }
    var routesLoading by remember { mutableStateOf(false) }
    var routesError by remember { mutableStateOf<String?>(null) }
    var routeQuery by rememberSaveable { mutableStateOf("") }
    var routeSheet by remember { mutableStateOf<SpbRoute?>(null) }

    val filterMode = filterName?.let { runCatching { TransitMode.valueOf(it) }.getOrNull() }
    val filteredVehicles = remember(vehicles, filterName) {
        if (filterMode == null) vehicles else vehicles.filter { it.mode == filterMode }
    }

    // Poll the official ORGP live endpoint every 15 s while the "Сейчас" tab is visible.
    LaunchedEffect(tab, refreshNonce) {
        if (inspection || tab != 0) return@LaunchedEffect
        while (true) {
            try {
                val fresh = SpbOrgpApi.fetchVehicles()
                vehicles = fresh
                updatedAt = nowTime()
                error = null
            } catch (e: Exception) {
                error = if (vehicles.isEmpty()) "Нет связи с порталом ORGP" else "Показаны последние полученные координаты"
            }
            loading = false
            delay(if (vehicles.isEmpty()) 6_000 else 15_000)
        }
    }

    LaunchedEffect(tab) {
        if (tab == 1 && routes.isEmpty() && !inspection) {
            routesLoading = true
            try {
                routes = SpbOrgpApi.fetchRoutes()
                routesError = null
            } catch (e: Exception) {
                routesError = "Не удалось загрузить маршруты ORGP"
            }
            routesLoading = false
        }
    }

    Column(modifier) {
        PrimaryTabRow(
            selectedTabIndex = tab,
            containerColor = Color.Transparent,
            contentColor = scheme.primary,
        ) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text("Сейчас", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                icon = { Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(20.dp)) },
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text("Маршруты", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                icon = { Icon(Icons.Rounded.Route, contentDescription = null, modifier = Modifier.size(20.dp)) },
            )
        }

        if (tab == 0) {
            SpbLiveTab(
                vehicles = filteredVehicles,
                totalCount = vehicles.size,
                loading = loading,
                error = error,
                updatedAt = updatedAt,
                filterMode = filterMode,
                onFilterChange = { filterName = it?.name },
                selectedVehicleId = selectedVehicleId,
                onSelectVehicle = { selectedVehicleId = it },
                mapAvailable = mapAvailable,
                inspection = inspection,
                darkTheme = darkTheme,
                onRefresh = { refreshNonce++ },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            SpbRoutesTab(
                routes = routes,
                loading = routesLoading,
                error = routesError,
                query = routeQuery,
                onQueryChange = { routeQuery = it },
                onOpenRoute = { routeSheet = it },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }

    val sheetRoute = routeSheet
    if (sheetRoute != null) {
        SpbRouteSheet(
            route = sheetRoute,
            liveVehicles = vehicles.filter { it.routeId == sheetRoute.id },
            onDismiss = { routeSheet = null },
        )
    }
}

@Composable
private fun SpbLiveTab(
    vehicles: List<SpbVehicle>,
    totalCount: Int,
    loading: Boolean,
    error: String?,
    updatedAt: String,
    filterMode: TransitMode?,
    onFilterChange: (TransitMode?) -> Unit,
    selectedVehicleId: String?,
    onSelectVehicle: (String?) -> Unit,
    mapAvailable: Boolean,
    inspection: Boolean,
    darkTheme: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val controller = rememberYandexMapController()
    val accent = scheme.primary.toArgb()
    val selectedVehicle = vehicles.firstOrNull { it.id == selectedVehicleId }
    val markers = remember(vehicles, selectedVehicleId) {
        vehicles.take(160).map { vehicle ->
            YandexMapMarker(
                id = "vehicle:${vehicle.id}",
                point = GeoPoint(vehicle.lat, vehicle.lon),
                style = YandexMarkerStyle.VEHICLE,
                label = vehicle.routeNumber,
                title = vehicle.routeNumber,
                tint = modeTint(vehicle.mode),
                zIndex = if (vehicle.id == selectedVehicleId) 100f else 10f,
            )
        }
    }
    val filterModes = listOf<TransitMode?>(null, TransitMode.BUS, TransitMode.TRAM, TransitMode.TROLLEYBUS)

    LaunchedEffect(controller.isReady) {
        if (controller.isReady) {
            controller.moveTo(GeoPoint(59.94, 30.31), 10.2f, animate = false)
        }
    }

    Column(modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .height(286.dp)
                .clip(RoundedCornerShape(32.dp)),
        ) {
            if (inspection || mapAvailable) {
                YandexMap(
                    controller = controller,
                    modifier = Modifier.fillMaxSize(),
                    markers = markers,
                    nightMode = darkTheme,
                    accentColor = accent.toLong() and 0xFFFFFFFFL,
                    logoPosition = MapLogoPosition(
                        horizontal = HorizontalAlignment.LEFT,
                        vertical = VerticalAlignment.BOTTOM,
                        horizontalPaddingDp = 12,
                        verticalPaddingDp = 10,
                    ),
                    onMarkerTap = { id ->
                        if (id.startsWith("vehicle:")) {
                            val vehicleId = id.removePrefix("vehicle:")
                            onSelectVehicle(if (selectedVehicleId == vehicleId) null else vehicleId)
                        }
                    },
                    onMapTap = { onSelectVehicle(null) },
                )
            } else {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.DirectionsTransit, contentDescription = null, modifier = Modifier.size(42.dp), tint = scheme.primary)
                        Spacer(Modifier.height(10.dp))
                        Text("Карта недоступна", style = MaterialTheme.typography.titleMediumEmphasized)
                        Text(
                            if (!YandexConfig.hasApiKey) {
                                "Без ключа MapKit LIVE-позиции машин доступны списком ниже."
                            } else {
                                "Онлайн-карты выключены в настройках — LIVE-позиции доступны списком ниже."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Status pill on top of the map.
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(50),
                color = scheme.surfaceContainerLowest.copy(alpha = 0.94f),
                contentColor = scheme.onSurface,
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF2E9B62)),
                    )
                    Text(
                        text = "LIVE · ${vehicles.size} из $totalCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ORGP Санкт-Петербурга · обновлено $updatedAt",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Координаты и бортовые номера — из открытого API портала",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Обновить", tint = scheme.primary)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            filterModes.forEach { mode ->
                val selected = mode == filterMode
                FilterPill(
                    label = mode?.let { modeTitle(it) } ?: "Все",
                    icon = mode?.icon() ?: Icons.Rounded.DirectionsTransit,
                    selected = selected,
                    onClick = { onFilterChange(if (selected) null else mode) },
                )
            }
        }

        if (selectedVehicle != null) {
            SpbSelectedVehicleCard(
                vehicle = selectedVehicle,
                onClose = { onSelectVehicle(null) },
                onFocus = { controller.moveTo(GeoPoint(selectedVehicle.lat, selectedVehicle.lon), 13.5f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        when {
            loading && vehicles.isEmpty() -> LoadingState("Загружаем LIVE-координаты транспорта…")
            error != null && vehicles.isEmpty() -> ErrorState(error, onRetry = onRefresh)
            vehicles.isEmpty() -> EmptyState("Сейчас нет машин в выбранном фильтре", "Портал ORGP не вернул транспорт для этого вида.")
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (error != null) {
                    item(key = "stale") {
                        Text(error, style = MaterialTheme.typography.labelSmall, color = scheme.error, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
                item(key = "count") {
                    Text(
                        text = "На линии · ${vehicles.size} ${pluralRu(vehicles.size, "машина", "машины", "машин")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                val shown = vehicles.take(120)
                items(shown, key = { it.id }) { vehicle ->
                    SpbVehicleRow(
                        vehicle = vehicle,
                        selected = vehicle.id == selectedVehicleId,
                        onClick = {
                            onSelectVehicle(if (selectedVehicleId == vehicle.id) null else vehicle.id)
                            controller.moveTo(GeoPoint(vehicle.lat, vehicle.lon), 13.5f)
                        },
                    )
                }
                if (vehicles.size > shown.size) {
                    item(key = "more") {
                        Text(
                            text = "Показаны первые ${shown.size} из ${vehicles.size}; на карте — до 160 ближайших машин.",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        selected = selected,
        shape = RoundedCornerShape(50),
        color = if (selected) scheme.secondaryContainer else scheme.surfaceContainerLow,
        contentColor = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun SpbSelectedVehicleCard(
    vehicle: SpbVehicle,
    onClose: () -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerHighest,
        contentColor = scheme.onSurface,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ModeBadge(vehicle.routeNumber, vehicle.mode, size = 48)
            Column(modifier = Modifier.weight(1f)) {
                Text("${modeTitle(vehicle.mode)} · маршрут ${vehicle.routeNumber}", style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "Борт № ${vehicle.vehicleLabel.ifBlank { "—" }} · направление ${vehicle.direction + 1} · ${formatIsoTime(vehicle.updatedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            IconButton(onClick = onFocus) { Icon(Icons.Rounded.Place, contentDescription = "Показать на карте") }
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Закрыть") }
        }
    }
}

@Composable
private fun ModeBadge(number: String, mode: TransitMode, size: Int = 46) {
    val color = Color(modeTint(mode))
    Surface(
        modifier = Modifier.size(size.dp),
        shape = RoundedCornerShape((size * 0.34f).dp),
        color = color,
        contentColor = color.onColor(),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = number,
                style = MaterialTheme.typography.titleSmallEmphasized,
                fontWeight = FontWeight.Bold,
                fontSize = when {
                    number.length <= 2 -> (size * 0.36f).sp
                    number.length == 3 -> (size * 0.28f).sp
                    else -> (size * 0.23f).sp
                },
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SpbVehicleRow(
    vehicle: SpbVehicle,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        selected = selected,
        shape = RoundedCornerShape(24.dp),
        color = if (selected) scheme.surfaceContainerHighest else scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        border = if (selected) androidx.compose.foundation.BorderStroke(1.5.dp, scheme.primary) else null,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModeBadge(vehicle.routeNumber, vehicle.mode)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Маршрут ${vehicle.routeNumber} · ${modeTitle(vehicle.mode)}",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Борт № ${vehicle.vehicleLabel.ifBlank { "—" }} · направление ${vehicle.direction + 1} · ${formatIsoTime(vehicle.updatedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SpbRoutesTab(
    routes: List<SpbRoute>,
    loading: Boolean,
    error: String?,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenRoute: (SpbRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val filtered = remember(routes, query) {
        val q = normalize(query)
        if (q.isBlank()) routes.sortedWith(compareBy({ it.number.length }, { it.number }, { it.name }))
        else routes.filter { normalize(it.number).contains(q) || normalize(it.name).contains(q) }
            .sortedWith(compareBy({ !normalize(it.number).startsWith(q) }, { it.number.length }, { it.number }))
    }
    Column(modifier) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp),
            placeholder = { Text("Номер маршрута или улица: 29, 326, метро…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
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
        Text(
            text = "Маршруты и остановки: $SPB_SOURCE",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        when {
            loading -> LoadingState("Загружаем маршруты Санкт-Петербурга…")
            error != null -> ErrorState(error, onRetry = {})
            filtered.isEmpty() -> EmptyState("Маршруты не найдены", "Попробуйте номер маршрута или часть названия остановки.")
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "count") {
                    Text(
                        "Найдено: ${filtered.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
                items(filtered.take(250), key = { it.id }) { route ->
                    SpbRouteRow(route = route, onClick = { onOpenRoute(route) })
                }
                if (filtered.size > 250) {
                    item(key = "more") {
                        Text(
                            "Уточните запрос — показаны первые 250 из ${filtered.size} маршрутов.",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpbRouteRow(route: SpbRoute, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(46.dp),
                shape = RoundedCornerShape(16.dp),
                color = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        route.number,
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        fontSize = if (route.number.length <= 3) 15.sp else 12.sp,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Маршрут ${route.number}", style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1)
                Text(
                    route.name.ifBlank { "Маршрут Санкт-Петербурга" },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpbRouteSheet(
    route: SpbRoute,
    liveVehicles: List<SpbVehicle>,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val inspection = LocalInspectionMode.current
    var detail by remember(route.id) { mutableStateOf<SpbRouteDetail?>(null) }
    var loading by remember(route.id) { mutableStateOf(!inspection) }
    var error by remember(route.id) { mutableStateOf<String?>(null) }
    var retryNonce by remember(route.id) { mutableIntStateOf(0) }
    var selectedStop by remember(route.id) { mutableStateOf<SpbStop?>(null) }

    LaunchedEffect(route.id, retryNonce) {
        if (inspection) return@LaunchedEffect
        loading = true
        try {
            detail = SpbOrgpApi.fetchRouteDetail(route.id)
            error = null
        } catch (e: Exception) {
            error = "Не удалось получить остановки маршрута с портала ORGP"
        }
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        val stop = selectedStop
        if (stop != null) {
            SpbStopBoardPanel(stop = stop, onBack = { selectedStop = null })
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.9f)
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Surface(
                        modifier = Modifier.size(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(route.number, style = MaterialTheme.typography.titleMediumEmphasized, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Маршрут ${route.number}" + (detail?.let { " · ${modeTitle(it.mode)}" } ?: ""),
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            route.name.ifBlank { "Санкт-Петербург" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Закрыть") }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer,
                    ) {
                        Text(
                            "На линии сейчас: ${liveVehicles.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    detail?.price?.let { price ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = scheme.surfaceContainerHigh,
                            contentColor = scheme.onSurface,
                        ) {
                            Text(
                                "Стоимость: $price ₽",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Остановки и геометрия: $SPB_SOURCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(10.dp))
                val detailError = error
                when {
                    loading -> LoadingState("Загружаем остановки маршрута…")
                    detailError != null -> ErrorState(detailError, onRetry = { retryNonce++ })
                    detail == null || detail!!.stops.isEmpty() -> EmptyState("Остановки не найдены", "Портал ORGP не вернул список остановок для маршрута.")
                    else -> LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                    ) {
                        item(key = "title") {
                            Text(
                                "Остановки · ${detail!!.stops.size}",
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        items(detail!!.stops, key = { it.id }) { s ->
                            Surface(
                                onClick = { selectedStop = s },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = scheme.surfaceContainerLowest,
                                contentColor = scheme.onSurface,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(modifier = Modifier.size(10.dp), shape = CircleShape, color = Color(modeTint(detail!!.mode))) {}
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s.name, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (s.road.isNotBlank()) {
                                            Text(s.road, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                                        }
                                    }
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpbStopBoardPanel(stop: SpbStop, onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val inspection = LocalInspectionMode.current
    var board by remember(stop.id) { mutableStateOf<SpbStopBoard?>(null) }
    var loading by remember(stop.id) { mutableStateOf(!inspection) }
    var error by remember(stop.id) { mutableStateOf<String?>(null) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(stop.id, refreshNonce) {
        if (inspection) return@LaunchedEffect
        loading = true
        try {
            board = SpbOrgpApi.fetchStopBoard(stop.id)
            error = null
        } catch (e: Exception) {
            error = "Не удалось получить табло остановки"
        }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.8f)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад к маршруту") }
            Column(modifier = Modifier.weight(1f)) {
                Text(stop.name, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Остановка · ${stop.road.ifBlank { "Санкт-Петербург" }}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            IconButton(onClick = { refreshNonce++ }) { Icon(Icons.Rounded.Refresh, contentDescription = "Обновить") }
        }
        Text(
            "Ближайшие рейсы по расписанию портала ORGP. LIVE-положение машин смотрите на вкладке «Сейчас».",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        )
        val boardError = error
        when {
            loading -> LoadingState("Загружаем табло остановки…")
            boardError != null -> ErrorState(boardError, onRetry = { refreshNonce++ })
            board == null || board!!.arrivals.isEmpty() -> EmptyState("Рейсов сейчас нет", "Портал ORGP не вернул ближайшие прибытия для этой остановки.")
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(board!!.arrivals, key = { "${it.routeNumber}_${it.arrivalTime}_${it.destination}" }) { arrival ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = scheme.surfaceContainerLowest,
                        contentColor = scheme.onSurface,
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ModeBadge(arrival.routeNumber, arrival.mode, size = 42)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${modeTitle(arrival.mode)} · маршрут ${arrival.routeNumber}", style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1)
                                Text(arrival.destination, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Text(arrival.arrivalTime, style = MaterialTheme.typography.titleMediumEmphasized, color = scheme.primary)
                        }
                    }
                }
            }
        }
    }
}

// ===========================================================================
// Moscow: route search, route stops and online arrival forecasts
// ===========================================================================

@Composable
private fun MoscowTransportContent(
    inspection: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("1") }
    var submittedQuery by rememberSaveable { mutableStateOf("1") }
    var suggestions by remember { mutableStateOf(if (inspection) previewMoscowSuggestions else emptyList()) }
    var loading by remember { mutableStateOf(!inspection) }
    var error by remember { mutableStateOf<String?>(null) }
    var searchNonce by remember { mutableIntStateOf(0) }
    var selectedRoute by remember { mutableStateOf<MoscowRouteSuggestion?>(null) }

    LaunchedEffect(submittedQuery, searchNonce) {
        if (inspection) return@LaunchedEffect
        val q = submittedQuery.trim()
        if (q.isEmpty()) {
            suggestions = emptyList()
            loading = false
            error = null
            return@LaunchedEffect
        }
        loading = true
        try {
            suggestions = MoscowAppApi.suggestRoutes(q)
            error = null
        } catch (e: Exception) {
            error = "Нет связи с API Московского транспорта"
        }
        loading = false
    }

    Column(modifier) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp),
            placeholder = { Text("Номер маршрута: 1, м1, А, 14…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                        }
                    }
                    IconButton(onClick = { submittedQuery = query; searchNonce++ }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Найти маршрут")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submittedQuery = query; searchNonce++ }),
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("1", "м1", "А", "14", "м7").forEach { quick ->
                FilterPill(
                    label = quick,
                    icon = Icons.Rounded.DirectionsBus,
                    selected = submittedQuery == quick && query == quick,
                    onClick = { query = quick; submittedQuery = quick },
                )
            }
        }
        Text(
            text = "Онлайн-прогнозы прибытия и маршруты: $MOSCOW_SOURCE",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
        )
        Spacer(Modifier.height(6.dp))
        val searchError = error
        when {
            submittedQuery.isBlank() -> EmptyState("Найдите маршрут Москвы", "Введите номер маршрута или выберите быстрый запрос выше.")
            loading -> LoadingState("Ищем маршрут в API Московского транспорта…")
            searchError != null && suggestions.isEmpty() -> ErrorState(searchError, onRetry = { searchNonce++ })
            suggestions.isEmpty() -> EmptyState("Маршрут не найден", "Попробуйте номер без пробелов: 1, м1, А или 14.")
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "count") {
                    Text(
                        "Найдено: ${suggestions.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
                items(suggestions, key = { it.id }) { route ->
                    MoscowSuggestionRow(route = route, onClick = { selectedRoute = route })
                }
            }
        }
    }

    val route = selectedRoute
    if (route != null) {
        MoscowRouteSheet(route = route, onDismiss = { selectedRoute = null })
    }
}

@Composable
private fun MoscowSuggestionRow(route: MoscowRouteSuggestion, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color = Color(route.color)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(16.dp),
                color = color,
                contentColor = color.onColor(),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        route.number,
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        fontSize = if (route.number.length <= 3) 15.sp else 12.sp,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("${route.typeLabel} · маршрут ${route.number}", style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(route.description.ifBlank { "Москва" }, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoscowRouteSheet(route: MoscowRouteSuggestion, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val inspection = LocalInspectionMode.current
    var detail by remember(route.id) { mutableStateOf<MoscowRouteDetail?>(null) }
    var loading by remember(route.id) { mutableStateOf(!inspection) }
    var error by remember(route.id) { mutableStateOf<String?>(null) }
    var retryNonce by remember(route.id) { mutableIntStateOf(0) }
    var directionIndex by remember(route.id) { mutableIntStateOf(0) }
    var selectedStop by remember(route.id) { mutableStateOf<MoscowStop?>(null) }

    LaunchedEffect(route.id, retryNonce) {
        if (inspection) return@LaunchedEffect
        loading = true
        try {
            detail = MoscowAppApi.fetchRouteDetail(route.id)
            error = null
        } catch (e: Exception) {
            error = "Не удалось загрузить маршрут из API Московского транспорта"
        }
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        val stop = selectedStop
        if (stop != null) {
            MoscowStopBoardPanel(stop = stop, onBack = { selectedStop = null })
        } else {
            val directions = detail?.directions.orEmpty()
            val direction: MoscowDirection? = directions.getOrNull(directionIndex.coerceIn(0, (directions.size - 1).coerceAtLeast(0)))
            val path = direction?.paths?.maxByOrNull { it.stops.size }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.9f)
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Surface(
                        modifier = Modifier.size(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(route.color),
                        contentColor = Color(route.color).onColor(),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(route.number, style = MaterialTheme.typography.titleMediumEmphasized, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${route.typeLabel} · маршрут ${route.number}",
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            when {
                                direction != null && direction.from.isNotBlank() -> "${direction.from} → ${direction.to}"
                                else -> route.description.ifBlank { "Москва" }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Закрыть") }
                }
                if (directions.size > 1) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        directions.forEachIndexed { index, dir ->
                            FilterPill(
                                label = if (index == 0) "Туда" else "Обратно",
                                icon = Icons.Rounded.Route,
                                selected = index == directionIndex,
                                onClick = { directionIndex = index },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Данные маршрута: $MOSCOW_SOURCE. Нажмите на остановку, чтобы увидеть онлайн-прогноз прибытия.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 3,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(10.dp))
                val detailError = error
                when {
                    loading -> LoadingState("Загружаем остановки маршрута…")
                    detailError != null -> ErrorState(detailError, onRetry = { retryNonce++ })
                    detail == null || path == null || path.stops.isEmpty() -> EmptyState("Остановки не найдены", "API Московского транспорта не вернул остановки для этого маршрута.")
                    else -> LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                    ) {
                        item(key = "title") {
                            Text(
                                "Остановки · ${path.stops.size}",
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        items(path.stops, key = { it.id }) { s ->
                            Surface(
                                onClick = { selectedStop = s },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = scheme.surfaceContainerLowest,
                                contentColor = scheme.onSurface,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(modifier = Modifier.size(10.dp), shape = CircleShape, color = Color(path.color)) {}
                                    Spacer(Modifier.width(10.dp))
                                    Text(s.name, style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoscowStopBoardPanel(stop: MoscowStop, onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val inspection = LocalInspectionMode.current
    var forecast by remember(stop.id) { mutableStateOf<MoscowStopForecast?>(null) }
    var loading by remember(stop.id) { mutableStateOf(!inspection) }
    var error by remember(stop.id) { mutableStateOf<String?>(null) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var tick by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }

    LaunchedEffect(stop.id, refreshNonce) {
        if (inspection) return@LaunchedEffect
        loading = forecast == null
        while (true) {
            try {
                forecast = MoscowAppApi.fetchStopForecast(stop.id)
                error = null
            } catch (e: Exception) {
                error = if (forecast == null) "Не удалось получить онлайн-прогноз прибытия" else "Показан последний полученный прогноз"
            }
            loading = false
            tick = System.currentTimeMillis() / 1000L
            delay(20_000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.85f)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад к маршруту") }
            Column(modifier = Modifier.weight(1f)) {
                Text(stop.name, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "Онлайн-прогноз прибытия · Московский транспорт",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { refreshNonce++ }) { Icon(Icons.Rounded.Refresh, contentDescription = "Обновить") }
        }
        Text(
            text = "Источник: $MOSCOW_SOURCE · время до прибытия обновляется автоматически.",
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        )
        val forecastError = error
        when {
            loading -> LoadingState("Загружаем онлайн-прогноз прибытия…")
            forecastError != null && forecast == null -> ErrorState(forecastError, onRetry = { refreshNonce++ })
            forecast == null || forecast!!.arrivals.isEmpty() -> EmptyState("Прогнозов пока нет", "API Московского транспорта не вернул ближайшие прибытия для этой остановки.")
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (forecastError != null) {
                    item(key = "stale") {
                        Text(forecastError, style = MaterialTheme.typography.labelSmall, color = scheme.error)
                    }
                }
                items(forecast!!.arrivals, key = { it.routeId }) { arrival ->
                    MoscowArrivalRow(arrival)
                }
            }
        }
    }
}

@Composable
private fun MoscowArrivalRow(arrival: MoscowArrival) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModeBadge(arrival.routeNumber, arrival.mode, size = 44)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${modeTitle(arrival.mode)} · маршрут ${arrival.routeNumber}",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "до «${arrival.destination}»",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = arrival.minutes.joinToString(" · ") { m -> if (m == 0) "<1 мин" else "$m мин" },
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = scheme.primary,
                    textAlign = TextAlign.End,
                )
                Text("прибытие", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

// ===========================================================================
// Shared states
// ===========================================================================

@Composable
private fun LoadingState(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(34.dp), strokeWidth = 3.dp)
        Spacer(Modifier.height(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.DirectionsTransit, contentDescription = null, modifier = Modifier.size(38.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.titleSmallEmphasized, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text("Проверьте подключение к интернету и повторите попытку.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Button(onClick = onRetry, shape = RoundedCornerShape(24.dp)) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Повторить")
        }
    }
}

@Composable
private fun EmptyState(title: String, text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(modifier = Modifier.size(64.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.DirectionsTransit, contentDescription = null, modifier = Modifier.size(30.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMediumEmphasized, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

// ===========================================================================
// Preview-only fixtures (real API snapshots; never used on a device)
// ===========================================================================

private val previewSpbVehicles = listOf(
    SpbVehicle("1119:4256", 1119, "29", TransitMode.TRAM, 59.8969, 30.3183, "1403", 268, "2026-12-30T06:20:55Z", 11),
    SpbVehicle("1291:35865", 1291, "326", TransitMode.BUS, 59.8885, 30.5236, "8279", 138, "2026-12-30T06:20:55Z", 115),
    SpbVehicle("9609:37375", 9609, "90", TransitMode.TROLLEYBUS, 59.9423, 30.2760, "3021", 150, "2026-12-30T06:20:53Z", 10),
    SpbVehicle("1118:32746", 1118, "27", TransitMode.TRAM, 59.8787, 30.3496, "7921", 26, "2026-12-30T06:20:55Z", 13),
)

private val previewSpbRoutes = listOf(
    SpbRoute(1119, "29", "Конечная станция Мясокомбинат — Ул. Ленсовета"),
    SpbRoute(1291, "326", "Ул. Маршала Тухачевского — Ординарная ул."),
    SpbRoute(1062, "1", "Ул. Маршала Тухачевского — Ординарная ул."),
    SpbRoute(3449, "1", "Детская ул. — ул. Кораблестроителей"),
)

private val previewMoscowSuggestions = listOf(
    MoscowRouteSuggestion("preview-1", "1", "Автобус", "14-й микрорайон – СТО ВАЗ", TransitMode.BUS, 0xFFC2E6FF),
    MoscowRouteSuggestion("preview-2", "м1", "Автобус", "Метро «Новаторская» – Больница РЖД", TransitMode.BUS, 0xFFC2E6FF),
    MoscowRouteSuggestion("preview-3", "А", "Трамвай", "МЦД Калитники – Метро «Чистые пруды»", TransitMode.TRAM, 0xFFFF9BD2),
)
