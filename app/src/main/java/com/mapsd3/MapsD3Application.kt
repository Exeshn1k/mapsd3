package com.mapsd3

import android.app.Application
import com.mapsd3.ui.yandex.YandexConfig
import com.yandex.mapkit.MapKitFactory
import org.maplibre.android.MapLibre

/**
 * Initialises both map renderers before any Activity is created:
 * MapLibre (OSS, keyless) and Yandex MapKit (legacy fallback, only when a key is configured).
 * Native MapKit libraries are loaded later in MainActivity only when the key is present.
 */
class MapsD3Application : Application() {
    override fun onCreate() {
        super.onCreate()
        // OSS renderer (MapLibre) is keyless; initialise it once before any MapView is created.
        runCatching { MapLibre.getInstance(this) }
        if (YandexConfig.hasApiKey) {
            MapKitFactory.setApiKey(YandexConfig.apiKey)
        }
    }
}
