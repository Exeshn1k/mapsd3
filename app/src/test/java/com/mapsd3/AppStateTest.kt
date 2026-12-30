package com.mapsd3

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.mapsd3.ui.map.MapStyleMode
import com.mapsd3.ui.theme.ContrastLevel
import com.mapsd3.ui.theme.ThemeMode
import com.mapsd3.ui.theme.ThemePalettes
import com.mapsd3.ui.theme.themePresets
import com.mapsd3.ui.yandex.GeoPoint
import com.mapsd3.ui.yandex.OnlineEndpoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class AppStateTest {

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
    }

    @Test
    fun allThemesHaveAccessibleRolePairingsInEveryModeAndContrast() {
        assertEquals(6, themePresets.size)
        val lightPrimaries = mutableSetOf<Color>()
        themePresets.forEach { preset ->
            ContrastLevel.entries.forEach { level ->
                listOf(false, true).forEach { dark ->
                    val s = ThemePalettes.scheme(preset.id, dark, level.value)
                    val context = "${preset.id} dark=$dark contrast=${level.name}"
                    assertTrue("$context: body text contrast", contrast(s.onSurface, s.surface) >= 4.5f)
                    assertTrue("$context: surface variant text", contrast(s.onSurfaceVariant, s.surfaceContainerLow) >= 4.5f)
                    assertTrue("$context: primary button", contrast(s.onPrimary, s.primary) >= 3f)
                    assertTrue("$context: primary container", contrast(s.onPrimaryContainer, s.primaryContainer) >= 3f)
                    assertTrue("$context: secondary container", contrast(s.onSecondaryContainer, s.secondaryContainer) >= 3f)
                    assertTrue("$context: tertiary container", contrast(s.onTertiaryContainer, s.tertiaryContainer) >= 3f)
                    assertTrue("$context: error", contrast(s.onError, s.error) >= 3f)
                    if (level == ContrastLevel.HIGH) {
                        assertTrue("$context: high contrast body >= 7:1", contrast(s.onSurface, s.surface) >= 7f)
                    }
                }
            }
            lightPrimaries.add(ThemePalettes.scheme(preset.id, false, 0).primary)
        }
        assertEquals("Every preset needs its own primary color", 6, lightPrimaries.size)
    }

    @Test
    fun preferencesPersistAcrossViewModelRecreation() {
        val store = InMemoryPreferencesStore()
        val vm = AppViewModel(store)
        assertEquals("emerald", vm.themeId)
        assertEquals(ThemeMode.SYSTEM, vm.themeMode)

        vm.updateTheme("ocean")
        vm.updateThemeMode(ThemeMode.DARK)
        vm.updateContrast(ContrastLevel.HIGH)
        vm.updateDynamicColor(true)
        vm.updateMapStyle(MapStyleMode.NIGHT)
        vm.updateTraffic(false)
        vm.updateStops(false)

        val restored = AppViewModel(store)
        // Selecting the system palette is persisted as the "system" theme with dynamicColor = true.
        assertEquals("system", restored.themeId)
        assertEquals(ThemeMode.DARK, restored.themeMode)
        assertEquals(ContrastLevel.HIGH, restored.contrast)
        assertTrue(restored.dynamicColor)
        assertEquals(MapStyleMode.NIGHT, restored.mapStyle)
        assertFalse(restored.trafficOnMap)
        assertFalse(restored.stopsOnMap)

        restored.resetAppearance()
        assertEquals("emerald", restored.themeId)
        assertEquals(ThemeMode.SYSTEM, restored.themeMode)
        assertEquals(ContrastLevel.STANDARD, restored.contrast)
        assertFalse(restored.dynamicColor)
        assertEquals(MapStyleMode.AUTO, restored.mapStyle)
    }

    @Test
    fun systemThemeSwitchesBetweenDynamicAndBrandPalette() {
        val store = InMemoryPreferencesStore()
        val vm = AppViewModel(store)
        vm.updateTheme("ocean")
        vm.selectSystemTheme()
        assertEquals("system", vm.themeId)
        assertTrue(vm.dynamicColor)
        vm.updateDynamicColor(false)
        assertEquals("emerald", vm.themeId)
        assertFalse(vm.dynamicColor)
        vm.updateTheme("berry")
        vm.updateDynamicColor(true)
        assertEquals("system", vm.themeId)
        assertTrue(vm.dynamicColor)
        assertEquals("system", AppViewModel(store).themeId)
    }

    @Test
    fun backStackReturnsToPreviousTabInsteadOfExiting() {
        val vm = AppViewModel(InMemoryPreferencesStore())
        assertFalse(vm.canGoBack)
        assertFalse("Root tab should let the system exit", vm.goBack())

        vm.selectTab(AppTab.TRANSIT)
        vm.selectTab(AppTab.METRO)
        assertEquals(AppTab.METRO, vm.selectedTab)
        assertTrue(vm.canGoBack)

        assertTrue(vm.goBack())
        assertEquals(AppTab.TRANSIT, vm.selectedTab)
        assertTrue(vm.goBack())
        assertEquals(AppTab.MAP, vm.selectedTab)
        assertFalse(vm.goBack())
    }

    @Test
    fun favoritesToggleAndPersist() {
        val store = InMemoryPreferencesStore()
        val vm = AppViewModel(store)
        vm.toggleFavoritePlace("red-square")
        vm.toggleFavoriteStop("okhotny_ryad")
        vm.toggleFavoriteRoute("bus_144")
        assertTrue("red-square" in vm.favoritePlaces)
        assertTrue("okhotny_ryad" in vm.favoriteStops)
        assertTrue("bus_144" in vm.favoriteRoutes)

        val restored = AppViewModel(store)
        assertTrue("red-square" in restored.favoritePlaces)
        restored.toggleFavoritePlace("red-square")
        assertFalse("red-square" in restored.favoritePlaces)
        assertFalse("red-square" in AppViewModel(store).favoritePlaces)
    }

    @Test
    fun onlineMapsTogglePersistsAndCanBeDisabled() {
        val store = InMemoryPreferencesStore()
        val vm = AppViewModel(store)
        assertTrue("Online mode should default to enabled when a key exists", vm.onlineMapsEnabled)
        vm.updateOnlineMaps(false)
        assertFalse(vm.onlineMapsEnabled)
        assertFalse(AppViewModel(store).onlineMapsEnabled)
        AppViewModel(store).updateOnlineMaps(true)
        assertTrue(AppViewModel(store).onlineMapsEnabled)
    }

    @Test
    fun onlineDestinationIsQueuedForNavigatorAndConsumed() {
        val vm = AppViewModel(InMemoryPreferencesStore())
        val endpoint = OnlineEndpoint(
            id = "kazan-kremlin",
            name = "Казанский кремль",
            address = "Казань, Кремлёвская ул., 2",
            point = GeoPoint(55.7986, 49.1056),
        )
        vm.openOnlineRoute(endpoint)
        assertEquals(AppTab.ROUTE, vm.selectedTab)
        assertEquals(endpoint, vm.pendingOnlineDestination)
        vm.consumeOnlineDestination()
        assertNull(vm.pendingOnlineDestination)
    }

    @Test
    fun crossScreenRequestsAreConsumedOnceAndSwitchTabs() {
        val vm = AppViewModel(InMemoryPreferencesStore())

        vm.openRouteTo("zaryadye-park")
        assertEquals(AppTab.ROUTE, vm.selectedTab)
        assertEquals("zaryadye-park", vm.pendingDestinationId)
        vm.consumeDestination()
        assertNull(vm.pendingDestinationId)

        vm.requestMapFocus(500f, 380f, "Охотный Ряд", "Станция метро")
        assertEquals(AppTab.MAP, vm.selectedTab)
        assertNotNull(vm.pendingMapFocus)
        val token = vm.pendingMapFocus!!.token
        vm.consumeMapFocus(token)
        assertNull(vm.pendingMapFocus)

        vm.openTransitStop("okhotny_ryad")
        assertEquals(AppTab.TRANSIT, vm.selectedTab)
        assertEquals("okhotny_ryad", vm.pendingStopId)

        vm.selectedTab = AppTab.MAP
        vm.openLiveVehicle("bus_144#0")
        assertEquals(AppTab.TRANSIT, vm.selectedTab)
        assertEquals("bus_144#0", vm.pendingLiveVehicleId)
        vm.consumeLiveVehicle()
        assertNull(vm.pendingLiveVehicleId)

        vm.selectedTab = AppTab.MAP
        vm.openLiveRoute("tram_3")
        assertEquals(AppTab.TRANSIT, vm.selectedTab)
        assertEquals("tram_3", vm.pendingLiveRouteId)
        vm.consumeLiveRoute()
        assertNull(vm.pendingLiveRouteId)
    }
}
