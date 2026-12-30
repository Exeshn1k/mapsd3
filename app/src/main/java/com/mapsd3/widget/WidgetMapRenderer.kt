package com.mapsd3.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Paints the widget bitmap: a theme-colored radar compass as the base layer (also the offline /
 * no-permission placeholder), real OSM tiles around the coordinate, the theme color filter, an
 * optional duotone gradient (NEON), a light vignette and the location marker in the center.
 * No invented streets or place names are ever drawn when tiles are unavailable.
 */
object WidgetMapRenderer {
    const val CORNER_RADIUS_DP = 24f

    fun render(
        widthPx: Int,
        heightPx: Int,
        center: WidgetLatLon?,
        zoom: Int,
        tiles: Map<WidgetTile, Bitmap>,
        palette: WidgetPalette,
        density: Float,
    ): Bitmap {
        val width = widthPx.coerceAtLeast(1)
        val height = heightPx.coerceAtLeast(1)
        val safeDensity = if (density > 0f) density else 1f
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = width.toFloat()
        val h = height.toFloat()
        val minDim = min(w, h)

        // Radar/compass base: visible when there is no location or when tiles are missing.
        drawRadarBackdrop(canvas, w, h, palette, safeDensity)

        if (center != null) {
            val z = WidgetTileMath.clampZoom(zoom)
            val fractional = WidgetTileMath.lonLatToFractionalTile(center.longitude, center.latitude, z)
            val placements = WidgetTileMath.visibleTiles(
                centerX = fractional.x,
                centerY = fractional.y,
                widthPx = width,
                heightPx = height,
                zoom = z,
                tileSize = WidgetTileMath.TILE_SIZE,
            )
            val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                isAntiAlias = false
                colorFilter = ColorMatrixColorFilter(palette.filterMatrix.toFloatArray())
            }
            val tileSize = WidgetTileMath.TILE_SIZE.toFloat()
            for (placement in placements) {
                val tile = tiles[WidgetTile(z, placement.tileX, placement.tileY)] ?: continue
                // +0.5 px overlap hides seams between neighbouring tiles at fractional offsets.
                val dst = RectF(
                    placement.left.toFloat(),
                    placement.top.toFloat(),
                    placement.left.toFloat() + tileSize + 0.5f,
                    placement.top.toFloat() + tileSize + 0.5f,
                )
                canvas.drawBitmap(tile, null, dst, tilePaint)
            }
        }

        if (palette.gradientTop != 0 || palette.gradientBottom != 0) {
            val overlay = Paint(Paint.DITHER_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w, h,
                    palette.gradientTop, palette.gradientBottom,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w, h, overlay)
        }

        drawVignette(canvas, w, h, palette)

        if (center != null) {
            drawMarker(canvas, w / 2f, h / 2f, minDim, palette, safeDensity)
        }

        clipRoundedCorners(canvas, w, h, CORNER_RADIUS_DP * safeDensity)
        return bitmap
    }

    private fun drawRadarBackdrop(canvas: Canvas, w: Float, h: Float, palette: WidgetPalette, density: Float) {
        canvas.drawColor(palette.background)
        val cx = w / 2f
        val cy = h / 2f
        val outer = min(w, h) * 0.40f

        // Subtle square grid aligned to the center.
        val step = 28f * density
        if (step > 0f) {
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.grid
                style = Paint.Style.STROKE
                strokeWidth = 1f * density
            }
            val cols = ceil(w / (2f * step)).toInt() + 1
            for (i in -cols..cols) {
                val x = cx + i * step
                if (x >= 0f && x <= w) canvas.drawLine(x, 0f, x, h, gridPaint)
            }
            val rows = ceil(h / (2f * step)).toInt() + 1
            for (i in -rows..rows) {
                val y = cy + i * step
                if (y >= 0f && y <= h) canvas.drawLine(0f, y, w, y, gridPaint)
            }
        }

        // Concentric radar rings.
        val ringBaseAlpha = (palette.radarRing ushr 24) and 0xFF
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.radarRing
            style = Paint.Style.STROKE
            strokeWidth = 1.25f * density
        }
        for (i in 1..4) {
            ringPaint.alpha = (ringBaseAlpha * (0.55f + 0.15f * i)).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, cy, outer * i / 4f, ringPaint)
        }

        // Crosshair.
        val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.radarRing
            alpha = 110
            style = Paint.Style.STROKE
            strokeWidth = 1f * density
        }
        canvas.drawLine(cx - outer, cy, cx + outer, cy, crossPaint)
        canvas.drawLine(cx, cy - outer, cx, cy + outer, crossPaint)

        // Compass ticks every 30 degrees, longer on the cardinal directions.
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.radarAccent
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
            strokeCap = Paint.Cap.ROUND
        }
        for (degrees in 0 until 360 step 30) {
            val angle = Math.toRadians(degrees.toDouble())
            val innerRadius = outer - (if (degrees % 90 == 0) 8f else 4f) * density
            val outerRadius = outer + 1.5f * density
            val sx = cx + (sin(angle) * innerRadius).toFloat()
            val sy = cy - (cos(angle) * innerRadius).toFloat()
            val ex = cx + (sin(angle) * outerRadius).toFloat()
            val ey = cy - (cos(angle) * outerRadius).toFloat()
            canvas.drawLine(sx, sy, ex, ey, tickPaint)
        }

        // Soft radar sweep wedge.
        val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.radarAccent
            alpha = 36
            style = Paint.Style.FILL
        }
        val outerRect = RectF(cx - outer, cy - outer, cx + outer, cy + outer)
        canvas.drawArc(outerRect, -70f, 55f, true, sweepPaint)

        // North mark just above the outer ring, kept inside the bitmap.
        val northPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.radarAccent
            textSize = 11f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val desiredBaseline = cy - outer - 4f * density
        val baseline = maxOf(desiredBaseline, -northPaint.ascent() + 1f * density)
        canvas.drawText("N", cx, baseline, northPaint)
    }

    private fun drawVignette(canvas: Canvas, w: Float, h: Float, palette: WidgetPalette) {
        if (((palette.vignette ushr 24) and 0xFF) == 0) return
        val paint = Paint(Paint.DITHER_FLAG).apply {
            shader = RadialGradient(
                w / 2f,
                h / 2f,
                maxOf(w, h) * 0.72f,
                intArrayOf(0x00000000, palette.vignette),
                floatArrayOf(0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    private fun drawMarker(canvas: Canvas, cx: Float, cy: Float, minDim: Float, palette: WidgetPalette, density: Float) {
        val outer = minOf(11f * density, minDim * 0.05f).coerceAtLeast(6f * density)
        canvas.drawCircle(
            cx,
            cy + 1.5f * density,
            outer * 1.18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 },
        )
        canvas.drawCircle(
            cx,
            cy,
            outer,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.markerRing },
        )
        canvas.drawCircle(
            cx,
            cy,
            outer * 0.62f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.marker },
        )
    }

    private fun clipRoundedCorners(canvas: Canvas, w: Float, h: Float, radius: Float) {
        val r = radius.coerceAtMost(min(w, h) / 2f)
        if (r <= 0f) return
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        canvas.drawRoundRect(0f, 0f, w, h, r, r, maskPaint)
    }
}
