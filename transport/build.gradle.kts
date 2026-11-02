plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // Le transport ne voit que des octets : aucune dépendance vers le cœur.
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}
