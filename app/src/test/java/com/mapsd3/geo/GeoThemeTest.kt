package com.mapsd3.geo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoThemeTest {

    private val themes = listOf("city", "night", "retro", "neon", "paper", "schema")

    private fun rasterPaint(style: JSONObject): JSONObject? {
        val layers = style.getJSONArray("layers")
        for (i in 0 until layers.length()) {
            val layer = layers.getJSONObject(i)
            if (layer.getString("id") == "osm") {
                return layer.optJSONObject("paint")
            }
        }
        return null
    }

    private fun background(style: JSONObject): String {
        val layers = style.getJSONArray("layers")
        for (i in 0 until layers.length()) {
            val layer = layers.getJSONObject(i)
            if (layer.getString("id") == "background") {
                return layer.getJSONObject("paint").getString("background-color")
            }
        }
        error("background layer missing")
    }

    @Test
    fun themedRasterStyles_areValidJsonWithUniqueBackgroundsAndAttribution() {
        val backgrounds = mutableSetOf<String>()
        for (theme in themes) {
            val style = JSONObject(GeoConfig.osmRasterStyleJsonFor(theme))
            assertEquals("version for $theme", 8, style.getInt("version"))
            assertEquals("layers for $theme", 2, style.getJSONArray("layers").length())
            val source = style.getJSONObject("sources").getJSONObject("osm")
            assertEquals("raster", source.getString("type"))
            assertEquals("https://tile.openstreetmap.org/{z}/{x}/{y}.png", source.getJSONArray("tiles").getString(0))
            assertTrue("attribution for $theme", source.getString("attribution").contains("OpenStreetMap"))
            assertTrue("unique background for $theme", backgrounds.add(background(style)))
        }
        assertEquals(6, backgrounds.size)
        assertEquals(setOf("#E8ECE9", "#0B1220", "#0F2A1A", "#090716", "#F2E8D5", "#F7F7F2"), backgrounds)
    }

    @Test
    fun nonCityThemes_haveValidRasterFiltersAndCityHasNone() {
        for (theme in themes) {
            val style = JSONObject(GeoConfig.osmRasterStyleJsonFor(theme))
            val paint = rasterPaint(style)
            if (theme == "city") {
                assertTrue("city must not have raster paint filters", paint == null || paint.length() == 0)
                continue
            }
            assertNotNull("filters for $theme", paint)
            for (key in listOf(
                "raster-saturation",
                "raster-contrast",
                "raster-hue-rotate",
                "raster-brightness-min",
                "raster-brightness-max",
            )) {
                assertTrue("$theme missing $key", paint!!.has(key))
            }
            val saturation = paint!!.getDouble("raster-saturation")
            val contrast = paint.getDouble("raster-contrast")
            val hue = paint.getDouble("raster-hue-rotate")
            val min = paint.getDouble("raster-brightness-min")
            val max = paint.getDouble("raster-brightness-max")
            assertTrue("$theme saturation range", saturation in -1.0..1.0)
            assertTrue("$theme contrast range", contrast in -1.0..1.0)
            assertTrue("$theme hue range", hue in 0.0..360.0)
            assertTrue("$theme brightness-min range", min in 0.0..1.0)
            assertTrue("$theme brightness-max range", max in 0.0..1.0)
            assertTrue("$theme brightness min<=max", min <= max)
        }
        // Spot-check specified values.
        val night = rasterPaint(JSONObject(GeoConfig.osmRasterStyleJsonFor("night")))!!
        assertEquals(-0.55, night.getDouble("raster-saturation"), 1e-9)
        assertEquals(0.15, night.getDouble("raster-contrast"), 1e-9)
        assertEquals(0.62, night.getDouble("raster-brightness-max"), 1e-9)
        val retro = rasterPaint(JSONObject(GeoConfig.osmRasterStyleJsonFor("retro")))!!
        assertEquals(-0.75, retro.getDouble("raster-saturation"), 1e-9)
        assertEquals(75.0, retro.getDouble("raster-hue-rotate"), 1e-9)
        val neon = rasterPaint(JSONObject(GeoConfig.osmRasterStyleJsonFor("neon")))!!
        assertEquals(0.9, neon.getDouble("raster-saturation"), 1e-9)
        assertEquals(205.0, neon.getDouble("raster-hue-rotate"), 1e-9)
        val paper = rasterPaint(JSONObject(GeoConfig.osmRasterStyleJsonFor("paper")))!!
        assertEquals(-0.65, paper.getDouble("raster-saturation"), 1e-9)
        assertEquals(15.0, paper.getDouble("raster-hue-rotate"), 1e-9)
        val schema = rasterPaint(JSONObject(GeoConfig.osmRasterStyleJsonFor("schema")))!!
        assertEquals(-0.85, schema.getDouble("raster-saturation"), 1e-9)
        assertEquals(-0.08, schema.getDouble("raster-contrast"), 1e-9)
    }

    @Test
    fun unknownTheme_fallsBackToCity() {
        val city = JSONObject(GeoConfig.osmRasterStyleJsonFor("city"))
        for (unknown in listOf("unknown", "", "  ", "NIGHT?")) {
            val other = JSONObject(GeoConfig.osmRasterStyleJsonFor(unknown))
            assertEquals(background(city), background(other))
            assertTrue(rasterPaint(other) == null || rasterPaint(other)!!.length() == 0)
        }
        // Case-insensitive canonical ids.
        assertEquals(background(JSONObject(GeoConfig.osmRasterStyleJsonFor("NIGHT"))), "#0B1220")
        assertEquals(GeoConfig.osmRasterStyleJsonFor("city"), GeoConfig.osmRasterStyleJsonFor("unknown"))
    }

    @Test
    fun styleUrlFor_usesOverrideOpenFreeMapAndMapTilerRules() {
        val override = GeoConfig.styleUrlOverride
        if (override.isBlank()) {
            assertEquals(GeoConfig.OPENFREEMAP_DARK_STYLE_URL, GeoConfig.styleUrlFor("night"))
            assertEquals("https://tiles.openfreemap.org/styles/dark", GeoConfig.styleUrlFor("night"))
            for (theme in listOf("retro", "neon", "paper", "schema")) {
                assertNull("raster theme $theme has no URL style", GeoConfig.styleUrlFor(theme))
            }
            if (GeoConfig.hasMaptiler) {
                val city = GeoConfig.styleUrlFor("city")
                assertNotNull(city)
                assertTrue(city!!.startsWith("https://api.maptiler.com/maps/streets-v2/style.json?key="))
                assertEquals(GeoConfig.effectiveStyleUrl(), city)
            } else {
                assertNull(GeoConfig.styleUrlFor("city"))
            }
        } else {
            // Environment override wins for every theme.
            for (theme in themes) {
                assertEquals(override, GeoConfig.styleUrlFor(theme))
            }
        }
    }

    @Test
    fun attributionFor_addsOpenFreeMapOnlyForNightWithoutOverride() {
        if (GeoConfig.styleUrlOverride.isBlank()) {
            val night = GeoConfig.attributionFor("night")
            assertTrue(night.contains("OpenStreetMap"))
            assertTrue(night.contains("OpenFreeMap"))
            assertEquals("© OpenStreetMap contributors · OpenFreeMap", night)
            for (theme in listOf("city", "retro", "neon", "paper", "schema", "unknown")) {
                assertEquals("© OpenStreetMap contributors", GeoConfig.attributionFor(theme))
            }
        } else {
            for (theme in themes) {
                assertEquals("© OpenStreetMap contributors", GeoConfig.attributionFor(theme))
            }
        }
        assertEquals("© OpenStreetMap contributors", GeoConfig.OSM_ATTRIBUTION)
    }

    @Test
    fun legacyRasterStyle_nightHasDarkBackgroundAndNoFilters() {
        val day = JSONObject(GeoConfig.osmRasterStyleJson(false))
        val night = JSONObject(GeoConfig.osmRasterStyleJson(true))
        assertEquals("#E8ECE9", background(day))
        assertEquals("#101820", background(night))
        assertTrue(rasterPaint(day) == null)
        assertTrue(rasterPaint(night) == null)
        assertFalse(background(night).equals(background(day), ignoreCase = true))
        assertEquals(8, night.getInt("version"))
        assertTrue(night.getJSONObject("sources").getJSONObject("osm").getString("attribution").contains("OpenStreetMap"))
    }
}
