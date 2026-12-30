package com.sputnik.maps.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.sputnik.maps.AppTab
import com.sputnik.maps.AppViewModel
import com.sputnik.maps.InMemoryPreferencesStore
import com.sputnik.maps.data.MapData
import com.sputnik.maps.ui.SputnikApp
import com.sputnik.maps.ui.map.MapStyleMode
import com.sputnik.maps.ui.map.rememberMapRenderStyle
import com.sputnik.maps.ui.screens.NavigationActiveView
import com.sputnik.maps.ui.screens.RouteDetailSheet
import com.sputnik.maps.ui.screens.StopBoardSheet
import com.sputnik.maps.ui.theme.ContrastLevel
import com.sputnik.maps.ui.theme.SputnikTheme
import com.sputnik.maps.ui.theme.ThemeMode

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

@Preview(name = "Sputnik · Карта · Изумруд", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMapEmerald() {
    SputnikApp(vm = previewViewModel("emerald"))
}

@Preview(name = "Sputnik · Карта · Ночь · Ягода", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMapNightBerry() {
    SputnikApp(
        vm = previewViewModel(
            themeId = "berry",
            mode = ThemeMode.DARK,
            mapStyle = MapStyleMode.NIGHT,
        ),
    )
}

@Preview(name = "Sputnik · Маршрут · Закат", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewNavigator() {
    SputnikApp(vm = previewViewModel("sunset", tab = AppTab.ROUTE))
}

@Preview(name = "Sputnik · Транспорт · Лаванда", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewTransport() {
    SputnikApp(vm = previewViewModel("lavender", tab = AppTab.TRANSIT))
}

@Preview(name = "Sputnik · Онлайн-карта · Океан", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewLiveTransit() {
    SputnikApp(
        vm = previewViewModel(
            themeId = "ocean",
            tab = AppTab.TRANSIT,
            configure = { it.pendingLiveVehicleId = "bus_144#0" },
        ),
    )
}

@Preview(name = "Sputnik · Онлайн-карта · Ночь", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewLiveTransitDark() {
    SputnikApp(
        vm = previewViewModel(
            themeId = "mint",
            tab = AppTab.TRANSIT,
            mode = ThemeMode.DARK,
            mapStyle = MapStyleMode.NIGHT,
            configure = { it.pendingLiveRouteId = "tram_3" },
        ),
    )
}

@Preview(name = "Sputnik · Метро · Океан", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMetro() {
    SputnikApp(vm = previewViewModel("ocean", tab = AppTab.METRO))
}

@Preview(name = "Sputnik · Метро · Кольцевая · Ягода", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMetroLine() {
    SputnikApp(
        vm = previewViewModel("berry", tab = AppTab.METRO, mode = ThemeMode.DARK),
        previewMetroLineId = "5",
    )
}

@Preview(name = "Sputnik · Оформление", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewSettings() {
    SputnikApp(
        vm = previewViewModel("lavender", configure = { it.settingsOpen = true }),
    )
}

@Preview(name = "Sputnik · Табло остановки", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewStopBoard() {
    SputnikTheme(themeId = "emerald", darkTheme = false, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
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

@Preview(name = "Sputnik · Карточка маршрута", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewRouteSheet() {
    SputnikTheme(themeId = "ocean", darkTheme = true, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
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

@Preview(name = "Sputnik · Навигация · Океан", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewNavigationActive() {
    SputnikTheme(themeId = "ocean", darkTheme = false, contrast = ContrastLevel.STANDARD, dynamicColor = false) {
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
