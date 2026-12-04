package sk.styk.martin.apkanalyzer.core.trackers.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DetectedTracker(
    val id: Int,
    val name: String,
    val website: String,
    val categories: List<TrackerCategory>,
    val matchedSignatures: List<String>,
)

@Serializable
enum class TrackerCategory {
    Advertisement,
    Analytics,

    @SerialName("Crash reporting")
    CrashReporting,
    Identification,
    Location,
    Profiling,
}
