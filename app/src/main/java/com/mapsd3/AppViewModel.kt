package com.mapsd3

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsTransit
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Subway
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Subway
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import com.mapsd3.ui.map.MapStyleMode
import com.mapsd3.ui.theme.ContrastLevel
import com.mapsd3.ui.theme.ThemeMode
import com.mapsd3.ui.yandex.OnlineEndpoint

enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    MAP("Карта", Icons.Rounded.Map, Icons.Outlined.Map),
    ROUTE("Маршрут", Icons.Rounded.Route, Icons.Outlined.Route),
    TRANSIT("Транспорт", Icons.Rounded.DirectionsTransit, Icons.Outlined.DirectionsTransit),
    METRO("Метро", Icons.Rounded.Subway, Icons.Outlined.Subway),
}

data class MapFocusRequest(
    val x: Float,
    val y: Float,
    val title: String,
    val subtitle: String,
    val token: Long,
)

/**
 * Single source of truth for user preferences and cross-screen navigation.
 * Persistence goes through [PreferencesStore], so the same logic is trivially previewable,
 * unit-testable and portable to iOS (UserDefaults / a shared KMP module).
 */
class AppViewModel(private val store: PreferencesStore) : ViewModel() {

    var selectedTab by mutableStateOf(AppTab.MAP)
    /** In-app back stack for bottom tabs: system back returns to the previous tab instead of leaving the app. */
    var tabBackStack by mutableStateOf<List<AppTab>>(emptyList())
        private set
    val canGoBack: Boolean get() = tabBackStack.isNotEmpty()
    var settingsOpen by mutableStateOf(false)
    var navigationActive by mutableStateOf(false)

    var themeId by mutableStateOf(store.getString(KEY_THEME_ID, "emerald"))
        private set
    var themeMode by mutableStateOf(
        runCatching { ThemeMode.valueOf(store.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)) }
            .getOrDefault(ThemeMode.SYSTEM),
    )
        private set
    var contrast by mutableStateOf(
        ContrastLevel.entries.getOrElse(store.getInt(KEY_CONTRAST, 0)) { ContrastLevel.STANDARD },
    )
        private set
    var dynamicColor by mutableStateOf(store.getBoolean(KEY_DYNAMIC_COLOR, false))
        private set
    var mapStyle by mutableStateOf(
        MapStyleMode.entries.getOrElse(store.getInt(KEY_MAP_STYLE, 0)) { MapStyleMode.AUTO },
    )
        private set
    var trafficOnMap by mutableStateOf(store.getBoolean(KEY_TRAFFIC, true))
        private set
    var stopsOnMap by mutableStateOf(store.getBoolean(KEY_STOPS, true))
        private set
    /** Online Yandex maps are used when an API key is configured and this switch is on. */
    var onlineMapsEnabled by mutableStateOf(store.getBoolean(KEY_ONLINE_MAPS, true))
        private set

    var favoritePlaces by mutableStateOf(store.getStringSet(KEY_FAV_PLACES, emptySet()))
        private set
    var favoriteStops by mutableStateOf(store.getStringSet(KEY_FAV_STOPS, emptySet()))
        private set
    var favoriteRoutes by mutableStateOf(store.getStringSet(KEY_FAV_ROUTES, emptySet()))
        private set

    /** Set by the map when the user asks to build a route; consumed by the navigator. */
    var pendingDestinationId by mutableStateOf<String?>(null)
    /** Destination picked on the online Yandex map; consumed by the online navigator. */
    var pendingOnlineDestination by mutableStateOf<OnlineEndpoint?>(null)
    /** Set by the metro screen to jump to a station on the main city map. */
    var pendingMapFocus by mutableStateOf<MapFocusRequest?>(null)
    /** Set by the map or metro screen to open a transit stop's live board. */
    var pendingStopId by mutableStateOf<String?>(null)
    /** Set by the city map to open the live transit view on a specific vehicle. */
    var pendingLiveVehicleId by mutableStateOf<String?>(null)
    /** Set by the transit screen to open the live view following a whole route. */
    var pendingLiveRouteId by mutableStateOf<String?>(null)

    fun selectTab(tab: AppTab) {
        if (tab == selectedTab) return
        tabBackStack = (tabBackStack + selectedTab).takeLast(24)
        selectedTab = tab
    }

    /** Handles system back inside the app. Returns false on the root tab so the system can exit. */
    fun goBack(): Boolean {
        val previous = tabBackStack.lastOrNull() ?: return false
        tabBackStack = tabBackStack.dropLast(1)
        selectedTab = previous
        return true
    }

    private fun navigateToTab(tab: AppTab) {
        selectTab(tab)
    }

    fun updateTheme(id: String) {
        themeId = id
        store.putString(KEY_THEME_ID, id)
    }

    /** Switches to the palette derived from the Android system accent / wallpaper colours. */
    fun selectSystemTheme() {
        themeId = "system"
        dynamicColor = true
        store.putString(KEY_THEME_ID, themeId)
        store.putBoolean(KEY_DYNAMIC_COLOR, true)
    }

    fun updateThemeMode(mode: ThemeMode) {
        themeMode = mode
        store.putString(KEY_THEME_MODE, mode.name)
    }

    fun updateContrast(level: ContrastLevel) {
        contrast = level
        store.putInt(KEY_CONTRAST, level.value)
    }

    fun updateDynamicColor(enabled: Boolean) {
        dynamicColor = enabled
        // "System" is a first-class theme option: turning wallpaper colours on/off
        // switches the selected swatch between the system palette and Изумруд.
        if (enabled) {
            themeId = "system"
            store.putString(KEY_THEME_ID, themeId)
        } else if (themeId == "system") {
            themeId = "emerald"
            store.putString(KEY_THEME_ID, themeId)
        }
        store.putBoolean(KEY_DYNAMIC_COLOR, enabled)
    }

    fun updateMapStyle(mode: MapStyleMode) {
        mapStyle = mode
        store.putInt(KEY_MAP_STYLE, mode.ordinal)
    }

    fun updateTraffic(enabled: Boolean) {
        trafficOnMap = enabled
        store.putBoolean(KEY_TRAFFIC, enabled)
    }

    fun updateStops(enabled: Boolean) {
        stopsOnMap = enabled
        store.putBoolean(KEY_STOPS, enabled)
    }

    fun updateOnlineMaps(enabled: Boolean) {
        onlineMapsEnabled = enabled
        store.putBoolean(KEY_ONLINE_MAPS, enabled)
    }

    fun resetAppearance() {
        themeId = "emerald"
        themeMode = ThemeMode.SYSTEM
        contrast = ContrastLevel.STANDARD
        dynamicColor = false
        mapStyle = MapStyleMode.AUTO
        store.putString(KEY_THEME_ID, themeId)
        store.putString(KEY_THEME_MODE, themeMode.name)
        store.putInt(KEY_CONTRAST, contrast.value)
        store.putBoolean(KEY_DYNAMIC_COLOR, false)
        store.putInt(KEY_MAP_STYLE, mapStyle.ordinal)
    }

    fun toggleFavoritePlace(id: String) {
        val next = favoritePlaces.toggle(id)
        favoritePlaces = next
        store.putStringSet(KEY_FAV_PLACES, next)
    }

    fun toggleFavoriteStop(id: String) {
        val next = favoriteStops.toggle(id)
        favoriteStops = next
        store.putStringSet(KEY_FAV_STOPS, next)
    }

    fun toggleFavoriteRoute(id: String) {
        val next = favoriteRoutes.toggle(id)
        favoriteRoutes = next
        store.putStringSet(KEY_FAV_ROUTES, next)
    }

    fun openRouteTo(placeId: String) {
        pendingDestinationId = placeId
        navigateToTab(AppTab.ROUTE)
    }

    fun openOnlineRoute(destination: OnlineEndpoint) {
        pendingOnlineDestination = destination
        navigateToTab(AppTab.ROUTE)
    }

    fun consumeOnlineDestination() {
        pendingOnlineDestination = null
    }

    fun requestMapFocus(x: Float, y: Float, title: String, subtitle: String) {
        pendingMapFocus = MapFocusRequest(x, y, title, subtitle, System.currentTimeMillis())
        navigateToTab(AppTab.MAP)
    }

    fun consumeMapFocus(token: Long) {
        if (pendingMapFocus?.token == token) pendingMapFocus = null
    }

    fun consumeDestination() {
        pendingDestinationId = null
    }

    fun openTransitStop(stopId: String) {
        pendingStopId = stopId
        navigateToTab(AppTab.TRANSIT)
    }

    fun consumeStop() {
        pendingStopId = null
    }

    fun openLiveVehicle(vehicleId: String) {
        pendingLiveVehicleId = vehicleId
        navigateToTab(AppTab.TRANSIT)
    }

    fun openLiveRoute(routeId: String) {
        pendingLiveRouteId = routeId
        navigateToTab(AppTab.TRANSIT)
    }

    fun consumeLiveVehicle() {
        pendingLiveVehicleId = null
    }

    fun consumeLiveRoute() {
        pendingLiveRouteId = null
    }

    private fun Set<String>.toggle(id: String): Set<String> = if (contains(id)) this - id else this + id

    companion object {
        private const val KEY_THEME_ID = "theme_id"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_CONTRAST = "contrast"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_MAP_STYLE = "map_style"
        private const val KEY_TRAFFIC = "traffic_on_map"
        private const val KEY_STOPS = "stops_on_map"
        private const val KEY_ONLINE_MAPS = "online_maps_enabled"
        private const val KEY_FAV_PLACES = "favorite_places"
        private const val KEY_FAV_STOPS = "favorite_stops"
        private const val KEY_FAV_ROUTES = "favorite_routes"
    }
}
