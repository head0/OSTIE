plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)

    jvm()
    // iOS targets make the compiler reject any JVM-only API in common code (D-17).
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // ObjectsFormatDocTest reads this page: a change to it alone must run the tests again.
    inputs.file(rootProject.file("docs/formats/objects.md")).withPathSensitivity(PathSensitivity.RELATIVE)
}
