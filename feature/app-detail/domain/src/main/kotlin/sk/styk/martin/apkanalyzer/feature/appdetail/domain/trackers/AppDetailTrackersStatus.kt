package sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers

import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSection
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepository

private const val TRACKER_PREVIEW_COUNT = 3

sealed interface AppDetailTrackersStatus {
    data object Hidden : AppDetailTrackersStatus

    data object Scanning : AppDetailTrackersStatus

    data object NoneFound : AppDetailTrackersStatus

    data object Failed : AppDetailTrackersStatus

    data class Found(val previewNames: List<String>, val remainingCount: Int) : AppDetailTrackersStatus {
        val totalCount: Int
            get() = previewNames.size + remainingCount
    }
}

suspend fun AppDetailSectionRepository.trackersStatus(input: AppDetailInput): AppDetailTrackersStatus = trackers(input).fold(
    onSuccess = { section ->
        when (section) {
            AppDetailSection.NotRecorded -> AppDetailTrackersStatus.Hidden
            is AppDetailSection.Available -> section.value.toTrackersStatus()
        }
    },
    onFailure = { AppDetailTrackersStatus.Failed },
)

private fun List<DetectedTracker>.toTrackersStatus(): AppDetailTrackersStatus = if (isEmpty()) {
    AppDetailTrackersStatus.NoneFound
} else {
    AppDetailTrackersStatus.Found(
        previewNames = take(TRACKER_PREVIEW_COUNT).map { it.name },
        remainingCount = (size - TRACKER_PREVIEW_COUNT).coerceAtLeast(0),
    )
}
