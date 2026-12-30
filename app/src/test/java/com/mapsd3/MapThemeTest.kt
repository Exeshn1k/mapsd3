package com.mapsd3

import com.mapsd3.ui.map.MapStyleMode
import com.mapsd3.ui.map.MapThemes
import com.mapsd3.ui.map.resolveMapStyleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapThemeTest {

    @Test
    fun hasSevenMapThemesIncludingDarkAndGameSkins() {
        assertEquals(7, MapStyleMode.entries.size)
        assertEquals(
            listOf("AUTO", "CITY", "NIGHT", "SCHEMA", "RETRO", "NEON", "PAPER"),
            MapStyleMode.entries.map { it.name },
        )
        // Existing ordinal order 0..3 is preserved for persisted preferences.
        assertEquals(0, MapStyleMode.AUTO.ordinal)
        assertEquals(1, MapStyleMode.CITY.ordinal)
        assertEquals(2, MapStyleMode.NIGHT.ordinal)
        assertEquals(3, MapStyleMode.SCHEMA.ordinal)
        assertTrue(MapStyleMode.pickerOrder.containsAll(MapStyleMode.entries))
        assertEquals(MapStyleMode.entries.size, MapStyleMode.pickerOrder.size)
    }

    @Test
    fun autoResolvesToCityOrNightAndOtherModesAreStable() {
        assertEquals(MapStyleMode.CITY, resolveMapStyleMode(MapStyleMode.AUTO, darkTheme = false))
        assertEquals(MapStyleMode.NIGHT, resolveMapStyleMode(MapStyleMode.AUTO, darkTheme = true))
        MapStyleMode.entries.filter { it != MapStyleMode.AUTO }.forEach { mode ->
            assertEquals(mode, resolveMapStyleMode(mode, darkTheme = false))
            assertEquals(mode, resolveMapStyleMode(mode, darkTheme = true))
        }
        assertEquals("night", MapStyleMode.NIGHT.osmThemeId)
        assertEquals("retro", MapStyleMode.RETRO.osmThemeId)
        assertEquals("neon", MapStyleMode.NEON.osmThemeId)
        assertEquals("paper", MapStyleMode.PAPER.osmThemeId)
        assertTrue(MapStyleMode.NIGHT.isDark)
        assertTrue(MapStyleMode.RETRO.isDark)
        assertTrue(MapStyleMode.NEON.isDark)
        assertFalse(MapStyleMode.PAPER.isDark)
        assertFalse(MapStyleMode.CITY.isDark)
    }

    @Test
    fun everyThemeHasDistinctSwatch() {
        val swatches = MapStyleMode.entries
            .filter { it != MapStyleMode.AUTO }
            .map { MapThemes.swatch(it, darkTheme = false) }
        assertEquals(6, swatches.size)
        assertEquals("Every map skin needs a distinct background", 6, swatches.map { it.background }.distinct().size)
        assertEquals("Every map skin needs a distinct accent", 6, swatches.map { it.accent }.distinct().size)
        // AUTO follows the app theme: light -> CITY, dark -> NIGHT.
        assertEquals(
            MapThemes.swatch(MapStyleMode.CITY, darkTheme = true),
            MapThemes.swatch(MapStyleMode.AUTO, darkTheme = false),
        )
        assertEquals(
            MapThemes.swatch(MapStyleMode.NIGHT, darkTheme = false),
            MapThemes.swatch(MapStyleMode.AUTO, darkTheme = true),
        )
        assertNotEquals(
            MapThemes.swatch(MapStyleMode.NIGHT, darkTheme = false).background,
            MapThemes.swatch(MapStyleMode.CITY, darkTheme = false).background,
        )
    }
}
