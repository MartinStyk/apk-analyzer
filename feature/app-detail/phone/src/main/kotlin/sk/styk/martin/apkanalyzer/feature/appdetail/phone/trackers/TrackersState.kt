package sk.styk.martin.apkanalyzer.feature.appdetail.phone.trackers

import androidx.compose.runtime.Immutable
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.SectionErrorReason
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.TrackerCategoryFilter

@Immutable
internal sealed interface TrackersState {
    data object Loading : TrackersState

    data class Error(val reason: SectionErrorReason) : TrackersState

    data object NotRecorded : TrackersState

    @Immutable
    data class Loaded(
        val totalCount: Int,
        val trackers: List<DetectedTracker>,
        val categoryOptions: List<TrackerCategoryFilter>,
        val selectedCategories: Set<TrackerCategoryFilter>,
    ) : TrackersState {
        val hasCategoryChoice: Boolean
            get() = categoryOptions.size > 1

        val isFiltered: Boolean
            get() = selectedCategories.isNotEmpty()
    }
}
