package com.mapsd3.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.content.ContextCompat
import com.mapsd3.geo.GeoLatLon

/** Last known device coordinate used by the OSS MapLibre screens (no Yandex dependency). */
object OssLocationHolder {
    var lastPoint by mutableStateOf<GeoLatLon?>(null)
        internal set
    var lastUpdatedAt by mutableLongStateOf(0L)
        internal set
}

/** Live device fix used by active navigation. */
data class OssLiveLocation(
    val point: GeoLatLon,
    val accuracyMeters: Float? = null,
    val updatedAtMillis: Long = 0L,
)

data class OssLocationAccess(
    val granted: Boolean,
    val request: () -> Unit,
)

private fun Context.hasOssLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

private fun Context.readLastKnownLocation(): GeoLatLon? {
    if (!hasOssLocationPermission()) return null
    return runCatching {
        val manager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        val best: Location? = providers
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }
        // If there is no cached fix yet, ask the best enabled provider for one single update.
        if (best == null) {
            val provider = when {
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                else -> null
            }
            if (provider != null) {
                runCatching {
                    manager.requestSingleUpdate(
                        provider,
                        object : LocationListener {
                            override fun onLocationChanged(location: Location) {
                                OssLocationHolder.lastPoint = GeoLatLon(location.latitude, location.longitude)
                                OssLocationHolder.lastUpdatedAt = System.currentTimeMillis()
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                            override fun onProviderEnabled(provider: String) = Unit
                            override fun onProviderDisabled(provider: String) = Unit
                        },
                        Looper.getMainLooper(),
                    )
                }
            }
        }
        best?.let { GeoLatLon(it.latitude, it.longitude) }
    }.getOrNull()
}

@Composable
fun rememberOssLocationAccess(): OssLocationAccess {
    val inspection = LocalInspectionMode.current
    val context = LocalContext.current
    if (inspection) {
        return remember { OssLocationAccess(granted = false, request = {}) }
    }
    var granted by remember { mutableStateOf(context.hasOssLocationPermission()) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val ok = context.hasOssLocationPermission()
        granted = ok
        if (ok) {
            context.readLastKnownLocation()?.let {
                OssLocationHolder.lastPoint = it
                OssLocationHolder.lastUpdatedAt = System.currentTimeMillis()
            }
        }
    }
    val request: () -> Unit = {
        if (context.hasOssLocationPermission()) {
            granted = true
            context.readLastKnownLocation()?.let {
                OssLocationHolder.lastPoint = it
                OssLocationHolder.lastUpdatedAt = System.currentTimeMillis()
            }
        } else {
            launcher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }
    // Seed the cached point when permission was granted before this composition.
    remember(granted) {
        if (granted && OssLocationHolder.lastPoint == null) {
            context.readLastKnownLocation()?.let {
                OssLocationHolder.lastPoint = it
                OssLocationHolder.lastUpdatedAt = System.currentTimeMillis()
            }
        }
        true
    }
    return OssLocationAccess(granted = granted, request = request)
}

/**
 * Continuous location updates for real active navigation. It subscribes to GPS/network providers
 * while [enabled] and permission is granted; without a fix it returns the last known point (if any)
 * and never invents movement.
 */
@SuppressLint("MissingPermission")
@Composable
fun rememberOssLiveLocation(enabled: Boolean): OssLiveLocation? {
    val context = LocalContext.current
    val inspection = LocalInspectionMode.current
    var live by remember {
        mutableStateOf(
            OssLocationHolder.lastPoint?.let { point ->
                OssLiveLocation(point, updatedAtMillis = OssLocationHolder.lastUpdatedAt)
            },
        )
    }
    DisposableEffect(enabled, inspection, context) {
        if (!enabled || inspection || !context.hasOssLocationPermission()) {
            return@DisposableEffect onDispose {}
        }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@DisposableEffect onDispose {}
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val point = GeoLatLon(location.latitude, location.longitude)
                val now = System.currentTimeMillis()
                OssLocationHolder.lastPoint = point
                OssLocationHolder.lastUpdatedAt = now
                live = OssLiveLocation(point, location.accuracy.takeIf { it > 0f }, now)
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }
        val lastKnown = providers
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }
        if (lastKnown != null && (live == null || lastKnown.time > (live?.updatedAtMillis ?: 0L))) {
            val point = GeoLatLon(lastKnown.latitude, lastKnown.longitude)
            val now = System.currentTimeMillis()
            OssLocationHolder.lastPoint = point
            OssLocationHolder.lastUpdatedAt = now
            live = OssLiveLocation(point, lastKnown.accuracy.takeIf { it > 0f }, now)
        }
        providers.forEach { provider ->
            runCatching {
                manager.requestLocationUpdates(provider, 1_000L, 2f, listener, Looper.getMainLooper())
            }
        }
        onDispose {
            runCatching { manager.removeUpdates(listener) }
        }
    }
    return live
}
