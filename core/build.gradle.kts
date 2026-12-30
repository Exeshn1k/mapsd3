import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    testImplementation(libs.junit)
}

tasks.register<JavaExec>("exportIosData") {
    group = "distribution"
    description = "Exports metro, transit and city-map datasets to ios/Resources as JSON."
    mainClass.set("com.sputnik.maps.export.IosDataExporterKt")
    classpath = sourceSets["main"].runtimeClasspath
    args(rootProject.layout.projectDirectory.dir("ios/Resources").asFile.absolutePath)
}
