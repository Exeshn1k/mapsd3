package com.mapsd3.widget

import kotlin.math.pow
import kotlin.math.roundToInt

/** Visual themes supported by the home-screen mini-map widget. */
enum class WidgetTheme { LIGHT, NIGHT, RETRO, NEON, PAPER }

/**
 * Complete visual description of one widget theme. Pure Kotlin (no `android.*`) so it can be
 * unit-tested on the JVM. Colors are ARGB ints, [filterMatrix] is a 4x5 Android color matrix
 * (row-major, 20 floats: R, G, B, A rows) applied to OSM tiles via `ColorMatrixColorFilter`.
 */
data class WidgetPalette(
    val theme: WidgetTheme,
    val dark: Boolean,
    /** Opaque background behind tiles and the radar placeholder. */
    val background: Int,
    /** Semitransparent grid lines of the radar placeholder. */
    val grid: Int,
    /** Semitransparent concentric rings / crosshair of the radar placeholder. */
    val radarRing: Int,
    /** Opaque compass ticks, sweep wedge and the "N" mark of the radar placeholder. */
    val radarAccent: Int,
    /** Opaque dot color of the current-location marker (white ring around it). */
    val marker: Int,
    /** Opaque ring color of the current-location marker. */
    val markerRing: Int,
    /** Semitransparent vignette color at the bitmap edges. */
    val vignette: Int,
    /** 4x5 color matrix applied to map tiles. */
    val filterMatrix: List<Float>,
    /** First stop of the optional diagonal gradient overlay (ARGB, alpha 0 = disabled). */
    val gradientTop: Int,
    /** Second stop of the optional diagonal gradient overlay (ARGB, alpha 0 = disabled). */
    val gradientBottom: Int,
)

/**
 * Theme resolution and palettes for the widget. Mirrors the app's `map_style` preference:
 * 0 AUTO, 1 CITY, 2 NIGHT, 3 SCHEMA, 4 RETRO, 5 NEON, 6 PAPER.
 */
object WidgetThemes {
    const val KEY_PREFS = "mapsd3_prefs"
    const val KEY_MAP_STYLE = "map_style"
    const val KEY_THEME_MODE = "theme_mode"

    const val STYLE_AUTO = 0
    const val STYLE_CITY = 1
    const val STYLE_NIGHT = 2
    const val STYLE_SCHEMA = 3
    const val STYLE_RETRO = 4
    const val STYLE_NEON = 5
    const val STYLE_PAPER = 6

    private val IDENTITY: List<Float> = listOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    // Dark navy: luminance gain/offset + navy tint + a bit of original chroma.
    private val NIGHT_MATRIX: List<Float> = luminanceTintMatrix(
        gain = 0.75, offset = -148.0,
        tintR = 0.75, tintG = 0.95, tintB = 1.45,
        biasR = 2.0, biasG = 6.0, biasB = 14.0,
        chroma = 0.22,
    )

    // Game Boy green: monochrome luminance mapped onto a dark/olive green ramp.
    private val RETRO_MATRIX: List<Float> = luminanceTintMatrix(
        gain = 0.75, offset = -55.0,
        tintR = 0.42, tintG = 0.86, tintB = 0.24,
        biasR = 8.0, biasG = 16.0, biasB = 6.0,
        chroma = 0.06,
    )

    // Cyberpunk: deep purple base; the magenta -> cyan gradient overlay adds the duotone.
    private val NEON_MATRIX: List<Float> = luminanceTintMatrix(
        gain = 0.90, offset = -175.0,
        tintR = 1.10, tintG = 0.55, tintB = 1.90,
        biasR = 10.0, biasG = 4.0, biasB = 22.0,
        chroma = 0.30,
    )

    // Sepia / parchment: warm, muted highlights.
    private val PAPER_MATRIX: List<Float> = luminanceTintMatrix(
        gain = 0.92, offset = -20.0,
        tintR = 1.06, tintG = 0.94, tintB = 0.72,
        biasR = 10.0, biasG = 4.0, biasB = -6.0,
        chroma = 0.25,
    )

    private val LIGHT_PALETTE = WidgetPalette(
        theme = WidgetTheme.LIGHT,
        dark = false,
        background = 0xFFE7EFEA.toInt(),
        grid = 0x556B8F84,
        radarRing = 0xB34F7F72.toInt(),
        radarAccent = 0xFF006B5E.toInt(),
        marker = 0xFF006B5E.toInt(),
        markerRing = 0xFFFFFFFF.toInt(),
        vignette = 0x33000000,
        filterMatrix = IDENTITY,
        gradientTop = 0,
        gradientBottom = 0,
    )

    private val NIGHT_PALETTE = WidgetPalette(
        theme = WidgetTheme.NIGHT,
        dark = true,
        background = 0xFF0B1220.toInt(),
        grid = 0x5546709E,
        radarRing = 0xCC6C93C4.toInt(),
        radarAccent = 0xFF7CDBFF.toInt(),
        marker = 0xFF33C6FF.toInt(),
        markerRing = 0xFFFFFFFF.toInt(),
        vignette = 0x66000000,
        filterMatrix = NIGHT_MATRIX,
        gradientTop = 0,
        gradientBottom = 0,
    )

    private val RETRO_PALETTE = WidgetPalette(
        theme = WidgetTheme.RETRO,
        dark = true,
        background = 0xFF0F2410.toInt(),
        grid = 0x553A6B1F,
        radarRing = 0xCC8BAC0F.toInt(),
        radarAccent = 0xFF9BBC0F.toInt(),
        marker = 0xFF9BBC0F.toInt(),
        markerRing = 0xFFFFFFFF.toInt(),
        vignette = 0x55000000,
        filterMatrix = RETRO_MATRIX,
        gradientTop = 0,
        gradientBottom = 0,
    )

    private val NEON_PALETTE = WidgetPalette(
        theme = WidgetTheme.NEON,
        dark = true,
        background = 0xFF0B0518.toInt(),
        grid = 0x665A2A9E,
        radarRing = 0xCC8A4DFF.toInt(),
        radarAccent = 0xFF00F0FF.toInt(),
        marker = 0xFF00F0FF.toInt(),
        markerRing = 0xFFFFFFFF.toInt(),
        vignette = 0x70000000,
        filterMatrix = NEON_MATRIX,
        gradientTop = 0x40FF2BD6,
        gradientBottom = 0x4D00F0FF,
    )

    private val PAPER_PALETTE = WidgetPalette(
        theme = WidgetTheme.PAPER,
        dark = false,
        background = 0xFFEADDC2.toInt(),
        grid = 0x66A88F68,
        radarRing = 0xCCA5855A.toInt(),
        radarAccent = 0xFF8A5A2B.toInt(),
        marker = 0xFF8A5A2B.toInt(),
        markerRing = 0xFFFFFFFF.toInt(),
        vignette = 0x3D4A3520,
        filterMatrix = PAPER_MATRIX,
        gradientTop = 0,
        gradientBottom = 0,
    )

    /**
     * Effective dark mode for AUTO map style: the app's explicit LIGHT/DARK preference wins over
     * the system uiMode, so the widget palette matches the app's map.
     */
    fun effectiveDark(themeMode: String?, systemNight: Boolean): Boolean = when (themeMode?.trim()?.uppercase()) {
        "DARK" -> true
        "LIGHT" -> false
        else -> systemNight
    }

    /** Resolves `map_style` + effective dark mode to one of the widget palettes. */
    fun themeFor(mapStyle: Int, systemNight: Boolean): WidgetTheme = when (mapStyle) {
        STYLE_CITY, STYLE_SCHEMA -> WidgetTheme.LIGHT
        STYLE_NIGHT -> WidgetTheme.NIGHT
        STYLE_RETRO -> WidgetTheme.RETRO
        STYLE_NEON -> WidgetTheme.NEON
        STYLE_PAPER -> WidgetTheme.PAPER
        // AUTO (0) and unknown values follow the system light/night mode.
        else -> if (systemNight) WidgetTheme.NIGHT else WidgetTheme.LIGHT
    }

    fun paletteFor(mapStyle: Int, systemNight: Boolean): WidgetPalette = palette(themeFor(mapStyle, systemNight))

    fun palette(theme: WidgetTheme): WidgetPalette = when (theme) {
        WidgetTheme.LIGHT -> LIGHT_PALETTE
        WidgetTheme.NIGHT -> NIGHT_PALETTE
        WidgetTheme.RETRO -> RETRO_PALETTE
        WidgetTheme.NEON -> NEON_PALETTE
        WidgetTheme.PAPER -> PAPER_PALETTE
    }

    /**
     * Applies an Android-style 4x5 color matrix to an ARGB color. Mirrors `ColorMatrix` math so
     * tests can assert the actual tile colors without Android graphics.
     */
    fun applyMatrix(matrix: List<Float>, argb: Int): Int {
        require(matrix.size == 20) { "Color matrix must have 20 elements, got ${matrix.size}" }
        val a = (argb ushr 24) and 0xFF
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        fun row(index: Int): Int {
            val value = matrix[index] * r + matrix[index + 1] * g + matrix[index + 2] * b +
                matrix[index + 3] * a + matrix[index + 4]
            return value.roundToInt().coerceIn(0, 255)
        }
        val outA = row(15)
        val outR = row(0)
        val outG = row(5)
        val outB = row(10)
        return (outA shl 24) or (outR shl 16) or (outG shl 8) or outB
    }

    /** Color of an opaque pixel after the theme's tile filter. */
    fun transform(palette: WidgetPalette, argb: Int): Int = applyMatrix(palette.filterMatrix, argb)

    /** WCAG relative luminance of an sRGB color (0 = black, 1 = white). */
    fun relativeLuminance(argb: Int): Double {
        fun linear(channel: Int): Double {
            val s = channel / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        val r = linear((argb ushr 16) and 0xFF)
        val g = linear((argb ushr 8) and 0xFF)
        val b = linear(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /**
     * Builds a tile filter that maps sRGB luminance L to `tint * (gain * L + offset) + bias` and
     * keeps a fraction [chroma] of the original per-channel chroma (C - L), so parks/water keep a
     * hint of hue while the whole map follows the palette. Alpha is preserved.
     */
    internal fun luminanceTintMatrix(
        gain: Double,
        offset: Double,
        tintR: Double,
        tintG: Double,
        tintB: Double,
        biasR: Double,
        biasG: Double,
        biasB: Double,
        chroma: Double,
    ): List<Float> {
        val lr = 0.2126
        val lg = 0.7152
        val lb = 0.0722

        fun row(tint: Double, channel: Int, bias: Double): List<Float> {
            val coefficients = doubleArrayOf(tint * gain * lr, tint * gain * lg, tint * gain * lb)
            coefficients[channel] += chroma
            coefficients[0] -= chroma * lr
            coefficients[1] -= chroma * lg
            coefficients[2] -= chroma * lb
            return listOf(
                coefficients[0].toFloat(),
                coefficients[1].toFloat(),
                coefficients[2].toFloat(),
                0f,
                (tint * offset + bias).toFloat(),
            )
        }

        return row(tintR, 0, biasR) + row(tintG, 1, biasG) + row(tintB, 2, biasB) +
            listOf(0f, 0f, 0f, 1f, 0f)
    }
}
