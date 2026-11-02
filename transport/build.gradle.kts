plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

kotlin {
    jvmToolchain(17)

    jvm()
    // iOS targets make the compiler reject any JVM-only API in common code (D-17).
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        // Channels only see bytes: no dependency on the core (D-08).
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
