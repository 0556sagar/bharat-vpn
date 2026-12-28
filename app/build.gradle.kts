plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.bizzer11s9s.gradle.libsu")
}

android {
    namespace = "com.bharatvpn.app"
    compileSdk = 35
    targetSdk = 35
    minSdk = 24

    defaultConfig {
        applicationId = "com.bharatvpn.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "1.8"
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.0"
    }

    buildFeatures {
        viewBinding = true
        compose = true
    }

    compose {
        kotlinCompilerExtensionVersion = "1.5.0"
    }
}

dependencies {
    // Jetpack Compose Material 3
    implementation("androidx.compose.material3:material3:1.3.0-rc02")
    implementation("androidx.compose.ui:ui-tooling-preview:1.3.0-rc02")

    // Lifecycle and viewmodel
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.0")

    // Material icons
    implementation("androidx.compose.material:material-icons-core:1.3.0-rc02")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")

    // OK HTTP client for network requests
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // JSON parsing
    implementation("com.google.code.gson:gson:2.10.1")
}