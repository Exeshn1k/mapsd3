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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.mapsd3.ui.components.pluralRu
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

/**
 * Bottom sheet for a transit stop: first lists every route serving the stop; after choosing a
 * route shows its full path with all stops in order. The map behind highlights the same route.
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val routes = remember(stop.id) { TransitData.routesForStop(stop.id) }
    val selectedRoute = selectedRouteId?.let { TransitData.routeById(it) }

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
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Маршруты, которые останавливаются здесь",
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
                            .heightIn(max = 380.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(routes, key = { it.id }) { route ->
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
                                            "${transitModeLabel(route.mode)} · ${route.stops.size} ${pluralRu(route.stops.size, "остановка", "остановки", "остановок")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                        )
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
                Spacer(Modifier.height(8.dp))
                Text(
                    "Путь маршрута со всеми остановками",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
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
