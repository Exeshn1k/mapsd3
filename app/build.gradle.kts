import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release signing is read from a local, git-ignored keystore.properties file
// (see docs/RELEASE.md). CI without secrets only builds debug artifacts.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        FileInputStream(keystorePropertiesFile).use { load(it) }
    }
}

// Yandex MapKit API key: MAPKIT_API_KEY in local.properties (preferred) or the environment.
// When empty, the app builds and runs in offline Canvas-map mode.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) FileInputStream(file).use { load(it) }
}
val mapkitApiKey: String = (
    localProperties.getProperty("MAPKIT_API_KEY")
        ?: System.getenv("MAPKIT_API_KEY")
        ?: ""
    ).trim().replace("\\", "\\\\").replace("\"", "\\\"")

// OSS geo stack configuration: local.properties (preferred) or environment, never committed.
// Defaults follow docs/GEO_OSS_MIGRATION.md §3; keys stay empty unless provided locally.
fun geoProperty(name: String, default: String = ""): String = (
    localProperties.getProperty(name)
        ?: System.getenv(name)
        ?: default
    ).trim().replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.mapsd3"
    compileSdk {
        // Compose 1.13 requires API 37.1+; pin the minor level explicitly.
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.mapsd3"
        minSdk = 26
        targetSdk = 37
        versionCode = 6
        versionName = "1.5.0"

        buildConfigField("String", "MAPKIT_API_KEY", "\"$mapkitApiKey\"")

        buildConfigField("String", "GEO_PROVIDER", "\"${geoProperty("GEO_PROVIDER", "oss")}\"")
        buildConfigField("String", "GEO_BFF_URL", "\"${geoProperty("GEO_BFF_URL")}\"")
        buildConfigField("String", "GEO_PHOTON_URL", "\"${geoProperty("GEO_PHOTON_URL", "https://photon.komoot.io")}\"")
        buildConfigField("String", "GEO_VALHALLA_URL", "\"${geoProperty("GEO_VALHALLA_URL", "https://valhalla1.openstreetmap.de")}\"")
        buildConfigField("String", "GEO_OTP_URL", "\"${geoProperty("GEO_OTP_URL")}\"")
        buildConfigField("String", "GTFS_FEED_URL", "\"${geoProperty("GTFS_FEED_URL")}\"")
        buildConfigField("String", "MAPTILER_API_KEY", "\"${geoProperty("MAPTILER_API_KEY")}\"")
        buildConfigField("String", "GEO_STYLE_URL", "\"${geoProperty("GEO_STYLE_URL")}\"")
        buildConfigField("String", "OSM_TILE_URL", "\"${geoProperty("OSM_TILE_URL", "https://tile.openstreetmap.org/{z}/{x}/{y}.png")}\"")
        // Keyless fallbacks verified on 30.12.2026 (Photon/Valhalla are primary; see docs/GEO_OSS_MIGRATION.md).
        buildConfigField("String", "GEO_NOMINATIM_URL", "\"${geoProperty("GEO_NOMINATIM_URL", "https://nominatim.openstreetmap.org")}\"")
        buildConfigField("String", "GEO_OSRM_URL", "\"${geoProperty("GEO_OSRM_URL", "https://router.project-osrm.org")}\"")
        buildConfigField("String", "GEO_OSRM_FOOT_URL", "\"${geoProperty("GEO_OSRM_FOOT_URL", "https://routing.openstreetmap.de/routed-foot")}\"")
        buildConfigField("String", "GEO_OSRM_BIKE_URL", "\"${geoProperty("GEO_OSRM_BIKE_URL", "https://routing.openstreetmap.de/routed-bike")}\"")
        // Verified keyless mirrors used only as DirectOssBackend fallback when Photon/Valhalla are unreachable.
        buildConfigField("String", "GEO_NOMINATIM_URL", "\"${geoProperty("GEO_NOMINATIM_URL", "https://nominatim.openstreetmap.org")}\"")
        buildConfigField("String", "GEO_OSRM_URL", "\"${geoProperty("GEO_OSRM_URL", "https://router.project-osrm.org")}\"")
        buildConfigField("String", "GEO_OSRM_FOOT_URL", "\"${geoProperty("GEO_OSRM_FOOT_URL", "https://routing.openstreetmap.de/routed-foot")}\"")
        buildConfigField("String", "GEO_OSRM_BIKE_URL", "\"${geoProperty("GEO_OSRM_BIKE_URL", "https://routing.openstreetmap.de/routed-bike")}\"")
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                // minSdk is 26, so v2 + v3 are sufficient and strongest for Android 8+.
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = false
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "/META-INF/versions/9/OSGI-INF/MANIFEST.MF",
        )
    }
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.yandex.maps)
    // OSS map renderer (BSD-2-Clause, no API key required).
    implementation(libs.maplibre.android)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    // Real org.json for JVM unit tests of the transport API parsers (Android runtime ships it).
    testImplementation("org.json:json:20240303")
}
