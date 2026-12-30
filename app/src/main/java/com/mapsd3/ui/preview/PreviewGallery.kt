package com.mapsd3.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mapsd3.AppTab
import com.mapsd3.AppViewModel
import com.mapsd3.InMemoryPreferencesStore
import com.mapsd3.data.MapData
import com.mapsd3.geo.GeoPlace
import com.mapsd3.geo.GeoResult
import com.mapsd3.ui.MapsD3App
import com.mapsd3.ui.map.MapStyleMode
import com.mapsd3.ui.map.rememberMapRenderStyle
import com.mapsd3.ui.screens.MapThemePicker
import com.mapsd3.ui.screens.NavigationActiveView
import com.mapsd3.ui.screens.OssMapScreen
import com.mapsd3.ui.screens.OssNavigatorScreen
import com.mapsd3.ui.screens.OssPlaceSearchSheet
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

@Preview(name = "mapsd3 · Карта · Ретро-игра", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMapRetro() {
    MapsD3App(
        vm = previewViewModel(
            themeId = "mint",
            mode = ThemeMode.DARK,
            mapStyle = MapStyleMode.RETRO,
        ),
    )
}

@Preview(name = "mapsd3 · Карта · Неон", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMapNeon() {
    MapsD3App(
        vm = previewViewModel(
            themeId = "berry",
            mode = ThemeMode.DARK,
            mapStyle = MapStyleMode.NEON,
        ),
    )
}

@Preview(name = "mapsd3 · Темы карт", widthDp = 412, heightDp = 250, showBackground = true)
@Composable
fun PreviewMapThemes() {
    MapsD3Theme(themeId = "lavender", darkTheme = false, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                MapThemePicker(
                    selected = MapStyleMode.AUTO,
                    darkTheme = false,
                    onSelect = {},
                )
            }
        }
    }
}

@Preview(name = "mapsd3 · Маршрут · Закат", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewNavigator() {
    MapsD3App(vm = previewViewModel("sunset", tab = AppTab.ROUTE))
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
// OSS stack (MapLibre + OSM + Photon/Nominatim + Valhalla/OSRM) previews.
// The native MapLibre renderer is replaced by a placeholder inside layoutlib.
// ---------------------------------------------------------------------------

@Preview(name = "mapsd3 · OSS-карта · MapLibre", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewOssMap() {
    val vm = previewViewModel("emerald")
    MapsD3Theme(themeId = "emerald", darkTheme = false, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
        OssMapScreen(vm = vm, darkTheme = false, modifier = Modifier.fillMaxSize())
    }
}

@Preview(name = "mapsd3 · OSS-маршрут · MapLibre", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewOssNavigator() {
    val vm = previewViewModel(
        themeId = "ocean",
        configure = {
            it.pendingOnlineDestination = com.mapsd3.ui.yandex.OnlineEndpoint(
                id = "spb-palace",
                name = "Санкт-Петербург, Дворцовая площадь",
                address = "Дворцовая пл., Санкт-Петербург",
                point = com.mapsd3.ui.yandex.GeoPoint(59.9390, 30.3158),
            )
        },
    )
    MapsD3Theme(themeId = "ocean", darkTheme = false, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
        OssNavigatorScreen(vm = vm, darkTheme = false, modifier = Modifier.fillMaxSize())
    }
}

@Preview(name = "mapsd3 · OSS-поиск · OpenStreetMap", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewOssSearch() {
    MapsD3Theme(themeId = "lavender", darkTheme = false, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            OssPlaceSearchSheet(
                title = "Поиск по OpenStreetMap",
                subtitle = "Photon / Nominatim · Open data",
                initialQuery = "Казань",
                search = { GeoResult.Success(emptyList()) },
                onSelect = {},
                onDismiss = {},
                previewPlaces = listOf(
                    GeoPlace("nominatim:1", "Казань", "Республика Татарстан, Россия", 55.7963, 49.1088, "city", "nominatim"),
                    GeoPlace("photon:2", "Казанский кремль", "Кремлёвская ул., 2, Казань", 55.7986, 49.1056, "tourism:attraction", "photon"),
                    GeoPlace("photon:3", "Улица Баумана", "Казань, Республика Татарстан", 55.7900, 49.1200, "highway:pedestrian", "photon"),
                ),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Online Yandex screens (legacy fallback, GEO_PROVIDER=yandex). MapKit's native renderer
// is replaced by a placeholder inside layoutlib previews, while overlays remain real.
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
