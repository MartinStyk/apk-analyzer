package sk.styk.martin.apkanalyzer.feature.appdetail.phone.history.timeline

import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryDevice

internal sealed interface AppHistoryTimelineAction {
    data object Back : AppHistoryTimelineAction

    data object Retry : AppHistoryTimelineAction

    data class OpenRow(val row: AppHistoryRow) : AppHistoryTimelineAction

    data class OpenOtherDevice(val device: AppHistoryDevice) : AppHistoryTimelineAction

    data class CopyRow(val label: String, val value: String) : AppHistoryTimelineAction
}
