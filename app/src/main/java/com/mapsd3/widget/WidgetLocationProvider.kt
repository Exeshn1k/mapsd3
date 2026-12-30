package com.mapsd3.widget

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * One-shot location lookup for the widget. It reads the best last-known fix from GPS / NETWORK /
 * PASSIVE and then briefly asks the enabled providers for a fresh fix (single update, ~3 s timeout).
 * There is no background tracking: everything runs on the widget's update thread and the listener
 * is always removed.
 */
object WidgetLocationProvider {
    const val FRESH_FIX_TIMEOUT_MS = 3_000L

    private val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )

    private val freshProviders = listOf(
        LocationManager.NETWORK_PROVIDER,
        LocationManager.GPS_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )

    data class Result(val location: Location?, val permissionGranted: Boolean)

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun fetch(context: Context, timeoutMs: Long = FRESH_FIX_TIMEOUT_MS): Result {
        if (!hasLocationPermission(context)) return Result(null, false)
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return Result(null, true)
        val lastKnown = readBestLastKnown(manager)
        val fresh = requestFreshFix(manager, timeoutMs)
        return Result(pickBest(lastKnown, fresh), true)
    }

    @SuppressLint("MissingPermission")
    private fun readBestLastKnown(manager: LocationManager): Location? =
        providers
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .filter(::isUsable)
            .reduceOrNull { best, candidate -> pickBest(best, candidate) ?: best }

    @SuppressLint("MissingPermission")
    private fun requestFreshFix(manager: LocationManager, timeoutMs: Long): Location? {
        val enabled = freshProviders.filter { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }
        if (enabled.isEmpty()) return null

        val latch = CountDownLatch(1)
        val lock = Any()
        var best: Location? = null
        val listener = object : LocationListener {
            fun accept(location: Location) {
                if (!isUsable(location)) return
                synchronized(lock) { best = pickBest(best, location) }
                latch.countDown()
            }

            override fun onLocationChanged(location: Location) = accept(location)

            override fun onLocationChanged(locations: List<Location>) {
                locations.forEach(::accept)
            }

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) = Unit

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }

        var registered = 0
        try {
            for (provider in enabled) {
                val ok = runCatching {
                    manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                }.isSuccess
                if (ok) registered++
            }
            if (registered == 0) return null
            latch.await(timeoutMs.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
        } catch (e: SecurityException) {
            return null
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            return null
        } finally {
            runCatching { manager.removeUpdates(listener) }
        }
        return synchronized(lock) { best }
    }

    private fun isUsable(location: Location): Boolean =
        location.latitude.isFinite() &&
            location.longitude.isFinite() &&
            location.latitude in -90.0..90.0 &&
            location.longitude in -180.0..180.0

    /** Newer fix wins; on equal timestamps the more accurate fix wins. */
    private fun pickBest(current: Location?, incoming: Location?): Location? {
        if (current == null) return incoming
        if (incoming == null) return current
        return when {
            incoming.time > current.time -> incoming
            current.time > incoming.time -> current
            incoming.accuracy < current.accuracy -> incoming
            else -> current
        }
    }
}
