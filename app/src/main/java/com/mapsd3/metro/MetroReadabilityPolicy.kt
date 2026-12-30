package com.mapsd3.metro

/** Уровень детализации схемы в зависимости от зума. */
enum class MetroZoomTier { OVERVIEW, MID, DETAIL }

/**
 * Чистая политика читаемости схемы метро: зум-слои, видимость подписей, приглушение линий.
 * Не зависит от Compose и Android — покрывается JVM-тестами.
 */
object MetroReadabilityPolicy {

    const val OVERVIEW_MAX_ZOOM = 1.45f
    const val MID_MAX_ZOOM = 2.15f

    fun tierFor(zoom: Float): MetroZoomTier = when {
        zoom < OVERVIEW_MAX_ZOOM -> MetroZoomTier.OVERVIEW
        zoom < MID_MAX_ZOOM -> MetroZoomTier.MID
        else -> MetroZoomTier.DETAIL
    }

    /**
     * Нужна ли подпись станции/узла на этом уровне как приоритетная.
     *
     * OVERVIEW/MID — пересадочные узлы, активная линия и выбранная станция; остальные подписи
     * добавляются вторым проходом по мере свободного места (collision avoidance), чтобы схема на
     * обзорном масштабе выглядела как классическая схема метро, а не как пустое поле.
     * DETAIL — все подписи.
     */
    fun shouldShowLabel(
        tier: MetroZoomTier,
        isInterchange: Boolean,
        isOnActiveLine: Boolean,
        isSelected: Boolean,
    ): Boolean = when (tier) {
        MetroZoomTier.OVERVIEW -> isSelected || isInterchange || isOnActiveLine
        MetroZoomTier.MID -> isSelected || isInterchange || isOnActiveLine
        MetroZoomTier.DETAIL -> true
    }

    /**
     * Прозрачность линии. При выбранной активной линии остальные приглушаются (0.25–0.45),
     * на обзоре — сильнее, чтобы активная линия читалась.
     */
    fun lineAlpha(
        tier: MetroZoomTier,
        isActiveLine: Boolean,
        hasActiveLine: Boolean,
    ): Float {
        if (!hasActiveLine || isActiveLine) return 1f
        return when (tier) {
            MetroZoomTier.OVERVIEW -> 0.30f
            MetroZoomTier.MID -> 0.36f
            MetroZoomTier.DETAIL -> 0.42f
        }
    }

    /**
     * Множитель толщины линии относительно базовой. На обзоре линии тоньше, активная — толще
     * остальных, неактивные при выбранной активной — чуть тоньше.
     */
    fun lineWidthMultiplier(
        tier: MetroZoomTier,
        isActiveLine: Boolean,
        hasActiveLine: Boolean,
    ): Float {
        val base = when (tier) {
            MetroZoomTier.OVERVIEW -> 0.74f
            MetroZoomTier.MID -> 0.88f
            MetroZoomTier.DETAIL -> 1.0f
        }
        return when {
            !hasActiveLine -> base
            isActiveLine -> base * 1.28f
            else -> base * 0.84f
        }
    }

    /**
     * Приоритет размещения подписи (чем больше, тем раньше занимает место):
     * выбранная > активная линия + пересадка > активная линия > пересадка > обычная.
     */
    fun labelPlacementPriority(
        isSelected: Boolean,
        isInterchange: Boolean,
        isOnActiveLine: Boolean,
    ): Int {
        var priority = 0
        if (isSelected) priority += 100
        if (isOnActiveLine) priority += 20
        if (isInterchange) priority += 10
        return priority
    }
}

/** Адаптивные размеры бейджа кода линии: «1», «8А», «D4А» не должны обрезаться. */
object MetroLineBadgePolicy {

    /** Доля от базового размера шрифта в зависимости от длины кода. */
    fun fontScale(number: String): Float = when (number.trim().length) {
        0, 1 -> 1.0f
        2 -> 0.86f
        else -> 0.72f
    }

    /** Размер шрифта в sp для бейджа высотой [badgeSizeDp]. */
    fun fontSizeSp(number: String, badgeSizeDp: Float): Float {
        val base = badgeSizeDp.coerceAtLeast(16f) * 0.38f
        return (base * fontScale(number)).coerceAtLeast(8f)
    }

    /** Минимальная ширина бейджа: для 3-символьных кодов шире, чтобы текст влез целиком. */
    fun minWidthDp(number: String, badgeSizeDp: Float): Float {
        val length = number.trim().length
        return when {
            length >= 3 -> badgeSizeDp * 1.26f
            length == 2 -> badgeSizeDp * 1.08f
            else -> badgeSizeDp
        }
    }
}
