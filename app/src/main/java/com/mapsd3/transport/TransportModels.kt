package com.mapsd3.transport

import com.mapsd3.data.TransitMode

/** A latitude/longitude pair in WGS-84 degrees. */
data class LatLon(val lat: Double, val lon: Double)

// ---------------------------------------------------------------------------
// Saint Petersburg — official ORGP portal (transport.orgp.spb.ru)
// ---------------------------------------------------------------------------

data class SpbVehicle(
    val id: String,
    val routeId: Int,
    val routeNumber: String,
    val mode: TransitMode,
    val lat: Double,
    val lon: Double,
    val vehicleLabel: String,
    val direction: Int,
    val updatedAt: String,
    val speedRaw: Int,
)

data class SpbRoute(
    val id: Int,
    val number: String,
    val name: String,
)

data class SpbStop(
    val id: Int,
    val name: String,
    val lat: Double,
    val lon: Double,
    val road: String = "",
)

data class SpbRouteDetail(
    val routeId: Int,
    val number: String,
    val mode: TransitMode,
    val price: String?,
    val stops: List<SpbStop>,
    val shape: List<LatLon>,
)

data class SpbStopArrival(
    val routeNumber: String,
    val mode: TransitMode,
    val destination: String,
    val arrivalTime: String,
)

data class SpbStopBoard(
    val stopId: Int,
    val name: String,
    val arrivals: List<SpbStopArrival>,
)

// ---------------------------------------------------------------------------
// Moscow ground transport — Moscow App public API (api.moscowapp.mos.ru/v8.2)
// ---------------------------------------------------------------------------

data class MoscowRouteSuggestion(
    val id: String,
    val number: String,
    val typeLabel: String,
    val description: String,
    val mode: TransitMode,
    val color: Long,
)

data class MoscowStop(
    val id: String,
    val name: String,
    val lat: Double,
    val lon: Double,
)

data class MoscowRoutePath(
    val id: String,
    val stops: List<MoscowStop>,
    val shape: List<LatLon>,
    val color: Long,
)

data class MoscowDirection(
    val from: String,
    val to: String,
    val paths: List<MoscowRoutePath>,
)

data class MoscowRouteDetail(
    val id: String,
    val number: String,
    val mode: TransitMode,
    val color: Long,
    val directions: List<MoscowDirection>,
)

data class MoscowArrival(
    val routeId: String,
    val routeNumber: String,
    val mode: TransitMode,
    val color: Long,
    val destination: String,
    val minutes: List<Int>,
)

data class MoscowStopForecast(
    val stopId: String,
    val stopName: String,
    val arrivals: List<MoscowArrival>,
    val fetchedAtMillis: Long,
)

// ---------------------------------------------------------------------------
// Moscow Metro live trains — MosMetro schema/app API (prodapp.mosmetro.ru)
// ---------------------------------------------------------------------------

data class MosMetroTrain(
    val id: String,
    val prevStationId: Int,
    val nextStationId: Int,
    val arrivalSeconds: Int,
    val way: String,
    val wagonCount: Int,
    val loadLabel: String,
    val loadRank: Int,
)
