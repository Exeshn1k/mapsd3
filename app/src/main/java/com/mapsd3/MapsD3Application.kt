package com.mapsd3

import android.app.Application
import com.mapsd3.ui.yandex.YandexConfig
import com.yandex.mapkit.MapKitFactory

/**
 * Registers the Yandex MapKit API key before any Activity is created.
 * Native MapKit libraries are initialized later in MainActivity only when the key is present;
 * without it the app runs in offline Canvas-map mode without touching the native SDK.
 */
class MapsD3Application : Application() {
    override fun onCreate() {
        super.onCreate()
        if (YandexConfig.hasApiKey) {
            MapKitFactory.setApiKey(YandexConfig.apiKey)
        }
    }
}
