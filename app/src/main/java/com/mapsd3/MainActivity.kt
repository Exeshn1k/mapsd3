package com.mapsd3

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mapsd3.ui.MapsD3App
import com.mapsd3.ui.yandex.YandexConfig
import com.mapsd3.widget.MiniMapWidgetProvider
import com.yandex.mapkit.MapKitFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (YandexConfig.hasApiKey) {
            // Loads native MapKit libraries before the first MapView is composed.
            MapKitFactory.initialize(this)
        }
        val factory = viewModelFactory {
            initializer { AppViewModel(SharedPreferencesStore(applicationContext)) }
        }
        val vm: AppViewModel = ViewModelProvider(this, factory)[AppViewModel::class.java]
        setContent {
            MapsD3App(vm = vm)
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh home-screen mini-map widgets when the app comes to foreground (new theme/location).
        runCatching { MiniMapWidgetProvider.updateAll(this) }
    }
}
