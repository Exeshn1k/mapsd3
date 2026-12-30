package com.mapsd3.ui.yandex

import com.mapsd3.BuildConfig

/** Compile-time configuration and tiny value types shared by the Yandex-powered screens. */
object YandexConfig {
    val apiKey: String get() = BuildConfig.MAPKIT_API_KEY.trim()
    val hasApiKey: Boolean get() = apiKey.isNotBlank()
}

/** Latitude/longitude pair independent from MapKit classes so UI state stays testable and serializable. */
data class GeoPoint(val lat: Double, val lon: Double)

data class YandexPlace(
    val id: String,
    val name: String,
    val address: String,
    val point: GeoPoint,
    val category: String = "",
    val workingHours: String = "",
    val uri: String = "",
    val distanceText: String = "",
    val isOrganization: Boolean = false,
)

data class GeoBounds(val southWest: GeoPoint, val northEast: GeoPoint) {
    val center: GeoPoint get() = GeoPoint((southWest.lat + northEast.lat) / 2.0, (southWest.lon + northEast.lon) / 2.0)
}

data class RussiaCity(val name: String, val region: String, val point: GeoPoint, val zoom: Float)

/** Quick jump targets for an online map of Russia. */
val russiaCities: List<RussiaCity> = listOf(
    RussiaCity("Москва", "столица России", GeoPoint(55.7539, 37.6208), 11.5f),
    RussiaCity("Санкт-Петербург", "Ленинградская область", GeoPoint(59.9343, 30.3351), 11.5f),
    RussiaCity("Казань", "Республика Татарстан", GeoPoint(55.7963, 49.1088), 12f),
    RussiaCity("Екатеринбург", "Свердловская область", GeoPoint(56.8389, 60.6057), 12f),
    RussiaCity("Новосибирск", "Новосибирская область", GeoPoint(55.0084, 82.9357), 12f),
    RussiaCity("Нижний Новгород", "Нижегородская область", GeoPoint(56.3269, 44.0059), 12f),
    RussiaCity("Сочи", "Краснодарский край", GeoPoint(43.5855, 39.7231), 12.5f),
    RussiaCity("Владивосток", "Приморский край", GeoPoint(43.1155, 131.8855), 12f),
    RussiaCity("Калининград", "Калининградская область", GeoPoint(54.7104, 20.4522), 12f),
    RussiaCity("Краснодар", "Краснодарский край", GeoPoint(45.0355, 38.9753), 12f),
    RussiaCity("Крым, Симферополь", "Республика Крым", GeoPoint(44.9521, 34.1024), 12f),
    RussiaCity("Мурманск", "Мурманская область", GeoPoint(68.9585, 33.0827), 12f),
    RussiaCity("Якутск", "Республика Саха (Якутия)", GeoPoint(62.0355, 129.6755), 12f),
    RussiaCity("Владикавказ", "Республика Северная Осетия — Алания", GeoPoint(43.0367, 44.6678), 12f),
)

/** Russia-wide search area (mainland + Kaliningrad; Chukotka beyond 180° is covered by Yandex ranking). */
val russiaSearchBounds = GeoBounds(GeoPoint(41.0, 19.0), GeoPoint(82.0, 180.0))

val moscowCenter = GeoPoint(55.7539, 37.6208)
