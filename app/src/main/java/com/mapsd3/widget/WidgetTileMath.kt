package com.mapsd3.widget

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sinh
import kotlin.math.tan

/** Geographic coordinate used by the home-screen mini-map widget (no Android dependencies). */
data class WidgetLatLon(val latitude: Double, val longitude: Double)

/** Integer slippy-map tile address (OSM / XYZ scheme). */
data class WidgetTile(val zoom: Int, val x: Int, val y: Int)

/** Fractional tile coordinates: the integer part is the tile index, the fraction is the offset inside it. */
data class FractionalTile(val x: Double, val y: Double)

/** Offset of a coordinate inside its own 256 px tile, in pixels `[0, tileSize)`. */
data class TilePixelOffset(val x: Double, val y: Double)

/**
 * Placement of one tile on the widget bitmap. [column] is the unwrapped X index used to position the
 * tile, [tileX] is the same column wrapped into `0 until 2^zoom` (the actual OSM tile address).
 */
data class TilePlacement(
    val tileX: Int,
    val tileY: Int,
    val column: Int,
    val left: Double,
    val top: Double,
)

/**
 * Pure slippy-map math for the widget. Kept free of `android.*` imports so it runs in plain JVM
 * unit tests. Zoom is Web Mercator (OSM) zoom, tile size is 256 px.
 */
object WidgetTileMath {
    const val TILE_SIZE = 256
    const val MAX_LATITUDE = 85.05112878
    const val MIN_ZOOM = 0
    const val MAX_ZOOM = 19

    /** Below this widget side (dp) the widget uses zoom 14 instead of 15 so more area fits. */
    const val SMALL_WIDGET_DP = 200

    private const val TILE_SERVER = "https://tile.openstreetmap.org"

    fun clampZoom(zoom: Int): Int = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)

    /** Number of tiles per axis at [zoom]: 2^zoom. */
    fun tileCount(zoom: Int): Int = 1 shl clampZoom(zoom)

    /** Wraps a column index into `0 until 2^zoom` (handles negative values across the antimeridian). */
    fun wrapX(x: Int, zoom: Int): Int {
        val n = tileCount(zoom)
        return ((x % n) + n) % n
    }

    /** Clamps a row index into `0 until 2^zoom` (Web Mercator ends at the poles). */
    fun clampY(y: Int, zoom: Int): Int = y.coerceIn(0, tileCount(zoom) - 1)

    fun clampLatitude(latitude: Double): Double {
        if (latitude.isNaN()) return 0.0
        return latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE)
    }

    fun clampLongitude(longitude: Double): Double {
        if (longitude.isNaN()) return 0.0
        return longitude.coerceIn(-180.0, 180.0)
    }

    /** Fractional tile X at [zoom] (continuous, may equal `2^zoom` for longitude +180). */
    fun lonToTileX(longitude: Double, zoom: Int): Double {
        val z = clampZoom(zoom)
        return (clampLongitude(longitude) + 180.0) / 360.0 * tileCount(z)
    }

    /** Fractional tile Y at [zoom] (continuous, 0 at the north edge, `2^zoom` at the south edge). */
    fun latToTileY(latitude: Double, zoom: Int): Double {
        val z = clampZoom(zoom)
        val rad = Math.toRadians(clampLatitude(latitude))
        return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * tileCount(z)
    }

    /** Longitude of the left edge of fractional tile column [tileX]. */
    fun tileXToLon(tileX: Double, zoom: Int): Double = tileX / tileCount(zoom) * 360.0 - 180.0

    /** Latitude of the top edge of fractional tile row [tileY]. */
    fun tileYToLat(tileY: Double, zoom: Int): Double {
        val n = PI - 2.0 * PI * tileY / tileCount(zoom)
        return Math.toDegrees(atan(sinh(n)))
    }

    fun lonLatToFractionalTile(longitude: Double, latitude: Double, zoom: Int): FractionalTile {
        val z = clampZoom(zoom)
        return FractionalTile(lonToTileX(longitude, z), latToTileY(latitude, z))
    }

    /** Wrapped tile address containing the coordinate. */
    fun lonLatToTile(longitude: Double, latitude: Double, zoom: Int): WidgetTile {
        val z = clampZoom(zoom)
        val fx = floor(lonToTileX(longitude, z)).toInt()
        val fy = floor(latToTileY(latitude, z)).toInt()
        return WidgetTile(z, wrapX(fx, z), clampY(fy, z))
    }

    /** Pixel offset of the coordinate inside its own tile, for a tile rendered at [tileSize] px. */
    fun pixelOffsetInTile(
        longitude: Double,
        latitude: Double,
        zoom: Int,
        tileSize: Int = TILE_SIZE,
    ): TilePixelOffset {
        val z = clampZoom(zoom)
        val fx = lonToTileX(longitude, z)
        val fy = latToTileY(latitude, z)
        return TilePixelOffset(
            x = (fx - floor(fx)) * tileSize,
            y = (fy - floor(fy)) * tileSize,
        )
    }

    /**
     * All tiles needed to paint a [widthPx] x [heightPx] viewport whose center is the fractional
     * tile coordinate ([centerX], [centerY]). The viewport is centered on the coordinate; columns
     * wrap horizontally, rows are clamped to the valid tile range.
     */
    fun visibleTiles(
        centerX: Double,
        centerY: Double,
        widthPx: Int,
        heightPx: Int,
        zoom: Int,
        tileSize: Int = TILE_SIZE,
    ): List<TilePlacement> {
        if (widthPx <= 0 || heightPx <= 0 || tileSize <= 0) return emptyList()
        if (!centerX.isFinite() || !centerY.isFinite()) return emptyList()
        val z = clampZoom(zoom)
        val n = tileCount(z)
        val halfW = widthPx / 2.0
        val halfH = heightPx / 2.0
        val startCol = floor(centerX - halfW / tileSize).toInt()
        val endCol = ceil(centerX + halfW / tileSize).toInt() - 1
        val startRow = max(0, floor(centerY - halfH / tileSize).toInt())
        val endRow = min(n - 1, ceil(centerY + halfH / tileSize).toInt() - 1)
        if (startRow > endRow) return emptyList()

        val placements = ArrayList<TilePlacement>((endCol - startCol + 1) * (endRow - startRow + 1))
        for (row in startRow..endRow) {
            val top = halfH + (row - centerY) * tileSize
            for (col in startCol..endCol) {
                val left = halfW + (col - centerX) * tileSize
                placements += TilePlacement(
                    tileX = wrapX(col, z),
                    tileY = row,
                    column = col,
                    left = left,
                    top = top,
                )
            }
        }
        return placements
    }

    /** Widget zoom: 15 (street level) normally, 14 for a small widget so it shows more context. */
    fun widgetZoom(widthDp: Int, heightDp: Int): Int =
        if (min(widthDp, heightDp) < SMALL_WIDGET_DP) 14 else 15

    /** Canonical OSM raster tile URL. */
    fun tileUrl(tile: WidgetTile): String = "$TILE_SERVER/${tile.zoom}/${tile.x}/${tile.y}.png"

    /** Cache file name inside `cacheDir/widget_tiles`: `{z}_{x}_{y}.png`. */
    fun cacheFileName(tile: WidgetTile): String = "${tile.zoom}_${tile.x}_${tile.y}.png"
}
