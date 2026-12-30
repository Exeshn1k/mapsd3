package com.mapsd3.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetThemeTest {

    // Typical OSM raster tile colors (Carto): land, road, building, park, water.
    private val osmLand = 0xFFF2EFE9.toInt()
    private val osmRoad = 0xFFFFFFFF.toInt()
    private val osmBuilding = 0xFFD9D0C9.toInt()
    private val osmPark = 0xFFC8E6BE.toInt()
    private val osmWater = 0xFFAAD3DF.toInt()

    private fun alpha(color: Int) = (color ushr 24) and 0xFF
    private fun red(color: Int) = (color ushr 16) and 0xFF
    private fun green(color: Int) = (color ushr 8) and 0xFF
    private fun blue(color: Int) = color and 0xFF

    @Test
    fun mapStylePreferenceOrderMatchesAppAndAutoFollowsSystemNight() {
        // 0 AUTO
        assertEquals(WidgetTheme.LIGHT, WidgetThemes.themeFor(0, systemNight = false))
        assertEquals(WidgetTheme.NIGHT, WidgetThemes.themeFor(0, systemNight = true))
        // 1 CITY stays light even in night mode
        assertEquals(WidgetTheme.LIGHT, WidgetThemes.themeFor(1, systemNight = false))
        assertEquals(WidgetTheme.LIGHT, WidgetThemes.themeFor(1, systemNight = true))
        // 2 NIGHT is dark regardless of the system theme
        assertEquals(WidgetTheme.NIGHT, WidgetThemes.themeFor(2, systemNight = false))
        assertEquals(WidgetTheme.NIGHT, WidgetThemes.themeFor(2, systemNight = true))
        // 3 SCHEMA uses the light map filter
        assertEquals(WidgetTheme.LIGHT, WidgetThemes.themeFor(3, systemNight = false))
        assertEquals(WidgetTheme.LIGHT, WidgetThemes.themeFor(3, systemNight = true))
        // 4 RETRO, 5 NEON, 6 PAPER
        assertEquals(WidgetTheme.RETRO, WidgetThemes.themeFor(4, systemNight = false))
        assertEquals(WidgetTheme.RETRO, WidgetThemes.themeFor(4, systemNight = true))
        assertEquals(WidgetTheme.NEON, WidgetThemes.themeFor(5, systemNight = false))
        assertEquals(WidgetTheme.NEON, WidgetThemes.themeFor(5, systemNight = true))
        assertEquals(WidgetTheme.PAPER, WidgetThemes.themeFor(6, systemNight = false))
        assertEquals(WidgetTheme.PAPER, WidgetThemes.themeFor(6, systemNight = true))
        // Unknown / out-of-range values fall back to AUTO behavior.
        assertEquals(WidgetTheme.LIGHT, WidgetThemes.themeFor(-1, systemNight = false))
        assertEquals(WidgetTheme.NIGHT, WidgetThemes.themeFor(-1, systemNight = true))
        assertEquals(WidgetTheme.LIGHT, WidgetThemes.themeFor(99, systemNight = false))
        assertEquals(WidgetTheme.NIGHT, WidgetThemes.themeFor(99, systemNight = true))
    }

    @Test
    fun paletteForResolvesSameThemeAsThemeFor() {
        for (style in -2..8) {
            for (night in listOf(false, true)) {
                val theme = WidgetThemes.themeFor(style, night)
                assertEquals(theme, WidgetThemes.paletteFor(style, night).theme)
            }
        }
    }

    @Test
    fun autoNightGivesDarkPaletteAndAutoDayGivesLightPalette() {
        assertFalse(WidgetThemes.paletteFor(0, systemNight = false).dark)
        assertTrue(WidgetThemes.paletteFor(0, systemNight = true).dark)
        assertEquals(WidgetPaletteThemeNames.LIGHT, WidgetThemes.paletteFor(0, false).theme)
        assertEquals(WidgetPaletteThemeNames.NIGHT, WidgetThemes.paletteFor(0, true).theme)
    }

    @Test
    fun allPalettesAreDistinctWithValidColorsAndMatrices() {
        val themes = listOf(
            WidgetTheme.LIGHT,
            WidgetTheme.NIGHT,
            WidgetTheme.RETRO,
            WidgetTheme.NEON,
            WidgetTheme.PAPER,
        )
        assertEquals(5, WidgetTheme.entries.size)
        val palettes = themes.map { WidgetThemes.palette(it) }

        // Every theme has its own identity: background, marker color and tile filter are unique.
        assertEquals(5, palettes.map { it.background }.toSet().size)
        assertEquals(5, palettes.map { it.marker }.toSet().size)
        assertEquals(5, palettes.map { it.filterMatrix }.toSet().size)

        assertEquals(listOf(false, true, true, true, false), palettes.map { it.dark })

        for (palette in palettes) {
            val ctx = palette.theme.name
            // Solid colors are fully opaque.
            for ((name, color) in listOf(
                "background" to palette.background,
                "radarAccent" to palette.radarAccent,
                "marker" to palette.marker,
                "markerRing" to palette.markerRing,
            )) {
                assertEquals("$ctx $name must be opaque", 0xFF, alpha(color))
            }
            // Translucent layers must be partially transparent and non-zero.
            assertTrue("$ctx grid alpha", alpha(palette.grid) in 1..254)
            assertTrue("$ctx radarRing alpha", alpha(palette.radarRing) in 1..254)
            assertTrue("$ctx vignette alpha", alpha(palette.vignette) in 1..200)

            // Matrix: 20 finite floats, alpha row is identity.
            assertEquals("$ctx matrix size", 20, palette.filterMatrix.size)
            assertTrue("$ctx matrix finite", palette.filterMatrix.all { it.isFinite() })
            // Coefficients stay small; offsets (every 5th float) are in 0..255 color units.
            assertTrue(
                "$ctx matrix coefficients",
                palette.filterMatrix.withIndex().all { (i, v) -> if (i % 5 == 4) kotlin.math.abs(v) < 400f else kotlin.math.abs(v) < 6f },
            )
            assertEquals(listOf(0f, 0f, 0f, 1f, 0f), palette.filterMatrix.subList(15, 20))

            // Gradient overlay is either disabled (0/0) or both stops have translucent color.
            val hasGradient = palette.gradientTop != 0 || palette.gradientBottom != 0
            if (hasGradient) {
                assertTrue("$ctx gradient top alpha", alpha(palette.gradientTop) in 1..254)
                assertTrue("$ctx gradient bottom alpha", alpha(palette.gradientBottom) in 1..254)
            }

            // Transform is safe for every sample color, alpha is preserved, output stays in gamut.
            for (sample in listOf(osmLand, osmRoad, osmBuilding, osmPark, osmWater)) {
                val out = WidgetThemes.transform(palette, sample)
                assertEquals("$ctx keeps alpha", 255, alpha(out))
                val painted = WidgetThemes.transform(palette, 0x80F2EFE9.toInt())
                assertEquals("$ctx keeps translucent alpha", 0x80, alpha(painted))
            }

            // White ring around a colored marker: ring is bright, dot differs from it.
            assertTrue("$ctx marker ring is bright", WidgetThemes.relativeLuminance(palette.markerRing) > 0.8)
            assertNotEquals("$ctx marker differs from ring", palette.marker, palette.markerRing)
        }
    }

    @Test
    fun lightThemeIsTheIdentityFilter() {
        val palette = WidgetThemes.palette(WidgetTheme.LIGHT)
        assertFalse(palette.dark)
        assertEquals(listOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f), palette.filterMatrix)
        assertEquals(osmLand, WidgetThemes.transform(palette, osmLand))
        assertEquals(osmRoad, WidgetThemes.transform(palette, osmRoad))
        assertTrue(WidgetThemes.relativeLuminance(palette.background) > 0.7)
        assertEquals(0, palette.gradientTop)
        assertEquals(0, palette.gradientBottom)
    }

    @Test
    fun nightThemeIsActuallyDarkAndNavy() {
        val light = WidgetThemes.palette(WidgetTheme.LIGHT)
        val night = WidgetThemes.palette(WidgetTheme.NIGHT)
        assertTrue(night.dark)

        val lightLand = WidgetThemes.transform(light, osmLand)
        val nightLand = WidgetThemes.transform(night, osmLand)
        val nightRoad = WidgetThemes.transform(night, osmRoad)
        val nightPark = WidgetThemes.transform(night, osmPark)

        // Real darkness: background and transformed land/roads are deep dark navy.
        assertTrue("night background luminance", WidgetThemes.relativeLuminance(night.background) < 0.02)
        assertTrue("night land luminance", WidgetThemes.relativeLuminance(nightLand) < 0.05)
        assertTrue("night road luminance", WidgetThemes.relativeLuminance(nightRoad) < 0.08)
        assertTrue("night land much darker than light", WidgetThemes.relativeLuminance(nightLand) < WidgetThemes.relativeLuminance(lightLand) * 0.25)
        assertTrue("night land is blue-dominant", blue(nightLand) > green(nightLand) && green(nightLand) > red(nightLand))
        assertTrue("night road is brighter than land", WidgetThemes.relativeLuminance(nightRoad) > WidgetThemes.relativeLuminance(nightLand))
        assertTrue("night park stays dark", WidgetThemes.relativeLuminance(nightPark) < 0.06)

        assertTrue(WidgetThemes.relativeLuminance(night.background) < WidgetThemes.relativeLuminance(light.background))
        assertNotEquals(light.background, night.background)
    }

    @Test
    fun retroThemeIsGameBoyGreen() {
        val retro = WidgetThemes.palette(WidgetTheme.RETRO)
        assertTrue(retro.dark)
        val land = WidgetThemes.transform(retro, osmLand)
        val road = WidgetThemes.transform(retro, osmRoad)

        assertTrue("retro land is green", green(land) > red(land) + 40)
        assertTrue("retro land is green", green(land) > blue(land) + 60)
        assertTrue("retro road is green", green(road) > red(road) + 40 && green(road) > blue(road) + 60)
        assertTrue("retro road brighter than land", WidgetThemes.relativeLuminance(road) > WidgetThemes.relativeLuminance(land))
        assertTrue("retro stays dark-ish", WidgetThemes.relativeLuminance(land) < 0.3)
        // Placeholder colors are the classic Game Boy greens.
        assertTrue(green(retro.radarAccent) > red(retro.radarAccent) && green(retro.radarAccent) > blue(retro.radarAccent))
        assertTrue(WidgetThemes.relativeLuminance(retro.background) < 0.05)
    }

    @Test
    fun neonThemeIsDarkPurpleWithCyanAndMagentaOverlay() {
        val neon = WidgetThemes.palette(WidgetTheme.NEON)
        assertTrue(neon.dark)
        val land = WidgetThemes.transform(neon, osmLand)
        val road = WidgetThemes.transform(neon, osmRoad)

        assertTrue("neon background luminance", WidgetThemes.relativeLuminance(neon.background) < 0.02)
        assertTrue("neon land luminance", WidgetThemes.relativeLuminance(land) < 0.05)
        assertTrue("neon road luminance", WidgetThemes.relativeLuminance(road) < 0.06)
        assertTrue("neon land is purple", blue(land) > red(land) && red(land) > green(land))
        assertTrue("neon road brighter than land", WidgetThemes.relativeLuminance(road) > WidgetThemes.relativeLuminance(land))

        // Accent cyan (#00F0FF): marker / compass accent.
        assertEquals(0xFF00F0FF.toInt(), neon.marker)
        assertEquals(0xFF00F0FF.toInt(), neon.radarAccent)
        assertTrue(red(neon.marker) < 80 && green(neon.marker) > 200 && blue(neon.marker) > 200)

        // Duotone gradient overlay: magenta at top-left -> cyan at bottom-right, translucent.
        assertTrue("neon gradient enabled", alpha(neon.gradientTop) in 1..254)
        assertTrue("neon gradient magenta", red(neon.gradientTop) > 200 && green(neon.gradientTop) < 100 && blue(neon.gradientTop) > 150)
        assertTrue("neon gradient cyan", red(neon.gradientBottom) < 80 && green(neon.gradientBottom) > 200 && blue(neon.gradientBottom) > 200)
    }

    @Test
    fun paperThemeIsSepiaParchment() {
        val paper = WidgetThemes.palette(WidgetTheme.PAPER)
        assertFalse(paper.dark)
        val land = WidgetThemes.transform(paper, osmLand)
        val road = WidgetThemes.transform(paper, osmRoad)

        assertTrue("paper land warm R>G>B", red(land) > green(land) && green(land) > blue(land))
        assertTrue("paper road warm R>G>B", red(road) > green(road) && green(road) > blue(road))
        assertTrue("paper land is parchment, not dark", WidgetThemes.relativeLuminance(land) in 0.40..0.75)
        assertTrue("paper road brighter than land", WidgetThemes.relativeLuminance(road) > WidgetThemes.relativeLuminance(land))
        assertTrue("paper is strongly warm", red(land) - blue(land) > 50)
        assertTrue("paper background is parchment", WidgetThemes.relativeLuminance(paper.background) > 0.6)
        assertTrue(red(paper.background) > green(paper.background) && green(paper.background) > blue(paper.background))
    }

    @Test
    fun matrixApplicationClampsChannelsAndPreservesAlpha() {
        val identity = WidgetThemes.palette(WidgetTheme.LIGHT).filterMatrix
        assertEquals(0x80FF8040.toInt(), WidgetThemes.applyMatrix(identity, 0x80FF8040.toInt()))

        val extreme = listOf(
            0f, 0f, 0f, 0f, 1000f,
            0f, 0f, 0f, 0f, -1000f,
            0f, 0f, 0f, 0f, 500f,
            0f, 0f, 0f, 1f, 0f,
        )
        assertEquals(0x40FF00FF, WidgetThemes.applyMatrix(extreme, 0x40808080))

        assertThrows(IllegalArgumentException::class.java) {
            WidgetThemes.applyMatrix(List(19) { 0f }, 0xFF000000.toInt())
        }
    }

    @Test
    fun effectiveDarkHonoursExplicitAppThemeModeForAuto() {
        assertTrue(WidgetThemes.effectiveDark("DARK", systemNight = false))
        assertFalse(WidgetThemes.effectiveDark("LIGHT", systemNight = true))
        assertTrue(WidgetThemes.effectiveDark("SYSTEM", systemNight = true))
        assertFalse(WidgetThemes.effectiveDark("SYSTEM", systemNight = false))
        assertFalse(WidgetThemes.effectiveDark(null, systemNight = false))
        assertTrue(WidgetThemes.effectiveDark("dark", systemNight = false))
    }

    @Test
    fun relativeLuminanceMatchesWcagAnchors() {
        assertEquals(0.0, WidgetThemes.relativeLuminance(0xFF000000.toInt()), 1e-9)
        assertEquals(1.0, WidgetThemes.relativeLuminance(0xFFFFFFFF.toInt()), 1e-9)
        val mid = WidgetThemes.relativeLuminance(0xFF808080.toInt())
        assertTrue(mid > 0.2 && mid < 0.25)
    }

    /** Local alias so the palette theme names read clearly in assertions. */
    private object WidgetPaletteThemeNames {
        val LIGHT = WidgetTheme.LIGHT
        val NIGHT = WidgetTheme.NIGHT
    }
}
