import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Konfigurasi Firebase dibaca dari firebase.properties (tidak ikut git).
val env = Properties().apply {
    val f = rootProject.file("firebase.properties")
    require(f.exists()) { "firebase.properties belum ada: salin dari firebase.properties.example" }
    f.inputStream().use { load(it) }
}
fun value(name: String) = "\"" + env.getProperty(name, "").trim() + "\""

android {
    namespace = "id.bulurebus.floodprint"
    compileSdk = 37

    defaultConfig {
        applicationId = "id.bulurebus.floodprint"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0"

        buildConfigField("String", "FIREBASE_API_KEY", value("apiKey"))
        buildConfigField("String", "FIREBASE_PROJECT_ID", value("projectId"))
        buildConfigField("String", "FIREBASE_APP_ID", value("appId"))
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.browser)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.auth)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.osmdroid)
    implementation(libs.markdown.m3)
}
