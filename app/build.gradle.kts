plugins {
    id("com.android.application") version "8.5.2" apply true
    id("org.jetbrains.kotlin.android") version "1.9.24" apply true
}

android {
    namespace = "com.bharatvpn.app"
    compileSdk = 34
    targetSdk = 34
    minSdk = 24

    defaultConfig {
        applicationId = "com.bharatvpn.app"
        minSdk = 24
        targetSdk = 34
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

    buildFeatures {
        viewBinding = true
        compose = true
    }

    compose {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation("androidx.compose.material3:material3:1.3.0-rc02")
    implementation("androidx.compose.ui:ui:compose-bom:1.3.0-rc02")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.0")
    implementation("androidx.compose.material:material-icons-core:1.3.0-rc02")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")
}