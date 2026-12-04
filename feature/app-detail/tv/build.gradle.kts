plugins {
    alias(libs.plugins.apkanalyzer.feature.tv)
    alias(libs.plugins.apkanalyzer.tests.unit)
}

android {
    namespace = "sk.styk.martin.apkanalyzer.feature.appdetail.tv"
}

dependencies {
    api(projects.feature.appDetail.api)
    implementation(projects.feature.appDetail.domain)
    implementation(projects.core.appPermissions.api)
    implementation(projects.core.apps.api)
    implementation(projects.core.common)
    implementation(projects.core.trackers.api)
    implementation(projects.core.userPreferences.api)

    testImplementation(testFixtures(projects.feature.appDetail.domain))
    testImplementation(testFixtures(projects.core.common))
}
