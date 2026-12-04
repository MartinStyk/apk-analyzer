package sk.styk.martin.apkanalyzer.feature.appdetail.tv.trackers

import androidx.compose.runtime.Immutable
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.TrackerCategoryFilter

@Immutable
internal sealed interface TvTrackerScope {
    data object All : TvTrackerScope

    data class Only(val filter: TrackerCategoryFilter) : TvTrackerScope
}

@Immutable
internal data class TvTrackerScopeOption(val scope: TvTrackerScope, val count: Int)

@Immutable
internal sealed interface TvTrackersState {
    data object Loading : TvTrackersState

    data object Error : TvTrackersState

    @Immutable
    data class Loaded(
        val totalCount: Int,
        val scope: TvTrackerScope,
        val scopeOptions: List<TvTrackerScopeOption>,
        val trackers: List<DetectedTracker>,
    ) : TvTrackersState {
        val hasScopeChoice: Boolean
            get() = scopeOptions.count { it.scope is TvTrackerScope.Only } > 1
    }
}
