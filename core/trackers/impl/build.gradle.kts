plugins {
    alias(libs.plugins.apkanalyzer.core.impl)
    alias(libs.plugins.apkanalyzer.tests.unit)
    alias(libs.plugins.apkanalyzer.tracker.signatures)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "sk.styk.martin.apkanalyzer.core.trackers.impl"

    androidResources.enable = false

    sourceSets.getByName("test").resources.directories.add("src/main/assets/trackers")
}

dependencies {
    implementation(projects.core.trackers.api)
    implementation(projects.core.apps.api)
    implementation(projects.core.common)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(testFixtures(projects.core.apps.api))
    testImplementation(testFixtures(projects.core.common))
}
