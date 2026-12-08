plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "ostie.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "ostie.app"
        minSdk = 31 // Android 12, floor device = Galaxy S7 on LineageOS 19.1 (D-18)
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-dev"
    }

    // One fixed test key for every build, so a new test APK installs over the previous one and
    // keeps the user's sessions. Not a secret: it only signs test builds. The release key will be
    // kept outside the repository.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildFeatures {
        compose = true
    }

    // Map tiles are already compressed; stored as is, the world map can be read without unpacking.
    androidResources {
        noCompress += "pmtiles"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.maplibre.android)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.org.json)
}
