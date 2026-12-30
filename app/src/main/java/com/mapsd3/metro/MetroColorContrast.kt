package com.mapsd3.metro

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Контраст цветов линий/бейджей на светлой и тёмной темах (WCAG 2.x, sRGB).
 * Работает с ARGB `Long` (как в `MetroLine.color`), поэтому не зависит от Android.
 */
object MetroColorContrast {

    const val MIN_LINE_CONTRAST = 3.0
    const val MIN_TEXT_CONTRAST = 4.5

    private const val DARK_SURFACE_THRESHOLD = 0.4
    private const val OPAQUE = 0xFF000000L
    private const val WHITE = 0xFFFFFFFFL
    private const val NEAR_BLACK = 0xFF101010L

    fun luminance(argb: Long): Double {
        val r = channel((argb shr 16) and 0xFF)
        val g = channel((argb shr 8) and 0xFF)
        val b = channel(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun channel(component: Long): Double {
        val c = component.coerceIn(0L, 255L) / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    fun contrastRatio(a: Long, b: Long): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = max(la, lb)
        val lo = min(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    fun isDark(argb: Long): Boolean = luminance(argb) < DARK_SURFACE_THRESHOLD

    /** Линейное смешивание двух цветов в sRGB (alpha результата — непрозрачная). */
    fun mix(from: Long, to: Long, amount: Float): Long {
        val t = amount.toDouble().coerceIn(0.0, 1.0)
        fun blend(shift: Int): Long {
            val a = (from shr shift) and 0xFF
            val b = (to shr shift) and 0xFF
            val value = (a + (b - a) * t).roundToLong().coerceIn(0L, 255L)
            return value shl shift
        }
        return OPAQUE or blend(16) or blend(8) or blend(0)
    }

    /**
     * Возвращает цвет линии, который имеет контраст не ниже [minRatio] к [background].
     * Если исходный цвет уже проходит — возвращается без изменений; иначе цвет плавно
     * подмешивается к белому (тёмная тема) или почти чёрному (светлая), пока порог не достигнут.
     */
    fun ensureContrast(
        color: Long,
        background: Long,
        minRatio: Double = MIN_LINE_CONTRAST,
        darkTheme: Boolean = isDark(background),
    ): Long {
        val opaque = color or OPAQUE
        if (contrastRatio(opaque, background) >= minRatio) return opaque
        val target = if (darkTheme) WHITE else NEAR_BLACK
        var lo = 0.0
        var hi = 1.0
        repeat(24) {
            val mid = (lo + hi) / 2.0
            val candidate = mix(opaque, target, mid.toFloat())
            if (contrastRatio(candidate, background) >= minRatio) hi = mid else lo = mid
        }
        val result = mix(opaque, target, hi.toFloat())
        if (contrastRatio(result, background) >= minRatio) return result
        val fallback = if (darkTheme) WHITE else OPAQUE
        return if (contrastRatio(fallback, background) >= minRatio) fallback else result
    }

    /**
     * Контрастный цвет текста поверх [background]: [preferred] (например, `MetroLine.textColor`),
     * если он читаем; иначе — белый или чёрный, смотря что контрастнее.
     */
    fun textOn(
        background: Long,
        preferred: Long? = null,
        minRatio: Double = MIN_TEXT_CONTRAST,
    ): Long {
        val bg = background or OPAQUE
        if (preferred != null) {
            val candidate = preferred or OPAQUE
            if (contrastRatio(candidate, bg) >= minRatio) return candidate
        }
        return if (contrastRatio(WHITE, bg) >= contrastRatio(OPAQUE, bg)) WHITE else OPAQUE
    }
}

/** ARGB `Long` из Compose [Color] (0xAARRGGBB). */
fun Color.toArgbLong(): Long = toArgb().toLong() and 0xFFFFFFFFL
