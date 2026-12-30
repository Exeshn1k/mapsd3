package com.mapsd3.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mapsd3.data.MetroLine
import com.mapsd3.data.TransitData
import com.mapsd3.data.TransitMode
import com.mapsd3.data.TransitRoute
import com.mapsd3.data.TransitStop
import com.mapsd3.geo.GeoLatLon
import com.mapsd3.metro.MetroLineBadge
import com.mapsd3.transport.MoscowLiveStopResolver
import com.mapsd3.transport.MoscowStopForecast
import com.mapsd3.ui.components.LiveDot
import com.mapsd3.ui.components.pluralRu
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.cos

/** Maps the offline Moscow canvas coordinates (1000 x 760, 14 m/unit) to WGS-84. */
object TransitMapGeo {
    private const val CENTER_LAT = 55.7558
    private const val CENTER_LON = 37.6173
    private const val METERS_PER_UNIT = 14.0
    private const val METERS_PER_DEGREE = 111_320.0

    fun stopPoint(stop: TransitStop): GeoLatLon {
        val lat = CENTER_LAT - (stop.y - 380f) * METERS_PER_UNIT / METERS_PER_DEGREE
        val lon = CENTER_LON + (stop.x - 500f) * METERS_PER_UNIT /
            (METERS_PER_DEGREE * cos(Math.toRadians(CENTER_LAT)))
        return GeoLatLon(lat, lon)
    }
}

fun transitModeColor(mode: TransitMode): Long = when (mode) {
    TransitMode.BUS -> 0xFF0F766E
    TransitMode.TRAM -> 0xFFB45309
    TransitMode.TROLLEYBUS -> 0xFF1D4ED8
    TransitMode.ELECTRIC_BUS -> 0xFF2E7D32
    TransitMode.METRO -> 0xFFD41317
    TransitMode.MCC -> 0xFFE4572E
}

fun transitModeLetter(mode: TransitMode): String = when (mode) {
    TransitMode.BUS -> "А"
    TransitMode.TRAM -> "Т"
    TransitMode.TROLLEYBUS -> "Тб"
    TransitMode.ELECTRIC_BUS -> "Э"
    TransitMode.METRO -> "М"
    TransitMode.MCC -> "МЦК"
}

fun transitModeLabel(mode: TransitMode): String = when (mode) {
    TransitMode.BUS -> "Автобус"
    TransitMode.TRAM -> "Трамвай"
    TransitMode.TROLLEYBUS -> "Троллейбус"
    TransitMode.ELECTRIC_BUS -> "Электробус"
    TransitMode.METRO -> "Метро"
    TransitMode.MCC -> "МЦК"
}

fun transitRoutePoints(route: TransitRoute): List<Pair<TransitStop, GeoLatLon>> =
    route.stops.mapNotNull { id ->
        TransitData.stopById(id)?.let { stop -> stop to TransitMapGeo.stopPoint(stop) }
    }

@Composable
fun TransitRouteBadge(
    number: String,
    color: Long,
    modifier: Modifier = Modifier,
    size: Int = 40,
) {
    val argb = color.toInt()
    val c = Color(argb)
    val textColor = if ((0.2126 * ((argb shr 16) and 0xFF) + 0.7152 * ((argb shr 8) and 0xFF) + 0.0722 * (argb and 0xFF)) / 255.0 > 0.62) {
        Color(0xFF141414)
    } else {
        Color.White
    }
    Surface(
        modifier = modifier.size(size.dp),
        shape = RoundedCornerShape((size * 0.34f).dp),
        color = c,
        contentColor = textColor,
        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.08f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = number,
                style = MaterialTheme.typography.titleSmallEmphasized,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

private enum class LiveForecastState { LOADING, READY, EMPTY, UNAVAILABLE }

private fun departureMinutesLabel(minutes: Int): String =
    if (minutes <= 0) "сейчас" else "через $minutes мин"

/**
 * Bottom sheet for a transit stop: lists every route serving the stop with the local timetable and
 * next departures, optionally enriches the stop with the real online forecast of Moscow transport,
 * and after choosing a route shows its timetable plus the full path with all stops in order.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransitStopRoutesSheet(
    stop: TransitStop,
    selectedRouteId: String?,
    onSelectRoute: (TransitRoute) -> Unit,
    onBackToRoutes: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val inspection = LocalInspectionMode.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val routes = remember(stop.id) { TransitData.routesForStop(stop.id) }
    val selectedRoute = selectedRouteId?.let { TransitData.routeById(it) }
    val stopDepartures = remember(stop.id) { TransitData.departuresForStop(stop.id, limit = 24) }

    var liveForecast by remember(stop.id) { mutableStateOf<MoscowStopForecast?>(null) }
    var liveState by remember(stop.id) { mutableStateOf(LiveForecastState.LOADING) }
    var liveRetry by remember(stop.id) { mutableIntStateOf(0) }
    LaunchedEffect(stop.id, liveRetry, inspection) {
        if (inspection) {
            liveState = LiveForecastState.UNAVAILABLE
            return@LaunchedEffect
        }
        liveState = LiveForecastState.LOADING
        val point = TransitMapGeo.stopPoint(stop)
        val forecast = withTimeoutOrNull(12_000L) {
            runCatching { MoscowLiveStopResolver.resolveStopForecast(stop.id, point.lat, point.lon) }.getOrNull()
        }
        if (forecast == null) {
            liveForecast = null
            liveState = LiveForecastState.UNAVAILABLE
        } else {
            liveForecast = forecast
            liveState = if (forecast.arrivals.isEmpty()) LiveForecastState.EMPTY else LiveForecastState.READY
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        if (selectedRoute == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier.size(46.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.DirectionsBus, contentDescription = null, modifier = Modifier.size(24.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stop.name, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            buildString {
                                append(stop.district)
                                if (stop.modes.isNotEmpty()) append(" · ")
                                append(stop.modes.joinToString(" · ") { transitModeLabel(it) })
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Закрыть") }
                }
                Spacer(Modifier.height(10.dp))
                LiveForecastPanel(
                    state = liveState,
                    forecast = liveForecast,
                    onRetry = { liveRetry++ },
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Маршруты и расписание на остановке",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Spacer(Modifier.height(10.dp))
                if (routes.isEmpty()) {
                    Text(
                        "Для этой остановки в локальном наборе нет данных о маршрутах. Попробуйте другую остановку.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 390.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(routes, key = { it.id }) { route ->
                            val routeDepartures = stopDepartures.filter { it.routeId == route.id }.take(3)
                            val routeSchedule = TransitData.scheduleForRoute(route.id).firstOrNull()
                            Surface(
                                onClick = { onSelectRoute(route) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                                color = scheme.surfaceContainerLowest,
                                contentColor = scheme.onSurface,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TransitRouteBadge(number = route.number, color = route.color)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            route.name,
                                            style = MaterialTheme.typography.titleSmallEmphasized,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            buildString {
                                                append(transitModeLabel(route.mode))
                                                append(" · ${route.stops.size} ${pluralRu(route.stops.size, "остановка", "остановки", "остановок")}")
                                                if (routeSchedule != null) append(" · каждые ${routeSchedule.intervalMinutes} мин")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (routeDepartures.isNotEmpty()) {
                                            Text(
                                                "Ближайшие: " + routeDepartures.joinToString(" · ") { departureMinutesLabel(it.minutes) },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = scheme.primary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (routeSchedule != null) {
                                            Text(
                                                "Расписание: ${routeSchedule.start}–${routeSchedule.end}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Открыть маршрут")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBackToRoutes) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "К списку маршрутов")
                    }
                    TransitRouteBadge(number = selectedRoute.number, color = selectedRoute.color, size = 44)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${selectedRoute.number} · ${selectedRoute.name}",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${transitModeLabel(selectedRoute.mode)} · ${selectedRoute.stops.size} ${pluralRu(selectedRoute.stops.size, "остановка", "остановки", "остановок")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Закрыть") }
                }
                Spacer(Modifier.height(10.dp))
                val routeSchedule = remember(selectedRoute.id) { TransitData.scheduleForRoute(selectedRoute.id) }
                val routeDepartures = stopDepartures.filter { it.routeId == selectedRoute.id }.take(4)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = scheme.surfaceContainerLowest,
                    contentColor = scheme.onSurface,
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Расписание движения", style = MaterialTheme.typography.titleSmallEmphasized, modifier = Modifier.weight(1f))
                            Text("локальные данные", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(6.dp))
                        routeSchedule.forEach { day ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(day.dayType, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(104.dp))
                                Text("${day.start}–${day.end}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                                Text("каждые ${day.intervalMinutes} мин", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                            }
                        }
                        if (routeDepartures.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "От остановки «${stop.name}»",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                routeDepartures.forEach { departure ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = scheme.primaryContainer,
                                        contentColor = scheme.onPrimaryContainer,
                                    ) {
                                        Text(
                                            departureMinutesLabel(departure.minutes),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Путь маршрута со всеми остановками",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    items(selectedRoute.stops, key = { it }) { stopId ->
                        val routeStop = TransitData.stopById(stopId)
                        val index = selectedRoute.stops.indexOf(stopId)
                        val isCurrent = stopId == stop.id
                        val isLast = index == selectedRoute.stops.lastIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isCurrent) scheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                                    RoundedCornerShape(14.dp),
                                )
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.width(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(13.dp)
                                        .background(
                                            if (isCurrent) Color(selectedRoute.color.toInt()) else scheme.surfaceContainerLowest,
                                            CircleShape,
                                        ),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(13.dp)
                                            .background(
                                                if (isCurrent) scheme.primary else scheme.onSurfaceVariant,
                                                CircleShape,
                                            ),
                                    )
                                }
                                if (!isLast) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(26.dp)
                                            .background(Color(selectedRoute.color.toInt()).copy(alpha = 0.45f)),
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    routeStop?.name ?: stopId,
                                    style = if (isCurrent) MaterialTheme.typography.titleSmallEmphasized else MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (isCurrent) {
                                    Text("Выбранная остановка", style = MaterialTheme.typography.labelSmall, color = scheme.primary)
                                }
                            }
                            Text(
                                "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Online arrival forecast for the stop. Shows an honest loading/empty/unavailable state and never
 * invents real-time arrivals when the public Moscow transport API cannot resolve this stop.
 */
@Composable
private fun LiveForecastPanel(
    state: LiveForecastState,
    forecast: MoscowStopForecast?,
    onRetry: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state == LiveForecastState.READY) {
                    LiveDot(label = "Онлайн-прибытие")
                } else {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Онлайн-прибытие", style = MaterialTheme.typography.titleSmallEmphasized)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    if (state == LiveForecastState.READY && forecast != null && forecast.stopName.isNotBlank()) {
                        forecast.stopName
                    } else {
                        "Московский транспорт"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            when (state) {
                LiveForecastState.LOADING -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Уточняем онлайн-прогноз по ближайшей реальной остановке…", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                LiveForecastState.READY -> {
                    val arrivals = forecast?.arrivals.orEmpty()
                    arrivals.take(5).forEach { arrival ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TransitRouteBadge(number = arrival.routeNumber, color = arrival.color, size = 30)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "до «${arrival.destination.ifBlank { "конечная" }}»",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    transitModeLabel(arrival.mode),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                arrival.minutes.take(3).joinToString(" · ") { if (it <= 0) "сейчас" else "$it мин" },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = scheme.primary,
                                maxLines = 1,
                            )
                        }
                    }
                    if (forecast != null && forecast.arrivals.isEmpty()) {
                        Text("Онлайн-прогноз сейчас пуст — смотрите расписание ниже.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
                LiveForecastState.EMPTY -> Text(
                    "Онлайн-прогноз сейчас пуст — смотрите расписание ниже.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                LiveForecastState.UNAVAILABLE -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Онлайн-прогноз недоступен — показано локальное расписание.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onRetry) {
                        Text("Повторить", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

/** Compact card shown when a metro line is highlighted on the city map. */
@Composable
fun MetroLineHighlightCard(
    line: MetroLine,
    stationName: String?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    lineChoices: List<MetroLine> = emptyList(),
    onSelectLine: ((MetroLine) -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        shadowElevation = 12.dp,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetroLineBadge(
                    number = line.number,
                    color = Color(line.color),
                    textColor = Color(line.textColor),
                    size = 44.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = line.name,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append("Линия ${line.number} · ${line.stations.size} ${pluralRu(line.stations.size, "станция", "станции", "станций")}")
                            if (!stationName.isNullOrBlank()) append(" · ${stationName}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Ветка подсвечена на карте",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.primary,
                    )
                }
                Surface(
                    onClick = onClose,
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurfaceVariant,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Снять подсветку", modifier = Modifier.size(20.dp))
                    }
                }
            }
            if (lineChoices.size > 1 && onSelectLine != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Выберите ветку этой станции",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(lineChoices, key = { it.id }) { choice ->
                        val selected = choice.id == line.id
                        Surface(
                            onClick = { onSelectLine(choice) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) Color(choice.color) else scheme.surfaceContainerLowest,
                            contentColor = if (selected) Color(choice.textColor) else scheme.onSurface,
                            border = if (selected) null else BorderStroke(1.dp, scheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                MetroLineBadge(
                                    number = choice.number,
                                    color = Color(choice.color),
                                    textColor = Color(choice.textColor),
                                    size = 24.dp,
                                )
                                Text(choice.name, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Small legend chip explaining transit layers when zoomed out. */
@Composable
fun TransitHintPill(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = scheme.surfaceContainerHigh.copy(alpha = 0.94f),
        contentColor = scheme.onSurface,
        shadowElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(15.dp), tint = scheme.primary)
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.labelSmall)
        }
    }
}
