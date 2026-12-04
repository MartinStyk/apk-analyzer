plugins {
    alias(libs.plugins.apkanalyzer.library)
    alias(libs.plugins.apkanalyzer.hilt)
    alias(libs.plugins.apkanalyzer.tests.unit)
}

android {
    namespace = "sk.styk.martin.apkanalyzer.feature.appdetail.domain"
}

dependencies {
    api(projects.feature.appDetail.api)
    api(projects.core.apps.api)
    api(projects.core.trackers.api)
    implementation(projects.core.appIndex.api)
    implementation(projects.core.appHistory.api)
    implementation(projects.core.common)

    testImplementation(testFixtures(projects.core.apps.api))
    testImplementation(testFixtures(projects.core.appIndex.api))
    testImplementation(testFixtures(projects.core.common))
}
