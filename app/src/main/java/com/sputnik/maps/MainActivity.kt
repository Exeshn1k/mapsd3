package com.sputnik.maps

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sputnik.maps.ui.SputnikApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val factory = viewModelFactory {
            initializer { AppViewModel(SharedPreferencesStore(applicationContext)) }
        }
        val vm: AppViewModel = ViewModelProvider(this, factory)[AppViewModel::class.java]
        setContent {
            SputnikApp(vm = vm)
        }
    }
}
