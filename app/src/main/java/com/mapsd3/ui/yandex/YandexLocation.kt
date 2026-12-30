package com.mapsd3.ui.yandex

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.content.ContextCompat
import com.yandex.mapkit.MapKitFactory
import com.yandex.mapkit.location.Location
import com.yandex.mapkit.location.LocationListener
import com.yandex.mapkit.location.LocationStatus
import java.lang.ref.WeakReference

/** Last location received from Yandex LocationManager (single updates while the app is in use). */
object YandexLocationHolder {
    var lastPoint by mutableStateOf<GeoPoint?>(null)
        internal set
    var lastUpdatedAt by mutableLongStateOf(0L)
        internal set
}

data class LocationAccess(
    val granted: Boolean,
    val request: () -> Unit,
)

private object YandexLocationRequester {
    private val manager by lazy { MapKitFactory.getInstance().createLocationManager() }
    private val listener = object : LocationListener {
        override fun onLocationUpdated(location: Location) {
            YandexLocationHolder.lastPoint = GeoPoint(location.position.latitude, location.position.longitude)
            YandexLocationHolder.lastUpdatedAt = System.currentTimeMillis()
        }

        override fun onLocationStatusUpdated(locationStatus: LocationStatus) = Unit
    }

    fun request() {
        if (!YandexConfig.hasApiKey) return
        runCatching { manager.requestSingleUpdate(WeakReference(listener)) }
    }
}

fun Context.hasLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

/**
 * Runtime permission helper for "Где я" and "Моё местоположение".
 * The actual blue-dot rendering is done by MapKit's UserLocationLayer inside YandexMap.
 */
@Composable
fun rememberLocationAccess(): LocationAccess {
    if (LocalInspectionMode.current) {
        // No permission launcher is available in layoutlib previews.
        return remember { LocationAccess(granted = false, request = {}) }
    }
    val context = LocalContext.current
    var granted by remember { mutableStateOf(context.hasLocationPermission()) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val ok = context.hasLocationPermission()
        granted = ok
        if (ok) YandexLocationRequester.request()
    }
    val request: () -> Unit = {
        if (context.hasLocationPermission()) {
            granted = true
            YandexLocationRequester.request()
        } else {
            launcher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }
    return LocationAccess(granted = granted, request = request)
}

/** "Моё местоположение" endpoint for the online route planner. */
fun currentLocationEndpoint(fallbackName: String = "Москва, центр"): OnlineEndpoint {
    val point = YandexLocationHolder.lastPoint
    return if (point != null) {
        OnlineEndpoint(
            id = "my-location",
            name = "Моё местоположение",
            address = "По данным геолокации",
            point = point,
            isUserLocation = true,
        )
    } else {
        OnlineEndpoint(
            id = "moscow-center",
            name = fallbackName,
            address = "Россия, Москва",
            point = moscowCenter,
        )
    }
}
