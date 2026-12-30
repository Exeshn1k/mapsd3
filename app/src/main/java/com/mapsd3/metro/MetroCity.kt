package com.mapsd3.metro

import com.mapsd3.data.MetroData
import com.mapsd3.data.MetroLine

/** Географические границы города/агломерации для автоопределения схемы метро. */
data class MetroBounds(
    val latMin: Double,
    val latMax: Double,
    val lonMin: Double,
    val lonMax: Double,
) {
    fun contains(lat: Double, lon: Double): Boolean =
        lat in latMin..latMax && lon in lonMin..lonMax
}

/**
 * Город, для которого приложение может показать схему метро.
 *
 * [isAvailable] = true только если в реестре есть реальный источник схемы ([MetroCitySource]).
 * Для городов без источника создаётся честная запись с [unavailableReason] — без выдуманных линий.
 */
data class MetroCity(
    val id: String,
    val name: String,
    val region: String,
    val bounds: MetroBounds,
    val sourceId: String,
    val isAvailable: Boolean,
    val unavailableReason: String? = null,
)

/** Источник линий схемы метро для города. */
interface MetroCitySource {
    val city: MetroCity
    fun lines(): List<MetroLine>
}

/**
 * Реестр городов с подключёнными схемами метро.
 *
 * Сейчас подключена только Москва: официальная схема MosMetro (`MetroData`).
 * Новый город добавляется только вместе с реальным источником данных — иначе он попадает
 * в реестр как недоступный (`isAvailable = false`, `unavailableReason != null`).
 */
object MetroCityRegistry {

    const val MOSCOW_ID = "moscow"
    const val MOSCOW_SOURCE_ID = "mosmetro-schema-v1"

    /** Москва и ближайшее Подмосковье. */
    val MOSCOW_BOUNDS = MetroBounds(
        latMin = 54.95,
        latMax = 56.25,
        lonMin = 36.50,
        lonMax = 38.70,
    )

    private val moscow = MetroCity(
        id = MOSCOW_ID,
        name = "Москва",
        region = "Москва и Московская область",
        bounds = MOSCOW_BOUNDS,
        sourceId = MOSCOW_SOURCE_ID,
        isAvailable = true,
    )

    private val mosMetroSource = object : MetroCitySource {
        override val city: MetroCity = moscow
        override fun lines(): List<MetroLine> = MetroData.lines
    }

    private val sources: Map<String, MetroCitySource> = mapOf(MOSCOW_ID to mosMetroSource)

    /** Все города, известные приложению. Для недоступных городов источник отсутствует. */
    val cities: List<MetroCity> = listOf(moscow)

    fun byId(id: String): MetroCity? = cities.firstOrNull { it.id == id }

    fun defaultCity(): MetroCity = moscow

    fun sourceFor(cityId: String): MetroCitySource? = sources[cityId]?.takeIf { it.city.isAvailable }
}

/** Определяет город по координатам пользователя. Вне bbox известных схем — null. */
object MetroCityResolver {
    fun detect(lat: Double?, lon: Double?): MetroCity? {
        if (lat == null || lon == null) return null
        if (!lat.isFinite() || !lon.isFinite()) return null
        return MetroCityRegistry.cities.firstOrNull { city ->
            city.isAvailable && city.bounds.contains(lat, lon)
        }
    }
}
