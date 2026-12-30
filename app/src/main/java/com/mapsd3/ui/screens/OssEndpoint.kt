package com.mapsd3.ui.screens

import com.mapsd3.geo.GeoLatLon
import com.mapsd3.geo.GeoPlace
import com.mapsd3.ui.yandex.OnlineEndpoint
import com.mapsd3.ui.yandex.OnlineTravelMode

/** Endpoint used by the OSS (MapLibre / Photon / Valhalla / OTP) route planner. */
data class OssEndpoint(
    val id: String,
    val name: String,
    val address: String,
    val point: GeoLatLon,
    val isUserLocation: Boolean = false,
)

fun GeoPlace.toOssEndpoint(): OssEndpoint = OssEndpoint(
    id = id,
    name = name,
    address = address,
    point = GeoLatLon(lat, lon),
)

fun OnlineEndpoint.toOssEndpoint(): OssEndpoint = OssEndpoint(
    id = id,
    name = name,
    address = address,
    point = GeoLatLon(point.lat, point.lon),
    isUserLocation = isUserLocation,
)

enum class OssTravelMode(val label: String, val online: OnlineTravelMode) {
    CAR("Авто", OnlineTravelMode.DRIVING),
    TRANSIT("Транспорт", OnlineTravelMode.TRANSIT),
    FOOT("Пешком", OnlineTravelMode.WALKING),
}
