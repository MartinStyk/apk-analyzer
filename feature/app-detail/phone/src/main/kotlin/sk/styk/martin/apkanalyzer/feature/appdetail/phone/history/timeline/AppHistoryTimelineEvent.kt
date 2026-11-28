package sk.styk.martin.apkanalyzer.feature.appdetail.phone.history.timeline

import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.api.RecordedOn

internal sealed interface AppHistoryTimelineEvent {
    data object NavigateBack : AppHistoryTimelineEvent

    data class NavigateToChange(val snapshotId: Long, val appName: String) : AppHistoryTimelineEvent

    data class NavigateToFullDetail(val input: AppDetailInput.Historical) : AppHistoryTimelineEvent

    data class NavigateToOtherDevice(val recordedOn: RecordedOn.OtherDevice) : AppHistoryTimelineEvent

    data object ShowCopiedFeedback : AppHistoryTimelineEvent
}
