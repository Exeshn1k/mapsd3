package com.mapsd3.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class WidgetTileMathTest {

    // Moscow, Red Square area.
    private val moscowLat = 55.7539
    private val moscowLon = 37.6208

    @Test
    fun moscowAtZoom15MapsToExpectedSlippyTileAndOffset() {
        val z = 15
        val frac = WidgetTileMath.lonLatToFractionalTile(moscowLon, moscowLat, z)
        assertEquals(19808.32881777778, frac.x, 1e-6)
        assertEquals(10243.668331481553, frac.y, 1e-6)

        val tile = WidgetTileMath.lonLatToTile(moscowLon, moscowLat, z)
        assertEquals(WidgetTile(z, 19808, 10243), tile)

        val offset = WidgetTileMath.pixelOffsetInTile(moscowLon, moscowLat, z)
        assertEquals(84.177351, offset.x, 1e-3)
        assertEquals(171.092859, offset.y, 1e-3)
        assertTrue(offset.x >= 0.0 && offset.x < 256.0)
        assertTrue(offset.y >= 0.0 && offset.y < 256.0)
    }

    @Test
    fun moscowAtZoom14MapsToExpectedTile() {
        val frac = WidgetTileMath.lonLatToFractionalTile(moscowLon, moscowLat, 14)
        assertEquals(9904.16440888889, frac.x, 1e-6)
        assertEquals(5121.834165740776, frac.y, 1e-6)
        assertEquals(WidgetTile(14, 9904, 5121), WidgetTileMath.lonLatToTile(moscowLon, moscowLat, 14))
    }

    @Test
    fun knownWorldReferencePoints() {
        // (0, 0) sits exactly on a tile corner at zoom 1 -> tile (1, 1).
        assertEquals(FractionalTile(1.0, 1.0), WidgetTileMath.lonLatToFractionalTile(0.0, 0.0, 1))
        assertEquals(WidgetTile(1, 1, 1), WidgetTileMath.lonLatToTile(0.0, 0.0, 1))
        val zeroOffset = WidgetTileMath.pixelOffsetInTile(0.0, 0.0, 1)
        assertEquals(0.0, zeroOffset.x, 1e-9)
        assertEquals(0.0, zeroOffset.y, 1e-9)

        // Zoom 0: the whole world is one tile, (0, 0) is its center.
        assertNotNull(WidgetTileMath.lonLatToTile(0.0, 0.0, 0))
        val world = WidgetTileMath.lonLatToTile(0.0, 0.0, 0)
        assertEquals(WidgetTile(0, 0, 0), world)
        val worldOffset = WidgetTileMath.pixelOffsetInTile(0.0, 0.0, 0)
        assertEquals(128.0, worldOffset.x, 1e-9)
        assertEquals(128.0, worldOffset.y, 1e-9)

        assertEquals(WidgetTile(15, 16372, 10896), WidgetTileMath.lonLatToTile(-0.1278, 51.5074, 15)) // London
        assertEquals(WidgetTile(15, 5241, 12665), WidgetTileMath.lonLatToTile(-122.4194, 37.7749, 15)) // San Francisco
        assertEquals(WidgetTile(15, 30147, 19663), WidgetTileMath.lonLatToTile(151.2093, -33.8688, 15)) // Sydney
        assertEquals(WidgetTile(15, 19395, 7603), WidgetTileMath.lonLatToTile(33.0827, 68.9585, 15)) // Murmansk
    }

    @Test
    fun zoomIsClampedToSupportedRange() {
        assertEquals(0, WidgetTileMath.clampZoom(-5))
        assertEquals(19, WidgetTileMath.clampZoom(19))
        assertEquals(19, WidgetTileMath.clampZoom(42))
        assertEquals(1, WidgetTileMath.tileCount(0))
        assertEquals(32768, WidgetTileMath.tileCount(15))
        assertEquals(524288, WidgetTileMath.tileCount(99))
        // Out-of-range zoom is clamped, not rejected.
        assertEquals(WidgetTileMath.lonLatToTile(moscowLon, moscowLat, 19), WidgetTileMath.lonLatToTile(moscowLon, moscowLat, 50))
        assertEquals(WidgetTileMath.lonLatToFractionalTile(moscowLon, moscowLat, 0), WidgetTileMath.lonLatToFractionalTile(moscowLon, moscowLat, -3))
    }

    @Test
    fun latitudeIsClampedToWebMercatorRange() {
        val maxLat = WidgetTileMath.MAX_LATITUDE
        assertEquals(maxLat, WidgetTileMath.clampLatitude(90.0), 1e-9)
        assertEquals(-maxLat, WidgetTileMath.clampLatitude(-90.0), 1e-9)
        assertEquals(0.0, WidgetTileMath.clampLatitude(Double.NaN), 0.0)

        assertEquals(0.0, WidgetTileMath.latToTileY(90.0, 15), 1e-5)
        assertEquals(0.0, WidgetTileMath.latToTileY(maxLat, 15), 1e-5)
        assertEquals(32768.0, WidgetTileMath.latToTileY(-90.0, 15), 1e-5)
        assertEquals(32768.0, WidgetTileMath.latToTileY(-maxLat, 15), 1e-5)

        assertEquals(0, WidgetTileMath.lonLatToTile(0.0, 90.0, 15).y)
        assertEquals(32767, WidgetTileMath.lonLatToTile(0.0, -90.0, 15).y)

        val clampedNorth = WidgetTileMath.lonLatToFractionalTile(moscowLon, 89.9, 15)
        assertEquals(WidgetTileMath.lonLatToFractionalTile(moscowLon, maxLat, 15), clampedNorth)
    }

    @Test
    fun longitudeIsClampedAndWrappedAcrossAntimeridian() {
        assertEquals(-180.0, WidgetTileMath.clampLongitude(-250.0), 0.0)
        assertEquals(180.0, WidgetTileMath.clampLongitude(250.0), 0.0)
        assertEquals(0.0, WidgetTileMath.clampLongitude(Double.NaN), 0.0)

        assertEquals(2.0, WidgetTileMath.lonToTileX(180.0, 1), 1e-9)
        assertEquals(0.0, WidgetTileMath.lonToTileX(-180.0, 1), 1e-9)

        // +180 and -180 are the same meridian: both wrap to tile column 0.
        assertEquals(0, WidgetTileMath.lonLatToTile(180.0, 0.0, 1).x)
        assertEquals(0, WidgetTileMath.lonLatToTile(-180.0, 0.0, 1).x)
        assertEquals(0, WidgetTileMath.lonLatToTile(540.0, 0.0, 1).x)
        assertEquals(0, WidgetTileMath.lonLatToTile(-540.0, 0.0, 1).x)
        // Just east of the antimeridian (-179.999) is the first column, just west (+179.999) is the last.
        assertEquals(0, WidgetTileMath.lonLatToTile(-179.999, 0.0, 15).x)
        assertEquals(32767, WidgetTileMath.lonLatToTile(179.999, 0.0, 15).x)
    }

    @Test
    fun wrapXHandlesNegativeAndOverflowingColumns() {
        assertEquals(1, WidgetTileMath.wrapX(-1, 1))
        assertEquals(0, WidgetTileMath.wrapX(2, 1))
        assertEquals(5, WidgetTileMath.wrapX(32768 + 5, 15))
        assertEquals(32765, WidgetTileMath.wrapX(-3, 15))
        assertEquals(0, WidgetTileMath.wrapX(0, 0))
        assertEquals(0, WidgetTileMath.wrapX(5, 0))
        assertEquals(0, WidgetTileMath.wrapX(-1, 0))
        assertEquals(0, WidgetTileMath.wrapX(1 shl 19, 19))
        assertEquals((1 shl 19) - 1, WidgetTileMath.wrapX(-1, 19))

        assertEquals(0, WidgetTileMath.clampY(-10, 15))
        assertEquals(32767, WidgetTileMath.clampY(99999, 15))
        assertEquals(0, WidgetTileMath.clampY(3, 0))
    }

    @Test
    fun inverseConversionsRoundTrip() {
        val z = 15
        val frac = WidgetTileMath.lonLatToFractionalTile(moscowLon, moscowLat, z)
        assertEquals(moscowLon, WidgetTileMath.tileXToLon(frac.x, z), 1e-9)
        assertEquals(moscowLat, WidgetTileMath.tileYToLat(frac.y, z), 1e-9)

        val cities = listOf(
            moscowLat to moscowLon,
            51.5074 to -0.1278,
            37.7749 to -122.4194,
            -33.8688 to 151.2093,
            68.9585 to 33.0827,
        )
        for ((lat, lon) in cities) {
            for (zoom in listOf(0, 5, 10, 14, 15, 19)) {
                val f = WidgetTileMath.lonLatToFractionalTile(lon, lat, zoom)
                assertEquals("lon roundtrip z=$zoom", lon, WidgetTileMath.tileXToLon(f.x, zoom), 1e-7)
                assertEquals("lat roundtrip z=$zoom", lat, WidgetTileMath.tileYToLat(f.y, zoom), 1e-7)
            }
        }

        assertEquals(-180.0, WidgetTileMath.tileXToLon(0.0, 15), 1e-9)
        assertEquals(180.0, WidgetTileMath.tileXToLon(32768.0, 15), 1e-9)
        assertEquals(WidgetTileMath.MAX_LATITUDE, WidgetTileMath.tileYToLat(0.0, 15), 1e-6)
        assertEquals(-WidgetTileMath.MAX_LATITUDE, WidgetTileMath.tileYToLat(32768.0, 15), 1e-6)
    }

    @Test
    fun pixelOffsetsStayInsideTileForAllZones() {
        val points = listOf(
            moscowLat to moscowLon,
            51.5074 to -0.1278,
            37.7749 to -122.4194,
            -33.8688 to 151.2093,
            0.0 to 0.0,
            85.0 to 179.9,
            -85.0 to -179.9,
        )
        for ((lat, lon) in points) {
            for (zoom in listOf(0, 5, 10, 14, 15, 19)) {
                val offset = WidgetTileMath.pixelOffsetInTile(lon, lat, zoom)
                assertTrue("x offset at z=$zoom: ${offset.x}", offset.x >= 0.0 && offset.x < 256.0)
                assertTrue("y offset at z=$zoom: ${offset.y}", offset.y >= 0.0 && offset.y < 256.0)
            }
        }
        // Moscow world pixel position at zoom 15: fractional tile * 256.
        val frac = WidgetTileMath.lonLatToFractionalTile(moscowLon, moscowLat, 15)
        val offset = WidgetTileMath.pixelOffsetInTile(moscowLon, moscowLat, 15)
        assertEquals((frac.x - kotlin.math.floor(frac.x)) * 256.0, offset.x, 1e-6)
        assertEquals((frac.y - kotlin.math.floor(frac.y)) * 256.0, offset.y, 1e-6)
    }

    @Test
    fun visibleTilesCoverViewportCenteredOnMoscow() {
        val z = 15
        val frac = WidgetTileMath.lonLatToFractionalTile(moscowLon, moscowLat, z)
        val placements = WidgetTileMath.visibleTiles(frac.x, frac.y, 656, 656, z)

        // 656 px / 256 px = 2.56 tiles -> a 3x3 grid centered on the location.
        assertEquals(9, placements.size)
        assertEquals(9, placements.map { WidgetTile(z, it.tileX, it.tileY) }.toSet().size)
        assertEquals(listOf(19807, 19808, 19809), placements.map { it.column }.distinct().sorted())
        assertEquals(listOf(10242, 10243, 10244), placements.map { it.tileY }.distinct().sorted())
        assertTrue(placements.all { it.tileX in 0 until 32768 && it.tileY in 0 until 32768 })

        val centerTile = placements.first { it.tileX == 19808 && it.tileY == 10243 }
        assertEquals(328.0 - 84.17735111154616, centerTile.left, 1e-3)
        assertEquals(328.0 - 171.0928592775017, centerTile.top, 1e-3)

        // The widget center (328, 328) is covered by exactly the Moscow tile, at the fixed 256 px tile size.
        val covering = placements.filter { 328.0 >= it.left && 328.0 < it.left + 256.0 && 328.0 >= it.top && 328.0 < it.top + 256.0 }
        assertEquals(1, covering.size)
        assertEquals(19808, covering.single().tileX)
        assertEquals(10243, covering.single().tileY)
    }

    @Test
    fun nearTileCornerNeedsFourByFourGridAndStillCoversViewport() {
        val z = 15
        val placements = WidgetTileMath.visibleTiles(100.99, 200.99, 656, 656, z)
        assertEquals(listOf(99, 100, 101, 102), placements.map { it.column }.distinct().sorted())
        assertEquals(listOf(199, 200, 201, 202), placements.map { it.tileY }.distinct().sorted())
        assertEquals(16, placements.size)

        val leftmost = placements.minOf { it.left }
        val rightmost = placements.maxOf { it.left + 256.0 }
        val topmost = placements.minOf { it.top }
        val bottommost = placements.maxOf { it.top + 256.0 }
        assertTrue("left edge covered", leftmost <= 0.0)
        assertTrue("right edge covered", rightmost >= 656.0)
        assertTrue("top edge covered", topmost <= 0.0)
        assertTrue("bottom edge covered", bottommost >= 656.0)
    }

    @Test
    fun visibleTilesWrapColumnsAcrossDateLine() {
        val z = 15
        val n = WidgetTileMath.tileCount(z)

        val east = WidgetTileMath.visibleTiles(n - 0.1, 10243.5, 656, 656, z)
        assertEquals(listOf(n - 2, n - 1, n, n + 1), east.map { it.column }.distinct().sorted())
        val byColumn = east.distinctBy { it.column }.associateBy { it.column }
        assertEquals(n - 2, byColumn.getValue(n - 2).tileX)
        assertEquals(n - 1, byColumn.getValue(n - 1).tileX)
        assertEquals(0, byColumn.getValue(n).tileX)
        assertEquals(1, byColumn.getValue(n + 1).tileX)
        assertTrue(east.all { it.tileX in 0 until n })

        val west = WidgetTileMath.visibleTiles(0.1, 10243.5, 656, 656, z)
        assertEquals(listOf(-2, -1, 0, 1), west.map { it.column }.distinct().sorted())
        val westByColumn = west.distinctBy { it.column }.associateBy { it.column }
        assertEquals(n - 2, westByColumn.getValue(-2).tileX)
        assertEquals(n - 1, westByColumn.getValue(-1).tileX)
        assertEquals(0, westByColumn.getValue(0).tileX)
        assertEquals(1, westByColumn.getValue(1).tileX)
        assertEquals(328.0 + (-2 - 0.1) * 256.0, westByColumn.getValue(-2).left, 1e-6)
    }

    @Test
    fun visibleTilesClampRowsAtPoles() {
        val z = 15
        val n = WidgetTileMath.tileCount(z)

        val north = WidgetTileMath.visibleTiles(0.5, 0.2, 656, 656, z)
        assertEquals(listOf(0, 1), north.map { it.tileY }.distinct().sorted())
        assertTrue(north.all { it.tileY in 0 until n })
        // Column still wraps even at the pole: columns -1..1 -> tiles n-1, 0, 1.
        assertEquals(n - 1, north.first { it.column == -1 }.tileX)

        val south = WidgetTileMath.visibleTiles(0.5, n - 0.2, 656, 656, z)
        assertEquals(listOf(n - 2, n - 1), south.map { it.tileY }.distinct().sorted())
        assertTrue(south.all { it.tileY in 0 until n })
    }

    @Test
    fun visibleTilesRejectsDegenerateInput() {
        assertTrue(WidgetTileMath.visibleTiles(100.5, 100.5, 0, 656, 15).isEmpty())
        assertTrue(WidgetTileMath.visibleTiles(100.5, 100.5, 656, -1, 15).isEmpty())
        assertTrue(WidgetTileMath.visibleTiles(100.5, 100.5, 656, 656, 15, tileSize = 0).isEmpty())
        assertTrue(WidgetTileMath.visibleTiles(Double.NaN, 100.5, 656, 656, 15).isEmpty())
    }

    @Test
    fun tileUrlAndCacheFileNameFollowOsmScheme() {
        val tile = WidgetTile(15, 19808, 10243)
        assertEquals("https://tile.openstreetmap.org/15/19808/10243.png", WidgetTileMath.tileUrl(tile))
        assertEquals("15_19808_10243.png", WidgetTileMath.cacheFileName(tile))
        assertEquals("14_0_0.png", WidgetTileMath.cacheFileName(WidgetTile(14, 0, 0)))
    }

    @Test
    fun widgetZoomUses14ForSmallWidgetsAnd15Otherwise() {
        assertEquals(14, WidgetTileMath.widgetZoom(180, 180))
        assertEquals(14, WidgetTileMath.widgetZoom(199, 400))
        assertEquals(14, WidgetTileMath.widgetZoom(400, 199))
        assertEquals(15, WidgetTileMath.widgetZoom(200, 200))
        assertEquals(15, WidgetTileMath.widgetZoom(250, 250))
        assertEquals(15, WidgetTileMath.widgetZoom(320, 260))
        assertFalse(WidgetTileMath.widgetZoom(250, 250) == 14)
    }
}
