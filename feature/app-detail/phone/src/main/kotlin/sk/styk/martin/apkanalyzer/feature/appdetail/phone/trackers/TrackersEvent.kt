package sk.styk.martin.apkanalyzer.feature.appdetail.phone.trackers

internal sealed interface TrackersEvent {
    data object NavigateBack : TrackersEvent

    data object ShowCopiedFeedback : TrackersEvent

    data class OpenLink(val url: String) : TrackersEvent
}
