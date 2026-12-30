package com.mapsd3.ui.yandex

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mapsd3.AppViewModel
import com.mapsd3.ui.components.BrandMark
import com.mapsd3.ui.components.InfoPill
import com.mapsd3.ui.map.MapStyleMode
import com.mapsd3.ui.screens.MapRoundButton
import com.yandex.mapkit.logo.HorizontalAlignment
import com.yandex.mapkit.logo.VerticalAlignment

/**
 * Real online map powered by Yandex MapKit: all of Russia, Yandex search and organization results.
 */
@Composable
fun OnlineMapScreen(
    vm: AppViewModel,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val controller = rememberYandexMapController()
    val accent = scheme.primary.toArgbLong()
    val density = LocalDensity.current
    val locationAccess = rememberLocationAccess()

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var initialSearchQuery by remember { mutableStateOf("") }
    var selectedPlace by remember { mutableStateOf<YandexPlace?>(null) }
    var selectedCity by remember { mutableStateOf<RussiaCity?>(null) }
    var showTraffic by rememberSaveable { mutableStateOf(vm.trafficOnMap) }
    var pendingLocationFocus by remember { mutableStateOf(false) }

    val night = when (vm.mapStyle) {
        MapStyleMode.CITY -> false
        MapStyleMode.NIGHT -> true
        else -> darkTheme
    }

    LaunchedEffect(controller.isReady) {
        if (controller.isReady) {
            controller.moveTo(moscowCenter, 11.2f, animate = false)
        }
    }

    LaunchedEffect(YandexLocationHolder.lastPoint, pendingLocationFocus, locationAccess.granted) {
        if (pendingLocationFocus && locationAccess.granted) {
            val point = YandexLocationHolder.lastPoint
            if (point != null) {
                pendingLocationFocus = false
                selectedPlace = null
                selectedCity = null
                controller.moveTo(point, 15.5f)
            }
        }
    }

    // Metro screen's "На карте" action sends a station name: in online mode open a Yandex search for it.
    val focusRequest = vm.pendingMapFocus
    LaunchedEffect(focusRequest?.token) {
        if (focusRequest != null) {
            initialSearchQuery = "${focusRequest.title} метро"
            selectedPlace = null
            selectedCity = null
            searchOpen = true
            vm.consumeMapFocus(focusRequest.token)
        }
    }

    val markers = buildList {
        selectedPlace?.let { place ->
            add(
                YandexMapMarker(
                    id = "place:${place.id}",
                    point = place.point,
                    style = YandexMarkerStyle.SELECTED_PLACE,
                    title = place.name,
                    showLabel = true,
                    tint = accent,
                ),
            )
        }
        selectedCity?.let { city ->
            add(
                YandexMapMarker(
                    id = "city:${city.name}",
                    point = city.point,
                    style = YandexMarkerStyle.CITY,
                    title = city.name,
                    showLabel = true,
                    tint = accent,
                ),
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        YandexMap(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
            markers = markers,
            showUserLocation = locationAccess.granted,
            showTraffic = showTraffic,
            nightMode = night,
            accentColor = accent,
            // Keep the built-in Yandex logo/copyright visible between the city chips and the bottom card.
            logoPosition = MapLogoPosition(
                horizontal = HorizontalAlignment.LEFT,
                vertical = VerticalAlignment.TOP,
                horizontalPaddingDp = 16,
                verticalPaddingDp = 210,
            ),
            onMarkerTap = { id ->
                if (id.startsWith("place:")) {
                    // Keep the place card open; tapping the marker again is harmless.
                }
            },
            onMapTap = { },
        )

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
                        text = "Яндекс Карты · Россия онлайн",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                MapRoundButton(
                    icon = Icons.Rounded.Layers,
                    contentDescription = if (showTraffic) "Скрыть пробки" else "Показать пробки",
                    active = showTraffic,
                    onClick = {
                        showTraffic = !showTraffic
                        vm.updateTraffic(showTraffic)
                    },
                )
                Spacer(Modifier.width(8.dp))
                MapRoundButton(
                    icon = Icons.Rounded.Palette,
                    contentDescription = "Оформление и онлайн-карты",
                    onClick = { vm.settingsOpen = true },
                )
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = {
                    initialSearchQuery = ""
                    searchOpen = true
                },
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
                        text = "Город, адрес или место по России",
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                russiaCities.take(8).forEach { city ->
                    val selected = selectedCity?.name == city.name
                    OnlineCityChip(
                        label = city.name,
                        selected = selected,
                        onClick = {
                            selectedPlace = null
                            selectedCity = city
                            controller.moveTo(city.point, city.zoom)
                        },
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
                .padding(top = 40.dp, bottom = if (selectedPlace != null || selectedCity != null) 250.dp else 130.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MapRoundButton(Icons.Rounded.Add, "Приблизить") { controller.zoomBy(1f) }
            MapRoundButton(Icons.Rounded.Remove, "Отдалить") { controller.zoomBy(-1f) }
            MapRoundButton(Icons.Rounded.MyLocation, "Где я") {
                val known = YandexLocationHolder.lastPoint
                if (locationAccess.granted && known != null) {
                    selectedPlace = null
                    selectedCity = null
                    controller.moveTo(known, 15.5f)
                } else {
                    pendingLocationFocus = true
                }
                locationAccess.request()
            }
            MapRoundButton(Icons.Rounded.Public, "Показать Россию") {
                selectedPlace = null
                selectedCity = null
                controller.fitBounds(
                    bounds = GeoBounds(GeoPoint(41.2, 19.0), GeoPoint(81.0, 179.0)),
                    paddingTopPx = with(density) { 200.dp.roundToPx() },
                    paddingBottomPx = with(density) { 150.dp.roundToPx() },
                    paddingSidePx = with(density) { 24.dp.roundToPx() },
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            AnimatedContent(
                targetState = when {
                    selectedPlace != null -> "place:${selectedPlace?.id}"
                    selectedCity != null -> "city:${selectedCity?.name}"
                    else -> "hint"
                },
                transitionSpec = {
                    (slideInVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 3 } + fadeIn()) togetherWith
                        (slideOutVertically(spring(dampingRatio = 0.85f, stiffness = 380f)) { it / 4 } + fadeOut())
                },
                label = "onlineMapBottomCard",
            ) { key ->
                when {
                    key.startsWith("place:") && selectedPlace != null -> OnlinePlaceCard(
                        place = selectedPlace!!,
                        accent = accent,
                        onRoute = {
                            val place = selectedPlace ?: return@OnlinePlaceCard
                            vm.openOnlineRoute(
                                OnlineEndpoint(
                                    id = place.id,
                                    name = place.name,
                                    address = place.address,
                                    point = place.point,
                                ),
                            )
                        },
                        onClose = { selectedPlace = null },
                    )
                    key.startsWith("city:") && selectedCity != null -> OnlineCityCard(
                        city = selectedCity!!,
                        onRoute = {
                            selectedCity?.let { city ->
                                vm.openOnlineRoute(city.toOnlineEndpoint())
                            }
                        },
                        onSearchHere = {
                            initialSearchQuery = "${selectedCity?.name.orEmpty()} достопримечательности".trim()
                            searchOpen = true
                        },
                        onClose = { selectedCity = null },
                    )
                    else -> OnlineHintCard()
                }
            }
        }
    }

    if (searchOpen) {
        OnlineSearchSheet(
            title = "Поиск по России",
            subtitle = "Города, адреса и организации · Яндекс Карты",
            onSelect = { place ->
                selectedPlace = place
                selectedCity = null
                searchOpen = false
                controller.moveTo(place.point, 16f)
            },
            onDismiss = { searchOpen = false },
            onSelectCity = { city ->
                selectedPlace = null
                selectedCity = city
                searchOpen = false
                controller.moveTo(city.point, city.zoom)
            },
            onUseMyLocation = {
                searchOpen = false
                pendingLocationFocus = true
                locationAccess.request()
            },
            myLocationAvailable = locationAccess.granted,
            initialQuery = initialSearchQuery,
        )
    }
}

@Composable
private fun OnlineCityChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = 0.95f),
        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        shadowElevation = 2.dp,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun OnlinePlaceCard(
    place: YandexPlace,
    accent: Long,
    onRoute: () -> Unit,
    onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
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
                        Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(26.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = place.name,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (place.address.isNotBlank()) {
                        Text(
                            text = place.address,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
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
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfoPill(Icons.Rounded.Place, place.category.ifBlank { if (place.isOrganization) "Организация" else "Место на карте" })
                if (place.workingHours.isNotBlank()) InfoPill(Icons.Rounded.Layers, place.workingHours)
                InfoPill(
                    Icons.Rounded.Public,
                    "%.4f, %.4f".format(java.util.Locale.US, place.point.lat, place.point.lon),
                )
            }
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = {
                    val lon = String.format(java.util.Locale.US, "%.6f", place.point.lon)
                    val lat = String.format(java.util.Locale.US, "%.6f", place.point.lat)
                    uriHandler.openUri("https://yandex.ru/maps/?pt=$lon,$lat&z=16&l=map")
                },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Открыть в Яндекс Картах", style = MaterialTheme.typography.labelLargeEmphasized)
            }
            Spacer(Modifier.height(6.dp))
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
private fun OnlineCityCard(
    city: RussiaCity,
    onRoute: () -> Unit,
    onSearchHere: () -> Unit,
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
                    color = scheme.tertiaryContainer,
                    contentColor = scheme.onTertiaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(26.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(city.name, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(city.region, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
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
            Spacer(Modifier.height(12.dp))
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
                ) {
                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Маршрут сюда", style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1)
                }
                Surface(
                    onClick = onSearchHere,
                    shape = RoundedCornerShape(26.dp),
                    color = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                    modifier = Modifier.height(52.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(19.dp))
                        Text("Искать", style = MaterialTheme.typography.titleSmallEmphasized)
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineHintCard() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerLow.copy(alpha = 0.97f),
        contentColor = scheme.onSurface,
        shadowElevation = 8.dp,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(46.dp),
                shape = RoundedCornerShape(16.dp),
                color = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Онлайн-карта России", style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    "Найдите город, адрес или место и постройте маршрут по данным Яндекс Карт",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = scheme.surfaceContainerLowest,
                contentColor = scheme.onSurfaceVariant,
            ) {
                Text(
                    "Яндекс",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
        }
    }
}
