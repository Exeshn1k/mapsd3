package com.mapsd3.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Subway
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mapsd3.AppViewModel
import com.mapsd3.data.MetroLine
import com.mapsd3.data.MetroLineSummary
import com.mapsd3.data.MetroStation
import com.mapsd3.metro.MetroCity
import com.mapsd3.metro.MetroCityRegistry
import com.mapsd3.metro.MetroCityResolver
import com.mapsd3.metro.MetroColorContrast
import com.mapsd3.metro.MetroLineBadge
import com.mapsd3.metro.MetroReadabilityPolicy
import com.mapsd3.metro.MetroZoomTier
import com.mapsd3.metro.toArgbLong
import com.mapsd3.transport.MosMetroApi
import com.mapsd3.transport.MosMetroTrain
import com.mapsd3.ui.components.InfoPill
import com.mapsd3.ui.components.LiveDot
import com.mapsd3.ui.components.ScreenHeader
import com.mapsd3.ui.components.pluralRu
import com.mapsd3.ui.map.MapCameraState
import com.mapsd3.ui.map.MetroMap
import com.mapsd3.geo.GeoLatLon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

@Composable
fun MetroScreen(
    vm: AppViewModel,
    modifier: Modifier = Modifier,
    initialLineId: String? = null,
    initialStationId: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val camera = remember { MapCameraState(initialZoom = 1.285f) }
    val scope = rememberCoroutineScope()
    val inspection = LocalInspectionMode.current
    val chipListState = rememberLazyListState()
    val locationAccess = rememberOssLocationAccess()

    var activeLineId by rememberSaveable { mutableStateOf(initialLineId) }
    var selectedStationId by rememberSaveable { mutableStateOf(initialStationId) }
    var searchOpen by remember { mutableStateOf(false) }
    var lineSheetId by remember { mutableStateOf<String?>(null) }

    // City state: selected city is saved; detection outside the supported bbox shows an honest empty state.
    var cityId by rememberSaveable { mutableStateOf(MetroCityRegistry.defaultCity().id) }
    var cityUnavailable by rememberSaveable { mutableStateOf(false) }
    var detectPending by remember { mutableStateOf(false) }
    var detectStartedAt by remember { mutableLongStateOf(0L) }
    var locationMessage by remember { mutableStateOf<String?>(null) }
    var cityMenuOpen by remember { mutableStateOf(false) }

    val selectedCity = MetroCityRegistry.byId(cityId) ?: MetroCityRegistry.defaultCity()
    val source = MetroCityRegistry.sourceFor(selectedCity.id)
    val cityLines = remember(source) { source?.lines().orEmpty() }
    val showMap = !cityUnavailable && selectedCity.isAvailable && source != null && cityLines.isNotEmpty()
    val activeCity: MetroCity? = if (showMap) selectedCity else null
    val sourceLabel = if (selectedCity.sourceId == MetroCityRegistry.MOSCOW_SOURCE_ID) {
        "схема MosMetro"
    } else {
        "схема ${selectedCity.sourceId}"
    }

    val lineSummaries = remember(cityLines) {
        cityLines.map { line ->
            MetroLineSummary(
                id = line.id,
                number = line.number,
                name = line.name,
                color = line.color,
                stationCount = line.stations.size,
                description = line.description,
            )
        }
    }
    val lineLookup: (String) -> MetroLine? = remember(cityLines) {
        val byId = cityLines.associateBy { it.id }
        val byNumber = cityLines.associateBy { it.number }
        val lookup: (String) -> MetroLine? = { id -> byId[id] ?: byNumber[id] }
        lookup
    }
    val stationByApiLookup: (Int) -> MetroStation? = remember(cityLines) {
        val map = cityLines.asSequence().flatMap { it.stations.asSequence() }.associateBy { it.apiId }
        val lookup: (Int) -> MetroStation? = { apiId -> map[apiId] }
        lookup
    }
    val entries = remember(cityLines) {
        cityLines.flatMap { line -> line.stations.map { line to it } }
    }
    val activeLine = remember(cityLines, activeLineId) {
        activeLineId?.let { lineLookup(it) }
    }
    val selectedEntry = selectedStationId?.let { id -> entries.firstOrNull { it.second.id == id } }
    val zoomTier by remember(camera) {
        derivedStateOf { MetroReadabilityPolicy.tierFor(camera.zoom) }
    }

    fun resetMapView() {
        activeLineId = null
        selectedStationId = null
        lineSheetId = null
        scope.launch { camera.focusBounds(70f, 35f, 930f, 730f, fillX = 0.98f, fillY = 0.86f, verticalBias = 0f) }
    }

    fun applyDetectedPoint(point: GeoLatLon) {
        detectPending = false
        val detected = MetroCityResolver.detect(point.lat, point.lon)
        if (detected != null) {
            val changed = cityId != detected.id || cityUnavailable
            cityId = detected.id
            cityUnavailable = false
            locationMessage = null
            if (changed) {
                activeLineId = null
                selectedStationId = null
                scope.launch { camera.focusBounds(70f, 35f, 930f, 730f, fillX = 0.98f, fillY = 0.86f, verticalBias = 0f) }
            }
        } else {
            cityUnavailable = true
            locationMessage = null
            activeLineId = null
            selectedStationId = null
            lineSheetId = null
            searchOpen = false
        }
    }

    fun requestCityDetection() {
        if (inspection || detectPending) return
        detectPending = true
        detectStartedAt = System.currentTimeMillis()
        locationMessage = null
        locationAccess.request()
    }

    // Back steps out of a selected line before leaving the Metro tab.
    BackHandler(enabled = activeLineId != null && lineSheetId == null) {
        activeLineId = null
        selectedStationId = null
    }

    // Fresh coordinates from the system LocationManager (no Yandex/MapKit key needed).
    LaunchedEffect(detectPending, OssLocationHolder.lastPoint, OssLocationHolder.lastUpdatedAt, locationAccess.granted) {
        if (!detectPending) return@LaunchedEffect
        val point = OssLocationHolder.lastPoint ?: return@LaunchedEffect
        if (OssLocationHolder.lastUpdatedAt < detectStartedAt) return@LaunchedEffect
        applyDetectedPoint(point)
    }

    // Fallback: if no fresh fix arrived in time, use the last known point or explain the failure.
    LaunchedEffect(detectPending, detectStartedAt) {
        if (!detectPending || inspection) return@LaunchedEffect
        delay(12_000)
        if (detectPending) {
            val cached = OssLocationHolder.lastPoint
            if (cached != null) {
                applyDetectedPoint(cached)
            } else {
                detectPending = false
                locationMessage = "Не удалось получить координаты. Разрешите доступ к геолокации и попробуйте снова."
            }
        }
    }

    val lineBounds = remember(activeLineId, activeLine) {
        activeLine?.let { line ->
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            line.stations.forEach { s ->
                minX = minOf(minX, s.x)
                minY = minOf(minY, s.y)
                maxX = maxOf(maxX, s.x)
                maxY = maxOf(maxY, s.y)
            }
            floatArrayOf(minX - 55f, minY - 50f, maxX + 55f, maxY + 50f)
        }
    }

    LaunchedEffect(activeLineId, camera.viewport, inspection) {
        val b = lineBounds
        if (inspection && activeLineId != null && b != null && camera.viewport.width > 0) {
            camera.focusBounds(b[0], b[1], b[2], b[3], fillX = 0.82f, fillY = 0.72f, verticalBias = -0.04f)
        }
    }

    // Keep the active line's chip visible in the horizontal line picker.
    LaunchedEffect(activeLineId, inspection, lineSummaries) {
        val index = lineSummaries.indexOfFirst { it.id == activeLineId }
        if (index >= 0) {
            val target = index + 1
            if (inspection) chipListState.scrollToItem(target) else chipListState.animateScrollToItem(target)
        }
    }

    fun selectLine(line: MetroLine) {
        selectedStationId = null
        if (activeLineId == line.id) {
            activeLineId = null
            scope.launch { camera.focusBounds(70f, 35f, 930f, 730f, fillX = 0.98f, fillY = 0.86f, verticalBias = 0f) }
        } else {
            activeLineId = line.id
            val b = lineBounds
            scope.launch {
                if (b != null) {
                    camera.focusBounds(b[0], b[1], b[2], b[3], fillX = 0.82f, fillY = 0.70f, verticalBias = -0.04f)
                }
            }
        }
    }

    val stationCount = cityLines.sumOf { it.stations.size }
    val headerSubtitle = if (activeCity == null) {
        val where = if (cityUnavailable) "Город не определён" else selectedCity.name
        "$where · схема метро не подключена"
    } else {
        "${selectedCity.name} · ${cityLines.size} ${pluralRu(cityLines.size, "линия", "линии", "линий")} · " +
            "$stationCount ${pluralRu(stationCount, "станция", "станции", "станций")} · $sourceLabel"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.surface)
            .statusBarsPadding(),
    ) {
        ScreenHeader(
            title = "Метро",
            subtitle = headerSubtitle,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeaderRoundButton(icon = Icons.Rounded.Search, description = "Поиск станции") { searchOpen = true }
                    HeaderRoundButton(icon = Icons.Rounded.Palette, description = "Оформление") { vm.settingsOpen = true }
                }
            },
        )

        // City picker + auto-detection by location.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                Surface(
                    onClick = { cityMenuOpen = true },
                    shape = RoundedCornerShape(50),
                    color = scheme.surfaceContainerLow,
                    contentColor = scheme.onSurface,
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (cityUnavailable) "Город не определён" else selectedCity.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
                DropdownMenu(
                    expanded = cityMenuOpen,
                    onDismissRequest = { cityMenuOpen = false },
                    containerColor = scheme.surfaceContainerLow,
                ) {
                    MetroCityRegistry.cities.forEach { city ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(city.name, style = MaterialTheme.typography.titleSmallEmphasized)
                                    Text(
                                        text = if (city.isAvailable) city.region else (city.unavailableReason ?: city.region),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            },
                            leadingIcon = { Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = if (city.id == selectedCity.id && !cityUnavailable) {
                                { Icon(Icons.Rounded.Check, contentDescription = "Выбрано", modifier = Modifier.size(18.dp)) }
                            } else {
                                null
                            },
                            enabled = city.isAvailable,
                            onClick = {
                                cityMenuOpen = false
                                cityId = city.id
                                cityUnavailable = false
                                detectPending = false
                                locationMessage = null
                                resetMapView()
                            },
                        )
                    }
                }
            }

            Surface(
                onClick = { requestCityDetection() },
                enabled = !detectPending,
                shape = RoundedCornerShape(50),
                color = if (detectPending) scheme.surfaceContainerHigh else scheme.secondaryContainer,
                contentColor = if (detectPending) scheme.onSurfaceVariant else scheme.onSecondaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (detectPending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = scheme.primary,
                        )
                    } else {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = if (detectPending) "Определяем город…" else "Определить город",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (activeCity != null && cityLines.isNotEmpty()) {
            LazyRow(
                state = chipListState,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "all") {
                    MetroFilterChip(
                        label = "Все линии",
                        number = null,
                        color = scheme.primary,
                        textColor = scheme.onPrimary,
                        selected = activeLineId == null,
                        onClick = {
                            activeLineId = null
                            selectedStationId = null
                            scope.launch { camera.focusBounds(70f, 35f, 930f, 730f, fillX = 0.98f, fillY = 0.86f, verticalBias = 0f) }
                        },
                    )
                }
                items(lineSummaries, key = { it.id }) { summary ->
                    val selected = activeLineId == summary.id
                    val lineText = lineLookup(summary.id)?.textColor ?: 0xFFFFFFFFL
                    MetroFilterChip(
                        label = summary.name,
                        number = summary.number,
                        color = Color(summary.color),
                        textColor = Color(lineText),
                        selected = selected,
                        onClick = {
                            lineLookup(summary.id)?.let { selectLine(it) }
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                MetroMap(
                    camera = camera,
                    activeLineId = activeLineId,
                    selectedStationId = selectedStationId,
                    lines = cityLines,
                    onStationClick = { station ->
                        val entry = entries.firstOrNull { it.second.id == station.id }
                        if (selectedStationId == station.id) {
                            selectedStationId = null
                        } else {
                            selectedStationId = station.id
                            if (entry != null && activeLineId != null && activeLineId != entry.first.id && !station.isInterchange) {
                                activeLineId = entry.first.id
                            }
                            scope.launch {
                                camera.focusOn(
                                    station.x,
                                    station.y,
                                    targetZoom = max(camera.zoom, 1.9f),
                                    verticalBias = -0.12f,
                                )
                            }
                        }
                    },
                    onMapTap = { selectedStationId = null },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(28.dp)),
                )

                // Map controls.
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp)
                        .padding(top = 40.dp, bottom = if (selectedEntry != null) 360.dp else 150.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MapRoundButton(icon = Icons.Rounded.Add, contentDescription = "Приблизить") { camera.zoomBy(1.3f) }
                    MapRoundButton(icon = Icons.Rounded.Remove, contentDescription = "Отдалить") { camera.zoomBy(0.77f) }
                    MapRoundButton(icon = Icons.Rounded.Map, contentDescription = "Вся схема") {
                        activeLineId = null
                        selectedStationId = null
                        scope.launch { camera.focusBounds(70f, 35f, 930f, 730f, fillX = 0.98f, fillY = 0.86f, verticalBias = 0f) }
                    }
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
                            selectedEntry != null -> "station:${selectedEntry.second.id}"
                            activeLine != null -> "line:${activeLine.id}"
                            else -> "hint"
                        },
                        transitionSpec = {
                            (slideInVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 3 } + fadeIn()) togetherWith
                                (slideOutVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 4 } + fadeOut())
                        },
                        label = "metroBottomCard",
                    ) { key ->
                        when {
                            key.startsWith("station:") && selectedEntry != null -> MetroStationCard(
                                station = selectedEntry.second,
                                lineLookup = lineLookup,
                                stationByApi = stationByApiLookup,
                                liveTrainsEnabled = selectedCity.sourceId == MetroCityRegistry.MOSCOW_SOURCE_ID,
                                onClose = { selectedStationId = null },
                                onShowOnMap = {
                                    val station = selectedEntry.second
                                    vm.requestMapFocus(
                                        x = station.x,
                                        y = station.y,
                                        title = station.name,
                                        subtitle = "Станция метро · MosMetro",
                                    )
                                },
                                onLineInfo = { lineSheetId = selectedEntry.first.id },
                            )
                            key.startsWith("line:") && activeLine != null -> MetroLineCard(
                                line = activeLine,
                                sourceLabel = if (selectedCity.sourceId == MetroCityRegistry.MOSCOW_SOURCE_ID) "Схема MosMetro" else "Схема ${selectedCity.sourceId}",
                                onClose = {
                                    activeLineId = null
                                    selectedStationId = null
                                    scope.launch { camera.focusBounds(70f, 35f, 930f, 730f, fillX = 0.98f, fillY = 0.86f, verticalBias = 0f) }
                                },
                                onOpenScheme = { lineSheetId = activeLine.id },
                            )
                            else -> MetroHintCard(
                                overview = zoomTier == MetroZoomTier.OVERVIEW,
                                lineCount = cityLines.size,
                                stationCount = stationCount,
                            )
                        }
                    }
                }
            }
        } else {
            MetroCityUnavailableState(
                cityName = selectedCity.name,
                reason = selectedCity.unavailableReason,
                detectPending = detectPending,
                locationMessage = locationMessage,
                onOpenMoscow = {
                    cityId = MetroCityRegistry.MOSCOW_ID
                    cityUnavailable = false
                    detectPending = false
                    locationMessage = null
                    resetMapView()
                },
                onRetry = { requestCityDetection() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }

    if (searchOpen) {
        MetroStationSearchSheet(
            entries = entries,
            onSelect = { line, station ->
                searchOpen = false
                activeLineId = line.id
                selectedStationId = station.id
                scope.launch {
                    camera.focusOn(station.x, station.y, targetZoom = 2.05f, verticalBias = -0.1f)
                }
            },
            onDismiss = { searchOpen = false },
        )
    }

    val sheetLineId = lineSheetId
    if (sheetLineId != null) {
        MetroLineSheet(
            lineId = sheetLineId,
            lineLookup = lineLookup,
            sourceLabel = sourceLabel.replaceFirstChar { it.uppercase() },
            onSelectStation = { line, station ->
                lineSheetId = null
                activeLineId = line.id
                selectedStationId = station.id
                scope.launch {
                    camera.focusOn(station.x, station.y, targetZoom = 2.05f, verticalBias = -0.1f)
                }
            },
            onDismiss = { lineSheetId = null },
        )
    }
}

@Composable
private fun HeaderRoundButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description)
        }
    }
}

@Composable
private fun MetroFilterChip(
    label: String,
    number: String?,
    color: Color,
    textColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (selected) color else scheme.surfaceContainerLow,
        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
        label = "metroChipContainer",
    )
    val selectedContent = Color(
        MetroColorContrast.textOn(color.toArgbLong(), textColor.toArgbLong()),
    )
    val content by animateColorAsState(
        targetValue = if (selected) selectedContent else scheme.onSurface,
        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
        label = "metroChipContent",
    )
    Surface(
        onClick = onClick,
        selected = selected,
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content,
        border = BorderStroke(
            width = if (selected) 0.dp else 1.dp,
            color = if (selected) Color.Transparent else scheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(
                start = if (number != null) 6.dp else 14.dp,
                end = 12.dp,
                top = 5.dp,
                bottom = 5.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (number != null) {
                if (selected) {
                    val badgeSurface = scheme.surface
                    val surfaceArgb = badgeSurface.toArgbLong()
                    val ensured = Color(
                        MetroColorContrast.ensureContrast(
                            color = color.toArgbLong(),
                            background = surfaceArgb,
                            minRatio = MetroColorContrast.MIN_TEXT_CONTRAST,
                            darkTheme = MetroColorContrast.isDark(surfaceArgb),
                        ),
                    )
                    MetroLineBadge(
                        number = number,
                        color = badgeSurface,
                        textColor = ensured,
                        size = 26.dp,
                    )
                } else {
                    MetroLineBadge(
                        number = number,
                        color = color,
                        textColor = textColor,
                        size = 26.dp,
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MetroCityUnavailableState(
    cityName: String,
    reason: String?,
    detectPending: Boolean,
    locationMessage: String?,
    onOpenMoscow: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = scheme.surfaceContainerLow,
            contentColor = scheme.onSurface,
            shadowElevation = 6.dp,
            tonalElevation = 1.dp,
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    modifier = Modifier.size(68.dp),
                    shape = CircleShape,
                    color = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Схема метро для этого города пока не подключена",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when {
                        locationMessage != null -> locationMessage
                        detectPending -> "Определяем местоположение…"
                        reason != null -> "«$cityName»: $reason"
                        else -> "Мы определили местоположение вне зоны Москвы и Московской области. " +
                            "Сейчас доступна только официальная схема MosMetro; другие города добавляются " +
                            "только при наличии реального источника."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onOpenMoscow,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(Icons.Rounded.Subway, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Открыть Москву", style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onRetry,
                        enabled = !detectPending,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        if (detectPending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = scheme.primary,
                            )
                        } else {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Повторить", style = MaterialTheme.typography.titleSmallEmphasized, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetroHintCard(
    overview: Boolean,
    lineCount: Int,
    stationCount: Int,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(46.dp),
                shape = RoundedCornerShape(16.dp),
                color = scheme.secondaryContainer,
                contentColor = scheme.onSecondaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Subway, contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Исследуйте метро", style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    "Коснитесь станции на схеме или выберите линию сверху — ветка подсветится.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${lineCount} ${pluralRu(lineCount, "линия", "линии", "линий")}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                )
                Text(
                    "${stationCount} ${pluralRu(stationCount, "станция", "станции", "станций")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MetroStationCard(
    station: MetroStation,
    lineLookup: (String) -> MetroLine?,
    stationByApi: (Int) -> MetroStation?,
    liveTrainsEnabled: Boolean,
    onClose: () -> Unit,
    onShowOnMap: () -> Unit,
    onLineInfo: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val lineNames = station.lines.mapNotNull { lineLookup(it)?.name }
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
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    station.lines.take(4).forEach { lineId ->
                        val line = lineLookup(lineId)
                        if (line != null) {
                            MetroLineBadge(
                                number = line.number,
                                color = Color(line.color),
                                textColor = Color(line.textColor),
                                size = 32.dp,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = station.name,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (station.isInterchange) "Пересадочный узел" else "Станция метро",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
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
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", modifier = Modifier.size(20.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Линии: ${lineNames.joinToString(" · ")}",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            MetroLiveTrainsSection(station = station, stationByApi = stationByApi, enabled = liveTrainsEnabled)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onShowOnMap,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("На карте", style = MaterialTheme.typography.titleSmallEmphasized)
                }
                FilledTonalButton(
                    onClick = onLineInfo,
                    modifier = Modifier.height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("О линии", style = MaterialTheme.typography.titleSmallEmphasized)
                }
            }
        }
    }
}

@Composable
private fun MetroLiveTrainsSection(
    station: MetroStation,
    stationByApi: (Int) -> MetroStation?,
    enabled: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val inspection = LocalInspectionMode.current
    var trains by remember(station.apiId) { mutableStateOf<List<MosMetroTrain>?>(null) }
    var loading by remember(station.apiId) { mutableStateOf(!inspection && enabled) }
    var error by remember(station.apiId) { mutableStateOf<String?>(null) }
    var retryNonce by remember(station.apiId) { mutableIntStateOf(0) }

    LaunchedEffect(station.apiId, retryNonce, enabled) {
        if (inspection || !enabled) return@LaunchedEffect
        while (true) {
            try {
                trains = MosMetroApi.fetchTrains(station.apiId)
                error = null
            } catch (e: Exception) {
                error = if (trains == null) "Нет связи с онлайн-табло MosMetro" else "Показаны последние полученные данные"
            }
            loading = false
            delay(20_000)
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveDot(label = "Ближайшие поезда")
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (enabled) "MosMetro · онлайн" else "онлайн-табло недоступно",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            val current = trains
            val currentError = error
            when {
                !enabled -> Text(
                    "Онлайн-табло ближайших поездов пока подключено только для схемы MosMetro.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                inspection -> Text(
                    "Онлайн-табло MosMetro загружается на устройстве (prodapp.mosmetro.ru).",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                loading && current == null -> Text(
                    "Запрашиваем поезда у MosMetro…",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                currentError != null && current == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        currentError,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { retryNonce++ }) {
                        Text("Повторить", style = MaterialTheme.typography.labelMedium)
                    }
                }
                current.isNullOrEmpty() -> Text(
                    "Сейчас в онлайн-прогнозе поездов нет. Данные: prodapp.mosmetro.ru",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                else -> {
                    current.take(3).forEach { train ->
                        val prevName = stationByApi(train.prevStationId)?.name ?: "—"
                        val nextName = stationByApi(train.nextStationId)?.name ?: "—"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                modifier = Modifier.size(32.dp),
                                shape = CircleShape,
                                color = scheme.primaryContainer,
                                contentColor = scheme.onPrimaryContainer,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Subway, contentDescription = null, modifier = Modifier.size(17.dp))
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "В сторону «$nextName»",
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "со стороны «$prevName» · ${train.wagonCount} ${pluralRu(train.wagonCount, "вагон", "вагона", "вагонов")} · ${train.loadLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = MosMetroApi.etaLabel(train.arrivalSeconds),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = scheme.primary,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                            )
                        }
                    }
                    if (currentError != null) {
                        Text(
                            currentError,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.error,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetroLineCard(
    line: MetroLine,
    sourceLabel: String,
    onClose: () -> Unit,
    onOpenScheme: () -> Unit,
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
                MetroLineBadge(
                    number = line.number,
                    color = Color(line.color),
                    textColor = Color(line.textColor),
                    size = 46.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("${line.number} · ${line.name}", style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${line.stations.size} ${pluralRu(line.stations.size, "станция", "станции", "станций")} · $sourceLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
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
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", modifier = Modifier.size(20.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = line.description,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfoPill(icon = Icons.Rounded.Schedule, text = sourceLabel)
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onOpenScheme,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    Icon(Icons.Rounded.Subway, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Станции", style = MaterialTheme.typography.titleSmallEmphasized)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MetroStationSearchSheet(
    entries: List<Pair<MetroLine, MetroStation>>,
    onSelect: (MetroLine, MetroStation) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val unique = remember(entries) {
        entries.sortedByDescending { it.second.lines.size }.distinctBy { it.second.name }
    }
    val results = remember(query, unique) {
        if (query.isBlank()) unique
        else {
            val q = query.trim().lowercase().replace('ё', 'е')
            unique.filter {
                it.second.name.lowercase().replace('ё', 'е').contains(q) ||
                    it.second.district.lowercase().replace('ё', 'е').contains(q) ||
                    it.first.name.lowercase().replace('ё', 'е').contains(q)
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(320)
        runCatching { focusRequester.requestFocus() }
    }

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
                .imePadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Станция метро", style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text("Найдите станцию по названию, округу или линии", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Закрыть") }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                placeholder = { Text("Например, Арбатская или Сокольники") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "Очистить") }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = scheme.primary,
                    unfocusedBorderColor = scheme.outlineVariant,
                    focusedContainerColor = scheme.surfaceContainerLowest,
                    unfocusedContainerColor = scheme.surfaceContainerLowest,
                ),
            )
            Spacer(Modifier.height(12.dp))
            if (results.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(modifier = Modifier.size(80.dp), shape = CircleShape, color = scheme.surfaceContainerHigh, contentColor = scheme.onSurfaceVariant) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SearchOff, contentDescription = null, modifier = Modifier.size(36.dp)) }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Станция не найдена", style = MaterialTheme.typography.titleLargeEmphasized)
                    Text("Проверьте название или выберите линию на схеме", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "count") {
                        Text(
                            text = if (query.isBlank()) "Все станции · ${results.size}" else "Найдено: ${results.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                        )
                    }
                    items(results, key = { it.second.name }) { (line, station) ->
                        Surface(
                            onClick = { onSelect(line, station) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = scheme.surfaceContainerLowest,
                            contentColor = scheme.onSurface,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MetroLineBadge(
                                    number = line.number,
                                    color = Color(line.color),
                                    textColor = Color(line.textColor),
                                    size = 40.dp,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(station.name, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = buildString {
                                            append(station.district)
                                            if (station.isInterchange) append(" · пересадка")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (station.lines.size > 1) {
                                    InfoPill(icon = Icons.Rounded.Subway, text = "${station.lines.size}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MetroLineSheet(
    lineId: String,
    lineLookup: (String) -> MetroLine?,
    sourceLabel: String,
    onSelectStation: (MetroLine, MetroStation) -> Unit,
    onDismiss: () -> Unit,
) {
    val line = lineLookup(lineId) ?: return
    val scheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                MetroLineBadge(
                    number = line.number,
                    color = Color(line.color),
                    textColor = Color(line.textColor),
                    size = 56.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(line.name, style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(
                        "Линия ${line.number} · ${line.stations.size} ${pluralRu(line.stations.size, "станция", "станции", "станций")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Закрыть") }
            }
            Spacer(Modifier.height(10.dp))
            Text(line.description, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))
            InfoPill(icon = Icons.Rounded.Subway, text = "Официальная $sourceLabel")
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Ближайшие поезда в реальном времени открываются в карточке станции.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            Text("Станции линии", style = MaterialTheme.typography.titleLargeEmphasized)
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = scheme.surfaceContainerLowest,
                contentColor = scheme.onSurface,
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    line.stations.forEachIndexed { index, station ->
                        Surface(
                            onClick = { onSelectStation(line, station) },
                            modifier = Modifier.fillMaxWidth(),
                            color = Color.Transparent,
                            contentColor = scheme.onSurface,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier.width(28.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Surface(
                                        modifier = Modifier.size(12.dp),
                                        shape = CircleShape,
                                        color = if (station.isInterchange) scheme.surfaceContainerLowest else Color(line.color),
                                        border = BorderStroke(2.5.dp, Color(line.color)),
                                    ) {}
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(station.name, style = MaterialTheme.typography.titleSmallEmphasized)
                                    Text(
                                        text = if (station.isInterchange) "Пересадочный узел" else line.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "%02d".format(index + 1),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}
