package com.mapsd3.ui.oss

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.mapsd3.geo.GeoRepository
import com.mapsd3.geo.GeoRepositoryFactory

/** Creates one long-lived OSS repository per composition (memory cache + disk cache in cacheDir/geo). */
@Composable
fun rememberGeoRepository(): GeoRepository {
    val context = LocalContext.current.applicationContext
    return remember(context) { GeoRepositoryFactory.create(context) }
}
