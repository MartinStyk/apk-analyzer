package sk.styk.martin.apkanalyzer.feature.appdetail.tv.trackers

internal sealed interface TvTrackersAction {
    data object Retry : TvTrackersAction

    data class SelectScope(val scope: TvTrackerScope) : TvTrackersAction
}
