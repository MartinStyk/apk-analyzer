package sk.styk.martin.apkanalyzer.feature.appdetail.phone.trackers

import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.TrackerCategoryFilter

internal sealed interface TrackersAction {
    data object Back : TrackersAction

    data object Retry : TrackersAction

    data class ToggleCategory(val filter: TrackerCategoryFilter) : TrackersAction

    data class CopyValue(val label: String, val value: String) : TrackersAction

    data class OpenLink(val url: String) : TrackersAction
}
