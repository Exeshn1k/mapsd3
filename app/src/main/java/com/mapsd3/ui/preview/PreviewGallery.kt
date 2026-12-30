package com.mapsd3.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.mapsd3.AppTab
import com.mapsd3.AppViewModel
import com.mapsd3.InMemoryPreferencesStore
import com.mapsd3.data.MapData
import com.mapsd3.ui.MapsD3App
import com.mapsd3.ui.map.MapStyleMode
import com.mapsd3.ui.map.rememberMapRenderStyle
import com.mapsd3.ui.screens.NavigationActiveView
import com.mapsd3.ui.screens.RouteDetailSheet
import com.mapsd3.ui.screens.StopBoardSheet
import com.mapsd3.ui.theme.ContrastLevel
import com.mapsd3.ui.theme.MapsD3Theme
import com.mapsd3.ui.theme.ThemeMode
import com.mapsd3.ui.yandex.OnlineMapScreen
import com.mapsd3.ui.yandex.OnlineNavigatorScreen
import com.mapsd3.ui.yandex.OnlineSearchSheet

@Composable
private fun previewViewModel(
    themeId: String,
    tab: AppTab = AppTab.MAP,
    mode: ThemeMode = ThemeMode.LIGHT,
    mapStyle: MapStyleMode = MapStyleMode.AUTO,
    configure: (AppViewModel) -> Unit = {},
): AppViewModel = remember(themeId, tab, mode, mapStyle) {
    AppViewModel(InMemoryPreferencesStore()).also { vm ->
        vm.updateTheme(themeId)
        vm.updateThemeMode(mode)
        vm.updateMapStyle(mapStyle)
        vm.selectedTab = tab
        configure(vm)
    }
}

@Preview(name = "mapsd3 · Карта · Изумруд", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMapEmerald() {
    MapsD3App(vm = previewViewModel("emerald"))
}

@Preview(name = "mapsd3 · Карта · Ночь · Ягода", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMapNightBerry() {
    MapsD3App(
        vm = previewViewModel(
            themeId = "berry",
            mode = ThemeMode.DARK,
            mapStyle = MapStyleMode.NIGHT,
        ),
    )
}

@Preview(name = "mapsd3 · Маршрут · Закат", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewNavigator() {
    MapsD3App(vm = previewViewModel("sunset", tab = AppTab.ROUTE))
}

@Preview(name = "mapsd3 · Транспорт · Лаванда", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewTransport() {
    MapsD3App(vm = previewViewModel("lavender", tab = AppTab.TRANSIT))
}

@Preview(name = "mapsd3 · Онлайн-карта · Океан", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewLiveTransit() {
    MapsD3App(
        vm = previewViewModel(
            themeId = "ocean",
            tab = AppTab.TRANSIT,
            configure = { it.pendingLiveVehicleId = "bus_144#0" },
        ),
    )
}

@Preview(name = "mapsd3 · Онлайн-карта · Ночь", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewLiveTransitDark() {
    MapsD3App(
        vm = previewViewModel(
            themeId = "mint",
            tab = AppTab.TRANSIT,
            mode = ThemeMode.DARK,
            mapStyle = MapStyleMode.NIGHT,
            configure = { it.pendingLiveRouteId = "tram_3" },
        ),
    )
}

@Preview(name = "mapsd3 · Метро · Океан", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMetro() {
    MapsD3App(vm = previewViewModel("ocean", tab = AppTab.METRO))
}

@Preview(name = "mapsd3 · Метро · Кольцевая · Ягода", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMetroLine() {
    MapsD3App(
        vm = previewViewModel("berry", tab = AppTab.METRO, mode = ThemeMode.DARK),
        previewMetroLineId = "5",
    )
}

@Preview(name = "mapsd3 · Оформление", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewSettings() {
    MapsD3App(
        vm = previewViewModel("lavender", configure = { it.settingsOpen = true }),
    )
}

@Preview(name = "mapsd3 · Табло остановки", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewStopBoard() {
    MapsD3Theme(themeId = "emerald", darkTheme = false, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            StopBoardSheet(
                stopId = "okhotny_ryad",
                isFavorite = false,
                onToggleFavorite = {},
                onRouteClick = {},
                onOpenLiveMap = {},
                onDismiss = {},
            )
        }
    }
}

@Preview(name = "mapsd3 · Карточка маршрута", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewRouteSheet() {
    MapsD3Theme(themeId = "ocean", darkTheme = true, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            RouteDetailSheet(
                routeId = "bus_144",
                isFavorite = true,
                onToggleFavorite = {},
                onTrackVehicle = {},
                onTrackRoute = {},
                onDismiss = {},
            )
        }
    }
}

@Preview(name = "mapsd3 · Навигация · Океан", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewNavigationActive() {
    MapsD3Theme(themeId = "ocean", darkTheme = false, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
        val scheme = MaterialTheme.colorScheme
        val style = rememberMapRenderStyle(scheme, false, MapStyleMode.AUTO)
        val route = remember {
            MapData.routes("red-square", "zaryadye-park").firstOrNull { it.transport == MapData.NavTransport.CAR }
                ?: MapData.routes("red-square", "zaryadye-park").first()
        }
        NavigationActiveView(
            route = route,
            style = style,
            darkTheme = false,
            modifier = Modifier.fillMaxSize(),
            onFinish = {},
        )
    }
}

// ---------------------------------------------------------------------------
// Online Yandex screens. MapKit's native renderer is replaced by a placeholder
// inside layoutlib previews, while all Compose overlays remain real.
// ---------------------------------------------------------------------------

@Preview(name = "mapsd3 · Онлайн-карта · Яндекс", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewOnlineMap() {
    val vm = previewViewModel("emerald")
    MapsD3Theme(themeId = "emerald", darkTheme = false, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
        OnlineMapScreen(vm = vm, darkTheme = false, modifier = Modifier.fillMaxSize())
    }
}

@Preview(name = "mapsd3 · Онлайн-маршрут · Яндекс", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewOnlineNavigator() {
    val vm = previewViewModel("ocean")
    MapsD3Theme(themeId = "ocean", darkTheme = false, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
        OnlineNavigatorScreen(vm = vm, darkTheme = false, modifier = Modifier.fillMaxSize())
    }
}

@Preview(name = "mapsd3 · Поиск по России · Яндекс", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewOnlineSearch() {
    MapsD3Theme(themeId = "lavender", darkTheme = false, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            OnlineSearchSheet(
                title = "Поиск по России",
                subtitle = "Города, адреса и организации · Яндекс Карты",
                onSelect = {},
                onDismiss = {},
                onSelectCity = {},
                onUseMyLocation = {},
                myLocationAvailable = false,
            )
        }
    }
}
