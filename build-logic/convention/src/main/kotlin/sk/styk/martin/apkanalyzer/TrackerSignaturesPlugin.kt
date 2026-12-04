package sk.styk.martin.apkanalyzer

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register

private const val EXODUS_TRACKERS_URL = "https://reports.exodus-privacy.eu.org/api/trackers"
private const val SIGNATURES_FILE = "src/main/assets/trackers/exodus-trackers.json"

class TrackerSignaturesPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            tasks.register<UpdateTrackerSignaturesTask>("updateTrackerSignatures") {
                sourceUrl.set(EXODUS_TRACKERS_URL)
                signaturesFile.set(layout.projectDirectory.file(SIGNATURES_FILE))
            }
        }
    }
}
