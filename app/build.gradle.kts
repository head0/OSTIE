plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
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
    implementation(project(":transport"))
    implementation(libs.maplibre.android)
    implementation(libs.androidx.core)
    implementation(libs.androidx.appcompat)
}
